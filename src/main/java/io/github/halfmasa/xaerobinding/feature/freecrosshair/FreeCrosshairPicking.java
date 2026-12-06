package io.github.halfmasa.xaerobinding.feature.freecrosshair;

//#if MC >= 1.21.1
import io.github.halfmasa.xaerobinding.compat.MinecraftClientCompat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

public final class FreeCrosshairPicking {
    private FreeCrosshairPicking() {}
    //#if MC >= 26.1.2
    private static final Matrix4f INVERSE = new Matrix4f();
    //#endif
    private static final Vector4f POINT = new Vector4f();

    /** Null means leave vanilla picking untouched. */
    public static Vec3 direction(Entity entity, float partialTicks) {
        Camera camera = MinecraftClientCompat.getMainCamera(Minecraft.getInstance());
        if (!camera.isInitialized() || camera.entity() != entity) return null;
        // Screen coordinates -> NDC -> camera-relative world direction.
        //#if MC >= 26.1.2
        camera.getViewRotationProjectionMatrix(INVERSE).invert();
        POINT.set((float)(FreeCrosshair.x() * 2 - 1),
                  (float)(1 - FreeCrosshair.y() * 2), 0, 1);
        INVERSE.transform(POINT);
        //#else
        //$$ Minecraft client = Minecraft.getInstance();
        //$$ var renderer = (io.github.halfmasa.xaerobinding.mixin.FreeCrosshairFovAccessor) client.gameRenderer;
        //$$ double fov = renderer.halfmasa$getCrosshairFov(camera, partialTicks, true);
        //$$ double halfHeight = Math.tan(Math.toRadians(fov) / 2.0);
        //$$ double aspect = (double) client.getWindow().getWidth() / Math.max(1, client.getWindow().getHeight());
        //$$ POINT.set((float)((1 - FreeCrosshair.x() * 2) * halfHeight * aspect),
        //$$           (float)((1 - FreeCrosshair.y() * 2) * halfHeight), 1, 0);
        //$$ camera.rotation().transform(POINT);
        //#endif
        if (!Float.isFinite(POINT.x) || !Float.isFinite(POINT.y)
                || !Float.isFinite(POINT.z)) return null;
        Vec3 d = new Vec3(POINT.x, POINT.y, POINT.z).normalize();
        if (d.lengthSqr() < 1e-10) return null;
        // The projection uses a camera-relative position; guard orientation conventions.
        //#if MC >= 1.21.11
        var forward = camera.forwardVector();
        //#else
        //$$ var forward = camera.getLookVector();
        //#endif
        if (d.dot(new Vec3(forward.x(), forward.y(), forward.z())) < 0) d = d.scale(-1);
        return d;
    }

    /** Respect both supplied vanilla reach values and block occlusion. */
    public static HitResult pick(Entity entity, double blockRange, double entityRange, float partialTicks) {
        Vec3 direction = direction(entity, partialTicks);
        if (direction == null) return null;
        Vec3 start = entity.getEyePosition(partialTicks);
        double reach = Math.max(blockRange, entityRange);
        Minecraft client = Minecraft.getInstance();
        if (!client.options.getCameraType().isFirstPerson()) {
            Camera camera = MinecraftClientCompat.getMainCamera(client);
            //#if MC >= 1.21.8
            Vec3 cameraStart = camera.position();
            //#else
            //$$ Vec3 cameraStart = camera.getPosition();
            //#endif
            Vec3 cameraEnd = cameraStart.add(direction.scale(reach + cameraStart.distanceTo(start)));
            BlockHitResult cameraBlock = entity.level().clip(new ClipContext(cameraStart, cameraEnd,
                    ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, entity));
            Vec3 aim = cameraBlock.getType() == HitResult.Type.MISS ? cameraEnd : cameraBlock.getLocation();
            Vec3 sight = aim.subtract(cameraStart);
            EntityHitResult cameraEntity = ProjectileUtil.getEntityHitResult(entity, cameraStart, aim,
                    new AABB(cameraStart, aim).inflate(1),
                    candidate -> !candidate.isSpectator() && candidate.isPickable(), sight.lengthSqr());
            if (cameraEntity != null && cameraEntity.getLocation().distanceToSqr(cameraStart) < sight.lengthSqr()) {
                aim = cameraEntity.getLocation();
            }
            Vec3 playerAim = aim.subtract(start);
            if (playerAim.lengthSqr() > 1e-10) direction = playerAim.normalize();
        }
        Vec3 end = start.add(direction.scale(reach));
        BlockHitResult block = entity.level().clip(new ClipContext(start, end,
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, entity));
        double blockDistSq = block.getType() == HitResult.Type.MISS
                ? reach * reach : start.distanceToSqr(block.getLocation());
        double entityLimit = Math.min(entityRange * entityRange, blockDistSq);
        if (entityLimit > 0) {
            Vec3 delta = direction.scale(Math.sqrt(entityLimit));
            EntityHitResult target = ProjectileUtil.getEntityHitResult(entity, start, start.add(delta),
                    entity.getBoundingBox().expandTowards(delta).inflate(1),
                    candidate -> !candidate.isSpectator() && candidate.isPickable(), entityLimit);
            if (target != null) {
                double d = start.distanceToSqr(target.getLocation());
                if (d <= entityRange * entityRange && (block.getType() == HitResult.Type.MISS || d < blockDistSq)) return target;
            }
        }
        if (block.getType() != HitResult.Type.MISS && blockDistSq <= blockRange * blockRange) return block;
        Vec3 miss = start.add(direction.scale(blockRange));
        //#if MC > 1.21.1
        return BlockHitResult.miss(miss, Direction.getApproximateNearest(direction.scale(-1)), BlockPos.containing(miss));
        //#else
        //$$ return BlockHitResult.miss(miss, Direction.getNearest(direction.scale(-1)), BlockPos.containing(miss));
        //#endif
    }
}
//#endif
