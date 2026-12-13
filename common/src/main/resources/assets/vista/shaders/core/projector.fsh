#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;
//not using 1 and 2 as they are from vanilla
//projector view shadowmap
uniform sampler2D Sampler3;
//player view framebuffer. main framebuffer
uniform sampler2D Sampler4;
//crop of main framebuffer section we see
uniform sampler2D Sampler5;
//unlit albedo color of the material. sampled bilinear since its low rez
uniform sampler2D Sampler6;


//distance from player camera eye to projector own lens
uniform vec3 CameraToProjectorLens;

//camera relative world -> projector clip space. this does 2 things
uniform mat4 CameraRelativeToLensClip;
//we need fov but we only use it for uv calculation so e we pass tan halffov instead as small otpmization. calling tan each texel would be very wasteful
uniform vec2 LensTanHalfFov;
uniform float LensNear;

uniform float LensFar;
//distance at which picture is sharp & not blurry
uniform float LensFocus;
uniform int ShadowTile;
//picture size / beam size. used for cropping the picture. avove 1 drops. below 1 squishes it
uniform vec2 PictureScale;
uniform vec2 SpriteDimensions;
uniform float GameTime;
uniform float Intensity;
uniform float BeamStrength;
uniform float FogStart;
uniform float FogEnd;

in vec2 texCoord0;
flat in mat4 ndcToWorld;

out vec4 fragColor;

//remmeber to keep same as the cpu side!!
const int GRID_LEN = 8;

//w is the distance along the lens axis
vec4 toLensProjectorClipSpace(vec3 cameraRelativePos) {
    return CameraRelativeToLensClip * vec4(cameraRelativePos, 1.0);
}

vec2 lensClipToUv(vec4 lensClip) {
    vec3 ndc = lensClip.xyz / lensClip.w;
    return ndc.xy * 0.5 + 0.5;
}

float getPixelJitter() {
    return fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
}

float hash(float x) {
    return fract(sin(x * 127.1) * 43758.5453);
}

vec2 getWobble() {
    float seconds = GameTime * 1200.0;
    float speed = 24.0; //fps. standard for movie
    float frame = floor(seconds * speed);

    float shift = (hash(frame) - 0.5) * 0.0015;
    return vec2(0.0, shift);
}
float getDistanceFalloff(float distFromLens) {
    float throwProgress = distFromLens / LensFar;
    return 1.0 - smoothstep(0.4, 1.0, throwProgress);
}

bool isOutsideUnitSquare(vec2 uv) {
    return uv != clamp(uv, 0.0, 1.0);
}

//clamped so blur doesnt bleed into the next sprite on the atlas
vec3 samplePicture(vec2 pictureUv) {
    vec2 uv = clamp(pictureUv, 0.001, 0.999);
    return texture(Sampler0, texCoord0 + vec2(uv.x, 1.0 - uv.y) * SpriteDimensions).rgb;
}

float getDefocus(float distFromLens) {
    float distFromFocus = abs(distFromLens - LensFocus);
    //book defocus nonsense equation. reaches full
    float distForMaxFocus = (1.5 + LensFocus * 3.05);
    float defocus = distFromFocus / distForMaxFocus;
    return clamp(defocus, 0, 1);
}

float getEdgeFade(vec2 pictureUv, float defocus) {
    vec2 edgeDist = min(pictureUv, 1.0 - pictureUv);
    float closesEdge = min(edgeDist.x, edgeDist.y);
    float minDefocus = 0.012; //for infocus one
    return smoothstep(0.0,minDefocus + defocus * 0.04, closesEdge);
}

vec3 samplePictureDefocused(vec2 pictureUv, float defocus) {
    vec3 col = samplePicture(pictureUv);
    //never perfectly sharp
    float radius = 0.0015 + defocus * 0.02;
    const int samples = 8;
    //samples in a circles around
    for (int i = 0; i < samples; i++) {
        float a = (6.2831853*i) / float(samples);
        vec2 dir = vec2(cos(a), sin(a));
        col += samplePicture(pictureUv + dir * radius);
        col += samplePicture(pictureUv + dir * radius * 0.5);
    }
    return col / float(samples * 2 + 1);
}



float shadowDepthToDistance(float ndcDepth) {
    //nonsense frustum calculation
    //inferves of prespective projection. boook stuff
    float near = LensNear;
    float far = LensFar;

    float A = (far + near) / (far - near);
    float B = (2.0 * far * near) / (far - near);

    return B / (A - ndcDepth);
}

ivec2 getTilePixelCoord(int tile, int tilePixelsSize) {
    return ivec2(tile % GRID_LEN, tile / GRID_LEN) * tilePixelsSize;
}

ivec2 getShadowAtlasTexel(vec2 lensUv, int tilePixelsSize) {
    //scale uv to tile pixel size. from 0..1 to 0..256
    ivec2 pixelInTile = ivec2(clamp(lensUv * float(tilePixelsSize), 0.0, float(tilePixelsSize - 1)));
    return getTilePixelCoord(ShadowTile, tilePixelsSize) + pixelInTile;
}

float sampleShadowDepth(vec2 lensUv, int tilePixelsSize) {
    float storedDepth = texelFetch(Sampler3, getShadowAtlasTexel(lensUv, tilePixelsSize), 0).r;
    //texture stores depth from 0 to 1. ndc goes from -1 at near plane and 1 at far plane
    return (storedDepth * 2.0) - 1.0;
}

//TODO: proper shadow blur to hav that blurry far away occluder look we see irl
//to do this properly we would need to sample a lotmore to get the occluder and such
bool isInShadow(vec2 lensUv, float distFromLens, float cosA) {
    //how big our shadowmap texture (tile) is
    int tilePixelsSize = textureSize(Sampler3, 0).x / GRID_LEN;
    float widestTanHalfFov = max(LensTanHalfFov.x, LensTanHalfFov.y);
    //how much of a world block each shadow pixel covers at this depth. the further we go the less resolution this has and more blocks are covered by 1 pixel.
    //example: 10 blcoks out with 40 deg fov we have around 0.03 blocks per pixel
    float worldBlocksShadowedByAShadowTexel = 2 * distFromLens * widestTanHalfFov / float(tilePixelsSize);

    //get shadow of this texel on the beam
    float depth = sampleShadowDepth(lensUv, tilePixelsSize);
    float occluderDist = shadowDepthToDistance(depth);

    //because slanted walls get more depth per texel. here is just c^2+s^2=1
    float tanA = sqrt(1 - cosA * cosA) / max(cosA, 0.0001);
    tanA = min(tanA, 10); //cap sine it could explode
    //this is a right triangle with angle A. calculated hypot = w * tanA
    float hypot = worldBlocksShadowedByAShadowTexel * (1 + tanA);
    return distFromLens > (occluderDist + hypot);
}


vec3 getWallAlbedo(vec2 lensUv) {
    vec2 atlasSize = vec2(textureSize(Sampler6, 0));
    float tilePixelsSize = atlasSize.x / float(GRID_LEN);
    //half texel in so bilinear doesnt pick up the next tile
    vec2 pixelInTile = clamp(lensUv * tilePixelsSize, 0.5, tilePixelsSize - 0.5);
    vec2 tileOrigin = vec2(getTilePixelCoord(ShadowTile, int(tilePixelsSize)));
    return texture(Sampler6, (tileOrigin + pixelInTile) / atlasSize).rgb;
}

vec3 getCameraRelativeWorldPos(float sceneDepth) {
    vec2 mainFramebufferSize = vec2(textureSize(Sampler4, 0));
    vec2 screenUv = gl_FragCoord.xy / mainFramebufferSize;

    //unprojecting the pixel

    //normalized device coords, adding z and doing W shenanigan
    vec4 ndcCoord = vec4(vec3(screenUv, sceneDepth) * 2.0 - 1.0, 1.0);

    vec4 homogeneousWorldCoord = ndcToWorld * ndcCoord;
    //remove homogeneous to get location in world relative to player camera
    vec3 pos = homogeneousWorldCoord.xyz / homogeneousWorldCoord.w;
    //sky has no hit. setting pos on a radius of the max distance that they can be, at the the beam far plane instead of the camera own far plane where it would normally be
    if (sceneDepth >= 1.0) {
        pos = normalize(pos) * (length(CameraToProjectorLens) + LensFar);
    }
    return pos;
}

vec3 getSurfaceNormal(vec3 cameraRelativeWorldPos) {
    //standard trick to get normal of the surface this pixel belongs to (aka the normal of the wall we have hit and are painting on)
    //how much pixel x and pixel y change to probe geometry underneat
    vec3 cameraWpDx = dFdx(cameraRelativeWorldPos);
    vec3 cameraWpDy = dFdy(cameraRelativeWorldPos);
    vec3 normal = normalize(cross(cameraWpDx, cameraWpDy));
    //normal could ba calculated backwards. so if facing other way we flip it. might not be correct
    if (dot(normal, cameraRelativeWorldPos) > 0.0){
        normal = -normal;
    }
    return normal;
}

vec2 lensUvToPictureUv(vec2 lensUv) {
    return (lensUv - 0.5) /PictureScale + 0.5;
}

float getHotspot(vec2 pictureUv){
    float r = length(pictureUv - 0.5);
    float radAtMin = 0.75;
    float minL = 0.6;
    float maxL = 1.1;
    return mix(minL, maxL, smoothstep(radAtMin, 0.0, r));
}


vec4 paintWall(float sceneDepth, vec3 cameraRelativeWorldPos) {
    if (sceneDepth >= 1.0) return vec4(0.0);

    vec3 normal = getSurfaceNormal(cameraRelativeWorldPos);
    vec3 lensRelativeWorldPos = cameraRelativeWorldPos - CameraToProjectorLens;
    //and this is again positon in world space but relative to the projector lens

    //if normal points AWAY from our lens ray it means lens isnt't actually hitting it and we are instead hitting the back of some geometry somehow
    if (dot(normal, lensRelativeWorldPos) >= 0.0) return vec4(0.0);


    //express the point on the wall interms of the lens basis
    vec4 lensClipPos = toLensProjectorClipSpace(cameraRelativeWorldPos);
    //now projector ray depth is simply the z since we are in our own basis
    float distFromLens = lensClipPos.w;
    if (distFromLens <= 0.0 || distFromLens > LensFar) return vec4(0.0);


    //given a point in lens space project onto flat uv space by dividing w
    //this is essentially the position inside the beam as seen frm the projector. uv space so from 0 to 1
    vec2 lensUv = lensClipToUv(lensClipPos);
    if (isOutsideUnitSquare(lensUv)) return vec4(0.0);

    //scale so we keep picture correct ratio. discard points outside so no cinamatic black bars. todo: might add a config here
    vec2 pictureUv = lensUvToPictureUv(lensUv);
    if (isOutsideUnitSquare(pictureUv)) return vec4(0.0);

    vec3 lensToHit = normalize(lensRelativeWorldPos);
    float surfaceDot = -dot(normal,lensToHit );
    if (isInShadow(lensUv, distFromLens, surfaceDot)) return vec4(0.0);

    //finally picks the color.

    //simple blur effect
    float defocus = getDefocus(distFromLens);
    float alpha = getEdgeFade(pictureUv, defocus);
    vec3 col = samplePictureDefocused(pictureUv + getWobble(), defocus);
    col *= getDistanceFalloff(distFromLens);
    //grazing angle dim
    col *= mix(0.01, 1.0, surfaceDot);
    //hot spot in midlde
    col *= getHotspot(pictureUv);
    col *= getWallAlbedo(lensUv);
    return vec4(col, alpha);
}

//picture color of the beam at this point
vec3 sampleBeam(vec3 cameraRelativePos) {
    vec4 lensClipPos = toLensProjectorClipSpace(cameraRelativePos);
    //behind the lens w flips the sign of uv. must  check it first
    if (lensClipPos.w <= 0.0) return vec3(0.0);

    vec2 lensUv = lensClipToUv(lensClipPos);
    if (isOutsideUnitSquare(lensUv) || isInShadow(lensUv, lensClipPos.w, 1.0)) return vec3(0.0); //cosA not really true here
    vec2 pictureUv = lensUvToPictureUv(lensUv);
    if (isOutsideUnitSquare(pictureUv)) return vec3(0.0);
    float picStrength = 0.8;
    float baseStrength = 1- picStrength;
    float falloff = getDistanceFalloff(lensClipPos.w)*0.9;
    //gaussian spread, inverse square
    float spread = 1.0 / (1.0 + 0.05 * lensClipPos.w * lensClipPos.w);
    //has stostay here sinceit depends on sample point
    float fog = linear_fog_fade(length(cameraRelativePos), FogStart, FogEnd);
    return (baseStrength + picStrength * samplePicture(pictureUv)) * falloff * spread * fog;
}

vec4 paintBeam(vec3 cameraRelativeWorldPos) {
    if (BeamStrength <= 0.0) return vec4(0.0);

    const int steps = 22;
    vec3 sum = vec3(0.0);
    float jitter = getPixelJitter();
    for (int i = 0; i < steps; i++) {
        float t = (float(i)+jitter ) / float(steps);
        sum += sampleBeam(cameraRelativeWorldPos * t);
    }

    vec3 col = sum * length(cameraRelativeWorldPos) / float(steps) * BeamStrength;
    return vec4(col, 0.3);
}

void main() {
    float sceneDepth = texelFetch(Sampler4, ivec2(gl_FragCoord.xy), 0).r;
    vec3 cameraRelativeWorldPos = getCameraRelativeWorldPos(sceneDepth);
    vec4 wall = paintWall(sceneDepth, cameraRelativeWorldPos);
    vec4 beam = paintBeam(cameraRelativeWorldPos);
    float wallFog = linear_fog_fade(length(cameraRelativeWorldPos), FogStart, FogEnd);
    vec3 wallCol = wall.rgb * wall.a * Intensity * 2.0 * wallFog;
    fragColor = vec4(wallCol + beam.rgb, 1.0);
}
