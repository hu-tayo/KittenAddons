package dev.kittenaddons;

import dev.kittenaddons.mixin.GameModeSlotAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class LividSprayTracker {
    private static final LividSprayRules clock = new LividSprayRules();
    private static ClientLevel world;

    private LividSprayTracker() {}

    public static void clear() { world = null; clock.reset(); }

    private static boolean inLividFloor(Minecraft mc) {
        if (!CombatTracker.active(mc) || !AimLockRules.lividFloor(AimLock.floor(mc))) {
            clear();
            return false;
        }
        if (world != mc.level) { clear(); world = mc.level; }
        return true;
    }

    static void receive(Component message, boolean overlay) {
        if (overlay || !CombatText.strip(message.getString()).equals(
                "[BOSS] Livid: Welcome, you've arrived right on time. I am Livid, the Master of Shadows.")) return;
        if (inLividFloor(Minecraft.getInstance())) clock.opening();
    }

    public static void serverTick() {
        var mc = Minecraft.getInstance();
        if (mc.packetProcessor().isSameThread() && inLividFloor(mc)) clock.serverTick();
    }

    public static boolean isWand(ItemStack stack) {
        if (stack.isEmpty()) return false;
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data != null) {
            var tag = data.copyTag();
            String id = tag.getStringOr("id", tag.getCompoundOrEmpty("ExtraAttributes").getStringOr("id", ""));
            if (!id.isEmpty()) return id.equals("ICE_SPRAY_WAND");
        }
        var lore = stack.get(DataComponents.LORE);
        return stack.getHoverName().getString().contains("Ice Spray Wand") && lore != null
                && lore.lines().stream().anyMatch(line -> CombatText.strip(line.getString()).contains("Ability: Ice Spray"));
    }

    // Record manual as well as automatic attempts, even if the server refuses a cast.
    public static void used(ItemStack stack) {
        if (isWand(stack) && inLividFloor(Minecraft.getInstance())) clock.used();
    }

    // AimLock has already confirmed the real Livid and checked the optional keybind.
    static void trySpray(Minecraft mc, LivingEntity livid) {
        var s = KittenAddonsClient.config.aimLock;
        if (world != mc.level || !clock.ready(s.immunityTicks) || mc.gameMode == null
                || mc.gui.screen() != null || mc.player.isUsingItem() || mc.gameMode.isDestroying()
                || mc.options.keyUse.isDown() || !livid.isAlive() || livid.isRemoved()) return;
        Vec3 direction = livid.getBoundingBox().getCenter().subtract(mc.player.getEyePosition());
        if (!LividSprayRules.inRange(direction.lengthSqr()) || direction.lengthSqr() < 1e-8) return;
        var inventory = mc.player.getInventory();
        ItemStack wand = mc.player.getMainHandItem();
        int weapon = s.mainWeaponSlot - 1;
        if (inventory.getItem(weapon).isEmpty() || isWand(inventory.getItem(weapon))) return;
        if (!isWand(wand) || mc.player.getCooldowns().isOnCooldown(wand)) return;
        var rot = AimLockRules.rotation(direction.x, direction.y, direction.z);
        mc.player.setYRot(mc.player.getYRot() + net.minecraft.util.Mth.wrapDegrees((float)rot[0] - mc.player.getYRot()));
        mc.player.setXRot((float)rot[1]);
        // Send the aim before item use because the regular movement update runs later in the tick.
        mc.player.connection.send(new ServerboundMovePlayerPacket.Rot(
                mc.player.getYRot(), mc.player.getXRot(), mc.player.onGround(), mc.player.horizontalCollision));
        mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        inventory.setSelectedSlot(weapon);
        ((GameModeSlotAccessor) mc.gameMode).kittenAddons$syncSelectedSlot();
    }
}
