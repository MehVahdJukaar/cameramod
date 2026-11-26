package net.mehvahdjukaar.vista.common.projector;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.FrontAndTop;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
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
    private final Vec3[] farCorners;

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
        this.farCorners = calculateFarCorners();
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

        for (int depth = 0; depth < maxDepth; depth++) {
            //go in slices each getting larger
            BlockPos center = originPos.relative(front, depth);
            //usng next slice depth as thats wider. also  +0.5 of buffer to be sure
            int nextDepth = depth+1;
            int halfW = Mth.floor((tanHalfFov * aspectRatio *nextDepth) + 0.5);
            int halfH = Mth.floor((tanHalfFov * nextDepth) + 0.5);

            BlockPos min = center.relative(side, -halfW).relative(top, -halfH);
            BlockPos max = center.relative(side, halfW).relative(top, halfH);
            boolean blocksAllLight = scanSlice(level, min, max);
            if (blocksAllLight) break;
        }
    }

    //true if iteration should stop as all were light blocking
    private boolean scanSlice(Level level, BlockPos min, BlockPos max) {
        boolean allFull = true;
        for (BlockPos p : BlockPos.betweenClosed(min, max)) {
            BlockState state = level.getBlockState(p);
            if (!state.isAir()) {
                shadowCasters.add(p.immutable());
            }
            if (!state.isCollisionShapeFullBlock(level, p)) {
                allFull = false;
            }
        }
        return allFull;
    }

    public List<BlockPos> getShadowCasters() {
        return shadowCasters;
    }

    private Vec3[] calculateFarCorners() {
        Vec3 far = origin.add(forward.scale(maxDepth));

        Vec3 x = right.scale(tanHalfFov * aspectRatio * maxDepth);
        Vec3 y = up.scale(tanHalfFov * maxDepth);
        return new Vec3[]{far.subtract(x).subtract(y), far.add(x).subtract(y), far.add(x).add(y), far.subtract(x).add(y)};
    }

    //pls do  NOT modify this array. todo. do better
    public Vec3[] getFarCorners(){
        return farCorners;
    }

    public Vec3 getRandomPointInside(RandomSource r) {
        float depth = maxDepth * (float) Math.cbrt(r.nextFloat());
        float h = tanHalfFov * depth;
        return origin.add(forward.scale(depth))
                .add(right.scale((r.nextFloat() * 2 - 1) * h * aspectRatio))
                .add(up.scale((r.nextFloat() * 2 - 1) * h));
    }

    public AABB getContainingBoundingBox() {
        return new AABB(origin, farCorners[0]).minmax(new AABB(origin, farCorners[2]));
    }


}
