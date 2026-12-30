package dev.kittenaddons;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.phys.AABB;

final class SpiritEspTracker {
    private static ClientLevel world;
    private static boolean floorFour, thorn;

    static void clear() { world = null; floorFour = false; thorn = false; }

    static void tick(Minecraft mc) {
        if (!KittenAddonsClient.config.spiritEsp.enabled || !CombatTracker.active(mc)) { clear(); return; }
        if (world != mc.level) { clear(); world = mc.level; }
        var board = mc.level.getScoreboard();
        var objective = board.getDisplayObjective(DisplaySlot.SIDEBAR);
        var team = board.getPlayersTeam(mc.player.getScoreboardName());
        if (team != null && team.getColor().isPresent()) {
            var alternate = board.getDisplayObjective(team.getColor().get().displaySlot());
            if (alternate != null) objective = alternate;
        }
        if (objective == null) { floorFour = false; thorn = false; return; }
        boolean confirmed = false;
        for (var entry : board.listPlayerScores(objective)) {
            var rowTeam = board.getPlayersTeam(entry.owner());
            String prefix = rowTeam == null ? "" : rowTeam.getPlayerPrefix().getString();
            String suffix = rowTeam == null ? "" : rowTeam.getPlayerSuffix().getString();
            for (String line : List.of(prefix + entry.owner() + suffix,
                    prefix + entry.ownerName().getString() + suffix, entry.ownerName().getString())) {
                if (SpiritAnimals.floorFour(line)) confirmed = true;
            }
        }
        if (!confirmed) { floorFour = false; thorn = false; return; }
        floorFour = true;
        if (thorn) return;
        // Re-enable/rejoin during a fight: verify a named spirit animal next to a matching live mob.
        var pos = mc.player.position();
        for (Entity marker : mc.level.getEntitiesOfClass(Entity.class, new AABB(pos, pos).inflate(56))) {
            Component name = marker.getCustomName();
            if (name == null && marker instanceof Display.TextDisplay display && display.textRenderState() != null)
                name = display.textRenderState().text();
            var kind = name == null ? null : SpiritAnimals.named(name.getString());
            if (kind == null) continue;
            if (type(marker) == kind || !mc.level.getEntitiesOfClass(LivingEntity.class,
                    marker.getBoundingBox().inflate(2.5), e -> type(e) == kind && e.isAlive() && !e.isInvisible()).isEmpty()) {
                thorn = true;
                break;
            }
        }
    }

    static void receive(Component message, boolean overlay) {
        var mc = Minecraft.getInstance();
        if (!overlay && KittenAddonsClient.config.spiritEsp.enabled && CombatTracker.active(mc)
                && world == mc.level && floorFour && SpiritAnimals.thornChat(message.getString())) thorn = true;
    }

    private static SpiritAnimals.Kind type(Entity e) {
        return SpiritAnimals.type(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString());
    }

    static SpiritAnimals.Kind highlighted(Minecraft mc, Entity e) {
        var s = KittenAddonsClient.config.spiritEsp;
        if (!s.enabled || !CombatTracker.active(mc) || world != mc.level || !floorFour || !thorn
                || !(e instanceof LivingEntity) || !e.isAlive() || e.isRemoved() || e.isInvisible()
                || e.distanceToSqr(mc.player) > (double)s.distance*s.distance) return null;
        var kind = type(e);
        return kind != null && Boolean.TRUE.equals(s.animals.get(kind)) ? kind : null;
    }
}
