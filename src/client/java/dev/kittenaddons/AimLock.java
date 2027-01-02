package dev.kittenaddons;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.DisplaySlot;

public final class AimLock {
    private static final BlockPos LIVID_CEILING = new BlockPos(5, 108, 43);
    private static ClientLevel world;
    private static LivingEntity target;
    private static Vec3 offset;
    private static boolean lividTarget;
    private static int lastColor = -1;
    private static int stableTicks;
    private record Named(LivingEntity mob, boolean mini, int lividColor) {}

    private AimLock() {}

    static void clear() {
        world = null;
        target = null;
        offset = null;
        lividTarget = false;
        lastColor = -1;
        stableTicks = 0;
    }

    private static boolean available(Minecraft mc) {
        return KittenAddonsClient.config.aimLock.enabled && CombatTracker.active(mc)
                && mc.gui.screen() == null && mc.getCameraEntity() == mc.player;
    }

    private static boolean active(Minecraft mc) {
        return available(mc) && KittenAddonsClient.aimLockKey != null && KittenAddonsClient.aimLockKey.isDown();
    }

    static String floor(Minecraft mc) {
        var board = mc.level.getScoreboard();
        var objective = board.getDisplayObjective(DisplaySlot.SIDEBAR);
        var team = board.getPlayersTeam(mc.player.getScoreboardName());
        if (team != null && team.getColor().isPresent()) {
            var alternate = board.getDisplayObjective(team.getColor().get().displaySlot());
            if (alternate != null) objective = alternate;
        }
        if (objective == null) return null;
        for (var entry : board.listPlayerScores(objective)) {
            var rowTeam = board.getPlayersTeam(entry.owner());
            String prefix = rowTeam == null ? "" : rowTeam.getPlayerPrefix().getString();
            String suffix = rowTeam == null ? "" : rowTeam.getPlayerSuffix().getString();
            String result = AimLockRules.floor(prefix + entry.ownerName().getString() + suffix);
            if (result == null) result = AimLockRules.floor(prefix + entry.owner() + suffix);
            if (result != null) return result;
        }
        return null;
    }

    private static boolean liveNpc(Minecraft mc, LivingEntity mob) {
        if (mob == mc.player || mob instanceof ArmorStand || !mob.isAlive() || mob.isRemoved()
                || mob.isInvisible() || mob.isSpectator()) return false;
        if (mob instanceof Player && mc.getConnection() != null) {
            var info = mc.getConnection().getPlayerInfo(mob.getUUID());
            if (info != null && mc.getConnection().getListedOnlinePlayers().contains(info)) return false;
        }
        return true;
    }

    private static Component label(Entity e) {
        Component name = e.getCustomName();
        if (name == null && e instanceof Display.TextDisplay display && display.textRenderState() != null)
            name = display.textRenderState().text();
        return name;
    }

    private static int lividColor(Component name) {
        if (name == null || !AimLockRules.lividName(name.getString())) return -1;
        StringBuilder text = new StringBuilder();
        List<Integer> colors = new ArrayList<>();
        name.visit((style, part) -> {
            text.append(part);
            int color = style.getColor() == null ? -1 : style.getColor().getValue();
            for (int i = 0; i < part.length(); i++) colors.add(color);
            return Optional.empty();
        }, Style.EMPTY);
        int index = text.toString().toLowerCase(Locale.ROOT).indexOf("livid");
        if (index < 0) return -1;
        int color = colors.get(index);
        for (int i = index; i < index+5; i++) if (colors.get(i) != color) return -1;
        return color;
    }

    private static List<Named> identify(Minecraft mc, List<LivingEntity> bodies, AABB area, boolean findLivid) {
        Map<LivingEntity, Named> named = new LinkedHashMap<>();
        for (LivingEntity body : bodies) {
            Component name = body.getDisplayName();
            Component custom = body.getCustomName();
            boolean mini = AimLockRules.minibossName(body.getName().getString())
                    || (custom != null && AimLockRules.minibossName(custom.getString()));
            int color = findLivid ? AimLockRules.lividCloneColor(body.getName().getString()) : -1;
            if (color < 0 && findLivid) color = lividColor(name);
            if (color < 0 && findLivid) color = lividColor(custom);
            if (mini || color >= 0) named.put(body, new Named(body, mini, color));
        }
        // Nametags may be separate armor stands or text displays rather than the mob itself.
        for (Entity marker : mc.level.getEntitiesOfClass(Entity.class, area.inflate(2))) {
            if (!(marker instanceof ArmorStand || marker instanceof Display.TextDisplay)) continue;
            Component name = label(marker);
            if (name == null) continue;
            boolean mini = CombatText.mini(name.getString()) != null;
            int color = findLivid ? lividColor(name) : -1;
            if (!mini && color < 0) continue;
            LivingEntity best = null;
            double first = Double.POSITIVE_INFINITY, second = Double.POSITIVE_INFINITY;
            for (LivingEntity body : bodies) {
                double dx = marker.getX() - body.getX(), dz = marker.getZ() - body.getZ();
                double dy = marker.getY() - body.getBoundingBox().maxY;
                double horizontal = dx*dx + dz*dz;
                if (horizontal > .75*.75 || dy < -1 || dy > 1.8) continue;
                double score = horizontal + dy*dy*.12;
                if (score < first) { second = first; first = score; best = body; }
                else if (score < second) second = score;
            }
            if (best == null || second - first < .08) continue;
            Named existing = named.get(best);
            if (existing != null) {
                if (existing.lividColor >= 0 && color >= 0 && existing.lividColor != color) continue;
                mini |= existing.mini;
                if (color < 0) color = existing.lividColor;
            }
            named.put(best, new Named(best, mini, color));
        }
        return List.copyOf(named.values());
    }

    static void tick(Minecraft mc) {
        if (!available(mc)) { clear(); return; }
        boolean holding = active(mc);
        var s = KittenAddonsClient.config.aimLock;
        boolean spray = s.autoIceSpray && (holding || !s.sprayRequiresKey)
                && LividSprayTracker.isWand(mc.player.getMainHandItem());
        if (!holding && !spray) { clear(); return; }
        if (world != mc.level) { clear(); world = mc.level; }
        String floor = floor(mc);
        if (floor == null) { clear(); return; }
        boolean findLivid = s.livid && AimLockRules.lividFloor(floor);
        if (!holding && !findLivid) { clear(); return; }
        int ceiling = -1;
        if (findLivid && mc.level.isLoaded(LIVID_CEILING) && !mc.player.hasEffect(MobEffects.BLINDNESS)) {
            var state = mc.level.getBlockState(LIVID_CEILING);
            ceiling = AimLockRules.ceilingColor(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        }
        if (ceiling != lastColor) { lastColor = ceiling; stableTicks = 0; }
        else if (stableTicks < 2) stableTicks++;

        Vec3 eye = mc.player.getEyePosition();
        AABB area = new AABB(eye, eye).inflate(findLivid ? Math.max(42, s.range + 2) : s.range + 2);
        List<LivingEntity> bodies = mc.level.getEntitiesOfClass(LivingEntity.class, area, e -> liveNpc(mc, e));
        List<Named> named = identify(mc, bodies, area, findLivid);
        List<Named> livids = named.stream().filter(n -> n.lividColor >= 0).toList();

        LivingEntity chosen = null;
        boolean isLivid = false;
        if (findLivid && !livids.isEmpty()) {
            // Never select a clone by distance. Require an unambiguous colour match.
            final int real = ceiling;
            if (real >= 0 && stableTicks >= 1 && livids.stream().map(Named::lividColor).distinct().count() >= 2) {
                List<Named> matching = livids.stream().filter(n -> n.lividColor == real).toList();
                if (matching.size() == 1) { chosen = matching.getFirst().mob; isLivid = true; }
            }
        } else if (s.miniboss && holding) {
            if (!lividTarget && target != null && named.stream().anyMatch(n -> n.mini && n.mob == target)
                    && target.distanceToSqr(mc.player) <= s.range*s.range) chosen = target;
            if (chosen == null) {
                double bestAngle = s.acquireAngle;
                for (var n : named) {
                    if (!n.mini || n.mob.distanceToSqr(mc.player) > s.range*s.range) continue;
                    var d = n.mob.getBoundingBox().getCenter().subtract(eye);
                    var rot = AimLockRules.rotation(d.x, d.y, d.z);
                    double angle = AimLockRules.angle(mc.player.getYRot(), mc.player.getXRot(), rot[0], rot[1]);
                    if (angle < bestAngle && mc.player.hasLineOfSight(n.mob)) { bestAngle = angle; chosen = n.mob; }
                }
            }
        }
        double targetRange = isLivid && spray ? Math.max(s.range, LividSprayRules.RANGE + 2) : s.range;
        if (chosen == null || chosen.distanceToSqr(mc.player) > targetRange*targetRange) {
            target = null; offset = null; lividTarget = false; return;
        }
        target = chosen;
        lividTarget = isLivid;
        offset = holding && chosen.distanceToSqr(mc.player) <= s.range*s.range ? aimPoint(mc, chosen, bodies, s.avoidMobs) : null;
        if (holding) apply(mc);
        if (isLivid && spray) LividSprayTracker.trySpray(mc, chosen);
    }

    private static Vec3 aimPoint(Minecraft mc, LivingEntity mob, List<LivingEntity> bodies, boolean avoid) {
        var box = mob.getBoundingBox();
        var eye = mc.player.getEyePosition();
        // Sample the body itself, not the floating health label. Prefer a clear ray.
        double[] fractions = {.58, .84, .30};
        double[] sides = {.5, .18, .82};
        Vec3 fallback = null;
        for (double y : fractions) for (double x : sides) for (double z : sides) {
            Vec3 point = new Vec3(box.minX + (box.maxX-box.minX)*x,
                    box.minY + (box.maxY-box.minY)*y, box.minZ + (box.maxZ-box.minZ)*z);
            if (mc.level.clip(new ClipContext(eye, point, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, mc.player)).getType() != HitResult.Type.MISS) continue;
            if (fallback == null) fallback = point;
            if (!avoid || bodies.stream().noneMatch(e -> e != mob
                    && (e.getBoundingBox().contains(eye) || e.getBoundingBox().clip(eye, point).isPresent())))
                return point.subtract(mob.position());
        }
        return fallback == null ? null : fallback.subtract(mob.position());
    }

    // Called after ordinary mouse movement so the held key maintains aim between ticks.
    public static void apply(Minecraft mc) {
        if (!active(mc) || world != mc.level || target == null || offset == null || !liveNpc(mc, target)) return;
        if (lividTarget && (mc.player.hasEffect(MobEffects.BLINDNESS)
                || !mc.level.isLoaded(LIVID_CEILING)
                || AimLockRules.ceilingColor(BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(LIVID_CEILING).getBlock()).toString()) != lastColor)) return;
        if (target.distanceToSqr(mc.player) > Math.pow(KittenAddonsClient.config.aimLock.range, 2)) return;
        Vec3 d = target.position().add(offset).subtract(mc.player.getEyePosition());
        if (d.lengthSqr() < 1e-8) return;
        double[] rot = AimLockRules.rotation(d.x, d.y, d.z);
        mc.player.setYRot(mc.player.getYRot() + net.minecraft.util.Mth.wrapDegrees((float)rot[0] - mc.player.getYRot()));
        mc.player.setXRot((float)rot[1]);
    }
}
