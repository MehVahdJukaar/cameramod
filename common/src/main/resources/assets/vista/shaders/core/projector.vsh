#version 150

in vec3 Position;
in vec2 UV0;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec2 texCoord0;
flat out mat4 ndcToWorld;

void main() {
    mat4 mat = ProjMat * ModelViewMat;

    gl_Position = mat * vec4(Position, 1.0);

    texCoord0 = UV0;
    //we'll need this later
    ndcToWorld = inverse(mat);
}
