package dev.kittenaddons;

import java.util.HashMap;
import java.util.Map;

import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class HitPreview {
    private record Hits(ClientLevel level, Map<UUID, EntityType<?>> mobs) {}
    private static Hits hits;

    private HitPreview() {}

    static void tick(Minecraft mc) {
        if (mc.level == null || !KittenAddonsClient.holdingRecognizedBlade(mc)) {
            clear();
            return;
        }
        Vec3 feet = mc.player.position();
        double radius = KittenAddonsClient.config.radius();
        // The broad-phase query uses strict box intersection. Include touching edges
        // and apply the exact inclusive radius check to each candidate below.
        AABB nearby = new AABB(feet, feet).inflate(radius + 1e-7);
        Map<UUID, EntityType<?>> mobs = new HashMap<>();
        for (LivingEntity mob : mc.level.getEntitiesOfClass(LivingEntity.class, nearby)) {
            if (mob == mc.player || mob instanceof Player || mob instanceof ArmorStand
                    || !mob.isAlive() || mob.isRemoved()
                    || (KittenAddonsClient.config.ignoreInvisibleMobs && mob.isInvisible())) continue;
            var config = KittenAddonsClient.config;
            if (config.mobFilter && !config.allowedMobTypes.contains(
                    BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString())) continue;
            if (withinRadius(feet, mob.getBoundingBox(), radius)) mobs.put(mob.getUUID(), mob.getType());
        }
        hits = new Hits(mc.level, Map.copyOf(mobs));
    }

    static boolean withinRadius(Vec3 feet, AABB box, double radius) {
        double edgeDx = Math.max(Math.max(box.minX - feet.x, 0), feet.x - box.maxX);
        double edgeDy = Math.max(Math.max(box.minY - feet.y, 0), feet.y - box.maxY);
        double edgeDz = Math.max(Math.max(box.minZ - feet.z, 0), feet.z - box.maxZ);
        return edgeDx <= radius && edgeDy <= radius && edgeDz <= radius;
    }

    static void clear() { hits = null; }

    static int count(Minecraft mc) {
        return KittenAddonsClient.config.hyperionModuleEnabled && hits != null && hits.level == mc.level ? hits.mobs.size() : -1;
    }

    static Map<UUID, EntityType<?>> mobs(Minecraft mc) {
        return KittenAddonsClient.config.hyperionModuleEnabled && hits != null && hits.level == mc.level ? hits.mobs : Map.of();
    }

    public static boolean shouldOutline(Entity entity) {
        Minecraft mc = Minecraft.getInstance();
        return KittenAddonsClient.config.hyperionModuleEnabled && KittenAddonsClient.config.hitOutlines && !mc.gui.hud.isHidden()
                && hits != null && hits.level == mc.level && entity.level() == hits.level
                && entity.isAlive() && hits.mobs.containsKey(entity.getUUID());
    }
}
