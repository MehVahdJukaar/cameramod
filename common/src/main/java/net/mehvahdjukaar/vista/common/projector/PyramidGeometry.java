package net.mehvahdjukaar.vista.common.projector;

import net.mehvahdjukaar.moonlight.api.util.math.Vec2i;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.FrontAndTop;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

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
    private final Map<BlockPos, BlockState> shadowCasters = new LinkedHashMap<>();
    private final Vec3[] farCorners;
    private final int depthRaysCount;
    //how far light gets for each cell of a depth ray. flattened array
    private final float[] depthRays;
    private final float centerDepth;

    //TODO: rethink the orientation deal . might want to take quaternion instead. same for Pos
    public PyramidGeometry(Level level, BlockPos pos, FrontAndTop orientation, float fov,
                           float aspectRatio, float maxDepth, int depthRaysCount) {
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
        this.depthRaysCount = depthRaysCount;
        this.depthRays = castLightDepths(level, depthRaysCount);
        BlockHitResult mid = clip(level, 0, 0);
        this.centerDepth = mid.getType() == HitResult.Type.MISS ? maxDepth :
                (float) mid.getLocation().subtract(origin).dot(forward);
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
                shadowCasters.put(p.immutable(), state);
            }
            if (!state.isCollisionShapeFullBlock(level, p)) {
                allFull = false;
            }
        }
        return allFull;
    }

    public Set<BlockPos> getShadowCasters() {
        return shadowCasters.keySet();
    }

    //u and v are go from -1 to 1 so 0,0 shoots aer ray from the center
    //same as the level one but only of my geometry
    public BlockHitResult clip(BlockGetter level, float u, float v) {
        Vec3 dir = forward.add(right.scale(u * tanHalfFov * aspectRatio)).add(up.scale(v * tanHalfFov));
        Vec3 from = origin;
        Vec3 to = origin.add(dir.scale(maxDepth));
        return BlockGetter.traverseBlocks(from, to, this, (pyramid, pos) -> {
            BlockState state = pyramid.shadowCasters.get(pos);
            if (state == null) return null;
            VoxelShape shape = state.getShape(level, pos);
            return level.clipWithInteractionOverride(from, to, pos, shape, state);
        }, pyramid -> {
            Vec3 back = from.subtract(to);
            return BlockHitResult.miss(to, Direction.getNearest(back.x, back.y, back.z), BlockPos.containing(to));
        });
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


    private float[] castLightDepths(Level level, int depthRaysCount) {
        float[] depths = new float[depthRaysCount * depthRaysCount];
        for (int i = 0; i < depthRaysCount; i++) {
            float u = (i + 0.5f) / depthRaysCount * 2 - 1;
            for (int j = 0; j < depthRaysCount; j++) {
                float v = (j + 0.5f) / depthRaysCount * 2 - 1;
                BlockHitResult hit = clip(level, u, v);
                depths[i * depthRaysCount + j] = hit.getType() == HitResult.Type.MISS ? maxDepth :
                        (float) hit.getLocation().subtract(origin).dot(forward);
            }
        }
        return depths;
    }

    @Nullable
    public Vec3 getRandomPointInside(RandomSource r) {
        float u = r.nextFloat() * 2 - 1;
        float v = r.nextFloat() * 2 - 1;
        float depth = maxDepth * (float) Math.cbrt(r.nextFloat());

        int i = (int) ((u + 1) * 0.5f * depthRaysCount);
        int j = (int) ((v + 1) * 0.5f * depthRaysCount);
        if (depth > depthRays[i * depthRaysCount + j]) return null;

        float h = tanHalfFov * depth;
        return origin.add(forward.scale(depth))
                .add(right.scale(u * h * aspectRatio))
                .add(up.scale(v * h));
    }

    public float getCenterDepth() {
        return centerDepth;
    }

    //so we can treat this like a tv
    public Vec2i getFocusedPictureSize() {
        float h = 2 * tanHalfFov * centerDepth;
        return new Vec2i(Math.max(1, Math.round(h * aspectRatio)), Math.max(1, Math.round(h)));
    }

    public AABB getContainingBoundingBox() {
        return new AABB(origin, farCorners[0]).minmax(new AABB(origin, farCorners[2]));
    }


}
