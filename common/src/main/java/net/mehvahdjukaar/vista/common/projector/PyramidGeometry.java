package net.mehvahdjukaar.vista.common.projector;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.FrontAndTop;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import java.util.ArrayList;
import java.util.List;

//basically the geometry of the light cone (its a pyramid in reality)
//used by both renderer ans shadowmap
public class PyramidGeometry {
    public static final float LENS_NEAR = 0.05f;

    public final Vec3 origin;
    //rotation basis. Not switching to quaternion or matrix since we use these often
    public final Vec3 forward;
    public final Vec3 up;
    public final Vec3 right;

    //in degrees. like vanilla 
    public final float fov;
    //pre caculated tangent of half  the fov. distance from of center of image to the left edge when distance from camera is 1 
    public final float tanHalfFov;
    //width / height
    public final float aspectRatio;
    public final float maxDepth;
    //lens relative world to lens clip space
    private final Matrix4fc lensRelativeToLensClip;
    //blocks intersecting in the cone that affect shadows
    private final List<BlockPos> shadowCasters = new ArrayList<>();

    //TODO: rethink the orientation deal . might want to take quaternion instead. same for Pos
    public PyramidGeometry(Level level, BlockPos pos, FrontAndTop orientation, float fov, float aspectRatio, float maxDepth) {
        this.forward = Vec3.atLowerCornerOf(orientation.front().getNormal());
        this.up = Vec3.atLowerCornerOf(orientation.top().getNormal());
        this.right = forward.cross(up);
        this.origin = pos.getCenter().add(forward.scale(0.51));
        this.fov = fov;
        this.tanHalfFov = (float) Math.tan(fov * Mth.DEG_TO_RAD * 0.5f);

        this.aspectRatio = aspectRatio;
        this.maxDepth = maxDepth;
        this.lensRelativeToLensClip = calculateLensRelativeToLensClip();

        gatherShadowCasters(level, orientation);
    }

    public Matrix4f getLensRelativeToLensClip() {
        return new Matrix4f(lensRelativeToLensClip);
    }

    private Matrix4f calculateLensRelativeToLensClip() {
        Matrix3f basis = new Matrix3f(right.toVector3f(), up.toVector3f(), forward.toVector3f());
        //projector prespective. remember for a pure rotation matrix transpose and inverse are the same
        Matrix4f rotation = new Matrix4f(basis.transpose());
        //projection matrixof the lens.TODO:check near plane matches projector block
        return new Matrix4f().perspectiveLH(fov * Mth.DEG_TO_RAD, aspectRatio, LENS_NEAR, maxDepth)
                .mul(rotation);
    }

    //here too might want to yeet orientation and use quaterion to be more genric. todo:
    private void gatherShadowCasters(Level level, FrontAndTop orientation) {
        Direction front = orientation.front();
        Direction top = orientation.top();
        Direction side = Direction.getNearest(right.x, right.y, right.z);
        BlockPos originPos = BlockPos.containing(origin);
        int rw = (int)(tanHalfFov*aspectRatio*maxDepth + 1);
        int rh = (int)(tanHalfFov*maxDepth + 1);

        for(int d = 0;d < maxDepth;d++) {
            BlockPos slice = originPos.relative(front, d);
            for (int i = -rw; i <= rw; i++) {
                for (int j = -rh; j <= rh; j++) {
                    BlockPos p = slice.relative(side, i).relative(top, j);
                    if (!level.getBlockState(p).isAir()) {
                        shadowCasters.add(p);
                    }
                }
            }
        }
    }

    public List<BlockPos> getShadowCasters() {
        return shadowCasters;
    }

}
