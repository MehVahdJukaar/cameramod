package net.mehvahdjukaar.vista.common.projector;

import net.mehvahdjukaar.moonlight.api.util.math.Vec2i;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import org.joml.*;

import java.lang.Math;
import java.util.*;
import java.util.function.Predicate;

//basically the geometry of the light cone (its a pyramid in reality)
//used by both renderer ans shadowmap
public class PyramidGeometry {
    public static final float LENS_NEAR = 0.05f;

    public final Vec3 origin;
    //has +z as forward and +y as up
    public final Quaternionfc rotation;
    //pre computed rotation basis for efficency
    public final Vec3 forward;
    public final Vec3 up;
    public final Vec3 right;
    public final Vec3 beamForward;

    //in degrees. like vanilla 
    public final float fov;
    //pre caculated tangent of half  the fov. distance from of center of image to the left edge when distance from camera is 1 
    public final float tanHalfFov;
    public final float skewX;
    public final float skewY;
    //width / height
    public final float aspectRatio;
    public final float maxDepth;
    //4 slanted planes delimiting the cone
    private final Plane[] sides;
    //lens relative world to lens clip space
    private final Matrix4fc lensRelativeToLensClip;
    //blocks intersecting in the cone that affect shadows
    private final Map<BlockPos, BlockState> shadowCasters = new LinkedHashMap<>();
    private final Vec3[] farCorners;
    private final int depthRaysCount;
    //how far light gets for each cell of a depth ray. flattened array
    private final float[] depthRays;
    private final float centerDepth;
    private boolean stale;

    public PyramidGeometry(Level level, Vec3 origin, Quaternionfc rotation, float fov, float yaw, float pitch,
                           float aspectRatio, float maxDepth, int depthRaysCount) {
        this.rotation = new Quaternionf(rotation);
        this.forward = new Vec3(rotation.transform(new Vector3f(0, 0, 1)));
        this.up = new Vec3(rotation.transform(new Vector3f(0, 1, 0)));
        this.right = forward.cross(up);
        this.origin = origin;
        this.fov = fov;
        this.tanHalfFov = (float) Math.tan(fov * Mth.DEG_TO_RAD * 0.5f);
        this.skewX = (float) Math.tan(yaw * Mth.DEG_TO_RAD);
        this.skewY = (float) Math.tan(pitch * Mth.DEG_TO_RAD);
        this.beamForward = forward.add(right.scale(skewX)).add(up.scale(skewY));

        this.aspectRatio = aspectRatio;
        this.maxDepth = maxDepth;
        this.sides = calculateSides();
        this.lensRelativeToLensClip = calculateLensRelativeToLensClip();
        this.farCorners = calculateFarCorners();
        gatherShadowCasters(level);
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
                .mul(new Matrix4f().m20(-skewX).m21(-skewY))
                .mul(rotation);
    }

    private void gatherShadowCasters(Level level) {
        forEachSlice(slice -> {
            boolean blocksAllLight = true;
            for (BlockPos pos : slice) {
                BlockState state = level.getBlockState(pos);
                if (!state.isAir()) {
                    shadowCasters.put(pos, state);
                }
                if (blocksAllLight && !state.isCollisionShapeFullBlock(level, pos)) {
                    blocksAllLight = false;
                }
            }
            return !blocksAllLight;
        });
    }

    public Set<BlockPos> getShadowCasters() {
        return shadowCasters.keySet();
    }

    public void onBlockChanged(BlockPos pos) {
        if (!stale && contains(pos) && getContainingBoundingBox().inflate(1).contains(pos.getCenter())) {
            stale = true;
        }
    }

    public boolean isStale() {
        return stale;
    }

    //u and v are go from -1 to 1 so 0,0 shoots aer ray from the center
    //same as the level one but only of my geometry
    public BlockHitResult clip(BlockGetter level, float u, float v) {
        Vec3 dir = beamForward.add(right.scale(u * tanHalfFov * aspectRatio)).add(up.scale(v * tanHalfFov));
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
        return cornersAround(origin.add(beamForward.scale(maxDepth)), tanHalfFov * aspectRatio * maxDepth, tanHalfFov * maxDepth);
    }

    //counter clockwise from bottom left
    public Vec3[] cornersAround(Vec3 center, double halfW, double halfH) {
        Vec3 x = right.scale(halfW);
        Vec3 y = up.scale(halfH);
        return new Vec3[]{
                center.subtract(x).subtract(y),
                center.add(x).subtract(y),
                center.add(x).add(y),
                center.subtract(x).add(y)};
    }

    private Plane[] calculateSides() {
        float tanHalfW = tanHalfFov * aspectRatio;
        return new Plane[]{
                Plane.of(right.subtract(forward.scale(tanHalfW + skewX))),
                Plane.of(right.reverse().subtract(forward.scale(tanHalfW - skewX))),
                Plane.of(up.subtract(forward.scale(tanHalfFov + skewY))),
                Plane.of(up.reverse().subtract(forward.scale(tanHalfFov - skewY)))
        };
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
        return origin.add(beamForward.scale(depth))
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
        return crossSectionAt(maxDepth).minmax(new AABB(origin, origin));
    }

    //visits blocks in this cone in 1 block thick slices along forward dir
    public void forEachSlice(Predicate<List<BlockPos>> visitor) {
        //closest forward axis
        Direction forwardDir = Direction.getNearest(this.forward);
        Direction.Axis forwardAxis = forwardDir.getAxis();

        //same vectors with the forward axis swapped into z, so columns can always run along z
        Vec3 columnForward = swapZWith(forwardAxis, forward);
        Vec3 columnOrigin = swapZWith(forwardAxis, origin);

        List<BlockPos> blocks = new ArrayList<>();
        for (int slice = 0; slice <= maxDepth + 1; slice++) {
            double sliceNear = slice - 0.5;
            double sliceFar = slice + 0.5;
            AABB bounds = crossSectionAt(Math.max(0, sliceNear))
                    .minmax(crossSectionAt(sliceFar))
                    .inflate(1.5);
            Vec3 min = swapZWith(forwardAxis, bounds.getMinPosition());
            Vec3 max = swapZWith(forwardAxis, bounds.getMaxPosition());

            blocks.clear();
            //aaa math incoming
            for (int u = Mth.floor(min.x); u <= Mth.floor(max.x); u++) {
                for (int v = Mth.floor(min.y); v <= Mth.floor(max.y); v++) {
                    Vec3 baseCenter = new Vec3(u + 0.5, v + 0.5, 0.5);
                    double baseDepth = baseCenter.subtract(columnOrigin).dot(columnForward);
                    double wAtNear = (sliceNear - baseDepth) / columnForward.z;
                    double wAtFar = (sliceFar - baseDepth) / columnForward.z;

                    int minW = Mth.ceil(Math.min(wAtNear, wAtFar));
                    int maxW = Mth.floor(Math.max(wAtNear, wAtFar));
                    for (int w = minW; w <= maxW; w++) {
                        BlockPos pos = swapZWith(forwardAxis, new BlockPos(u, v, w));
                        if (contains(pos)) {
                            blocks.add(pos);
                        }
                    }
                }
            }
            if (!blocks.isEmpty() && !visitor.test(blocks)) break;
        }
    }


    public boolean contains(BlockPos pos) {
        Vec3 p = pos.getCenter().subtract(origin);
        for (Plane s : sides) {
            if (s.isOutside(p)) {
                return false;
            }
        }
        return true;
    }

    private AABB crossSectionAt(double depth) {
        double halfW = tanHalfFov * aspectRatio * depth;
        double halfH = tanHalfFov * depth;
        return AABB.ofSize(origin.add(beamForward.scale(depth)),
                2 * (Math.abs(right.x) * halfW + Math.abs(up.x) * halfH),
                2 * (Math.abs(right.y) * halfW + Math.abs(up.y) * halfH),
                2 * (Math.abs(right.z) * halfW + Math.abs(up.z) * halfH));
    }

    private static Vec3 swapZWith(Direction.Axis axis, Vec3 v) {
        return switch (axis) {
            case X -> new Vec3(v.z, v.y, v.x);
            case Y -> new Vec3(v.x, v.z, v.y);
            case Z -> v;
        };
    }

    private static BlockPos swapZWith(Direction.Axis axis, BlockPos p) {
        return BlockPos.containing(swapZWith(axis, p.getCenter()));
    }

    private record Plane(double nx, double ny, double nz) {
        private static Plane of(Vec3 normal) {
            Vec3 n = normal.normalize();
            return new Plane(n.x, n.y, n.z);
        }

        private boolean isOutside(double x, double y, double z) {
            return x * nx + y * ny + z * nz > 1; //some wiggle room
        }

        private boolean isOutside(Vec3 v) {
            return isOutside(v.x, v.y, v.z);
        }
    }
}
