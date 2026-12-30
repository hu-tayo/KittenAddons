package dev.kittenaddons;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;

public final class CombatTracker {
    record Mini(CombatText.Mini label, double distance, Vec3 position) {}
    record Orb(CombatText.Orb label, Vec3 position, long expires) {}
    record Ability(String name, double duration, long end) {}
    private record LoreAbility(String name, double duration) {}
    private record SeenOrb(String label, long expires) {}
    static List<Mini> minis = List.of();
    static List<Orb> orbs = List.of();
    static Vec3 gyroTarget;
    static int gyroCount = -1;
    static Set<UUID> gyroTargets = Set.of();
    static final Map<String, Ability> abilities = new LinkedHashMap<>();
    private static final Map<UUID, SeenOrb> seen = new HashMap<>();
    private static ClientLevel world;
    private static String lastMessage = "";
    private static long lastMessageAt;
    private static List<LoreAbility> recentLore = List.of();
    private static long loreAt;

    static boolean active(Minecraft mc) {
        return mc.level != null && mc.player != null && mc.player.isAlive() && !mc.player.isSpectator()
                && mc.getCurrentServer() != null && ServerAddress.isHypixel(mc.getCurrentServer().ip);
    }

    static void clear() {
        minis = List.of(); orbs = List.of(); clearGyro();
        abilities.clear(); seen.clear(); recentLore = List.of(); lastMessage = ""; lastMessageAt = 0; loreAt = 0; world = null;
    }

    static void clearGyro() { gyroTarget = null; gyroCount = -1; gyroTargets = Set.of(); }

    static boolean gyroHighlighted(Minecraft mc, Entity entity) {
        return active(mc) && world == mc.level && KittenAddonsClient.config.gyro.enabled
                && KittenAddonsClient.config.gyro.highlight && isGyro(mc.player.getMainHandItem())
                && entity.isAlive() && !entity.isRemoved() && !entity.isInvisible() && gyroTargets.contains(entity.getUUID());
    }

    static void tick(Minecraft mc) {
        if (!active(mc)) { clear(); return; }
        if (world != mc.level) { clear(); world = mc.level; }
        var c = KittenAddonsClient.config;
        Vec3 player = mc.player.position();
        if (c.miniboss.enabled || c.powerOrb.enabled) {
            double range = Math.max(c.miniboss.enabled ? c.miniboss.distance : 0, c.powerOrb.enabled ? 48 : 0);
            List<Mini> foundMinis = new ArrayList<>();
            List<Orb> foundOrbs = new ArrayList<>();
            Set<UUID> present = new HashSet<>();
            long now = Util.getMillis();
            for (Entity entity : mc.level.getEntitiesOfClass(Entity.class, new AABB(player, player).inflate(range))) {
                if (entity.isRemoved() || !entity.isAlive() || entity instanceof Player) continue;
                Component name = entity.getCustomName();
                if (name == null && entity instanceof Display.TextDisplay display && display.textRenderState() != null)
                    name = display.textRenderState().text();
                if (name == null) continue;
                String text = name.getString();
                double distance = entity.position().distanceTo(player);
                if (c.miniboss.enabled && distance <= c.miniboss.distance) {
                    var label = CombatText.mini(text);
                    if (label != null && foundMinis.stream().noneMatch(m -> m.label.equals(label)
                            && m.position.distanceToSqr(entity.position()) < 4)) {
                        foundMinis.add(new Mini(label, distance, entity.position()));
                    }
                }
                if (c.powerOrb.enabled) {
                    var label = CombatText.orb(text);
                    if (label != null) {
                        present.add(entity.getUUID());
                        SeenOrb previous = seen.get(entity.getUUID());
                        long expires = previous != null && previous.label.equals(text) ? previous.expires : now + Math.round(label.seconds() * 1000);
                        seen.put(entity.getUUID(), new SeenOrb(text, expires));
                        if (expires > now) {
                            Vec3 pos = entity.position();
                            double ground = OverlayRenderer.findGround(mc.level, pos.add(0, .05, 0), 0, .1, c.powerOrb.radius);
                            foundOrbs.add(new Orb(label, new Vec3(pos.x, ground, pos.z), expires));
                        }
                    }
                }
            }
            seen.keySet().retainAll(present);
            minis = foundMinis.stream().sorted(Comparator.comparingDouble(Mini::distance)).limit(c.miniboss.limit).toList();
            orbs = List.copyOf(foundOrbs);
        } else { minis = List.of(); orbs = List.of(); seen.clear(); }
        clearGyro();
        if (c.gyro.enabled && isGyro(mc.player.getMainHandItem())) {
            var hit = mc.player.pick(c.gyro.reach, 1, false);
            if (hit.getType() == HitResult.Type.BLOCK) {
                gyroTarget = hit.getLocation();
                double radius = c.gyro.radius;
                Vec3 center = gyroTarget;
                gyroTargets = mc.level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius + 1e-7))
                    .stream().filter(m -> !(m instanceof Player) && !(m instanceof ArmorStand) && m.isAlive() && !m.isRemoved() && !m.isInvisible())
                    .filter(m -> sphereIntersects(center, m.getBoundingBox(), radius)).map(Entity::getUUID)
                    .collect(java.util.stream.Collectors.toUnmodifiableSet());
                gyroCount = gyroTargets.size();
            }
        }
        if (!c.cooldowns.enabled) { abilities.clear(); recentLore = List.of(); return; }
        var held = lore(mc.player.getMainHandItem());
        if (!held.isEmpty()) { recentLore = held; loreAt = Util.getMillis(); }
        long now = Util.getMillis();
        abilities.values().removeIf(a -> now - a.end > 60_000);
    }

    static boolean sphereIntersects(Vec3 p, AABB box, double radius) {
        double x = Math.max(Math.max(box.minX - p.x, 0), p.x - box.maxX);
        double y = Math.max(Math.max(box.minY - p.y, 0), p.y - box.maxY);
        double z = Math.max(Math.max(box.minZ - p.z, 0), p.z - box.maxZ);
        return x*x + y*y + z*z <= radius*radius;
    }

    private static boolean isGyro(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data != null) {
            var tag = data.copyTag();
            String id = tag.getStringOr("id", tag.getCompoundOrEmpty("ExtraAttributes").getStringOr("id", ""));
            if (!id.isEmpty()) return id.equals("GYROKINETIC_WAND");
        }
        return stack.getHoverName().getString().contains("Gyrokinetic Wand")
                && lore(stack).stream().anyMatch(a -> a.name.equalsIgnoreCase("Gravity Storm"));
    }

    private static List<LoreAbility> lore(ItemStack stack) {
        var lore = stack.get(DataComponents.LORE);
        if (lore == null) return List.of();
        List<LoreAbility> result = new ArrayList<>();
        String ability = null;
        for (var component : lore.lines()) {
            String line = CombatText.strip(component.getString());
            if (line.startsWith("Ability:")) {
                ability = line.substring(8).trim().replaceFirst("(?i)\\s*(RIGHT CLICK|LEFT CLICK|SNEAK|SHIFT CLICK).*$", "").trim();
            } else if (ability != null) {
                double seconds = CombatText.cooldown(line);
                if (seconds > 0 && seconds <= 3600) { result.add(new LoreAbility(ability, seconds)); ability = null; }
            }
        }
        return List.copyOf(result);
    }

    public static void actionBar(Component message) { receive(message, true); }

    static void receive(Component message, boolean overlay) {
        var mc = Minecraft.getInstance();
        if (!KittenAddonsClient.config.cooldowns.enabled || !active(mc)) return;
        String line = CombatText.strip(message.getString()).toLowerCase(Locale.ROOT);
        long now = Util.getMillis();
        if (line.equals(lastMessage) && now - lastMessageAt < 800) return;
        lastMessage = line; lastMessageAt = now;
        if (line.contains("not enough") || line.contains("cooldown") || line.contains("cannot") || line.contains("can't")) return;
        // The server reports ability use via mana-spend action bars or explicit personal use messages.
        List<LoreAbility> candidates = new ArrayList<>(lore(mc.player.getMainHandItem()));
        if (now - loreAt < 2000) candidates.addAll(recentLore);
        for (LoreAbility a : candidates) {
            String name = a.name.toLowerCase(Locale.ROOT);
            if ((overlay && line.contains("mana") && line.contains("(" + name + ")")) || (!overlay && (line.startsWith("you used " + name + "!") || line.startsWith("used " + name + "!")))) {
                Ability previous = abilities.get(name);
                if (previous == null || previous.end <= now) abilities.put(name, new Ability(a.name, a.duration, now + Math.round(a.duration * 1000)));
            }
        }
    }

    static Orb activeOrb(Minecraft mc) {
        if (!active(mc)) return null;
        double radius = KittenAddonsClient.config.powerOrb.radius;
        return orbs.stream().filter(o -> o.expires > Util.getMillis() && o.position.distanceTo(mc.player.position()) <= radius)
                .max(Comparator.comparingInt((Orb o) -> o.label.strength()).thenComparingLong(Orb::expires)).orElse(null);
    }
}
