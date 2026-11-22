#version 150

uniform sampler2D Sampler0;
//not using 1 and 2 as they are from vanilla
//player view framebuffer. main framebuffer
uniform sampler2D Sampler3;


//camera relative world -> projector clip space. this does 2 things
uniform mat4 CameraRelativeToLensClip;

uniform float LensFar;
uniform vec2 SpriteDimensions;

in vec2 texCoord0;
flat in mat4 ndcToWorld;

out vec4 fragColor;

//w is the distance along the lens axis
vec4 toLensProjectorClipSpace(vec3 cameraRelativePos) {
    return CameraRelativeToLensClip * vec4(cameraRelativePos, 1.0);
}

vec2 lensClipToUv(vec4 lensClip) {
    vec3 ndc = lensClip.xyz / lensClip.w;
    return ndc.xy * 0.5 + 0.5;
}

bool isOutsideUnitSquare(vec2 uv) {
    return uv != clamp(uv, 0.0, 1.0);
}

void main() {
    vec2 mainFramebufferSize = vec2(textureSize(Sampler3, 0));
    vec2 screenUv = gl_FragCoord.xy / mainFramebufferSize;
    float sceneDepth = texture(Sampler3, screenUv).r;

    //unprojecting the pixel

    //normalized device coords, adding z and doing W shenanigan
    vec4 ndcCoord = vec4(vec3(screenUv, sceneDepth) * 2.0 - 1.0, 1.0);

    vec4 homogeneousWorldCoord = ndcToWorld * ndcCoord;
    //remove homogeneous to get location in world relative to player camera
    vec3 cameraRelativeWorldPos = homogeneousWorldCoord.xyz / homogeneousWorldCoord.w;
    //this above is the position of our screen pixel in camera space


    //express the point on the wall interms of the lens basis
    vec4 lensClipPos = toLensProjectorClipSpace(cameraRelativeWorldPos);
    //now projector ray depth is simply the z since we are in our own basis
    float distFromLens = lensClipPos.w;
    if (distFromLens <= 0.0 || distFromLens > LensFar) discard;


    //given a point in lens space project onto flat uv space by dividing w
    //this is essentially the position inside the beam as seen frm the projector. uv space so from 0 to 1
    vec2 lensUv = lensClipToUv(lensClipPos);
    if (isOutsideUnitSquare(lensUv)) discard;

    //finally picks the color.
    vec2 atlasUv = texCoord0 + vec2(lensUv.x, 1.0 - lensUv.y) * SpriteDimensions;
    fragColor = vec4(texture(Sampler0, atlasUv).rgb, 0.8);
}
