package dev.kittenaddons;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class MenuAutoCloseTracker {
    private static final long TIMEOUT_NANOS = 3_000_000_000L;
    private static final List<EquipmentSlot> ARMOR = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    private record ArmorIdentity(net.minecraft.world.item.Item item, String uuid, String id, String name) {}
    private record Pending(AbstractContainerScreen<?> screen, ChestMenu container, MenuAutoClose.Menu menu,
                           int slot, int number, String name, List<ArmorIdentity> armor, long deadline) {}
    private static Pending pending;
    private static boolean confirmed;

    private MenuAutoCloseTracker() {}

    public static void clear() {
        pending = null;
        confirmed = false;
    }

    private static boolean enabled(MenuAutoClose.Menu menu) {
        var c = KittenAddonsClient.config;
        return c.visualQolModuleEnabled && (menu == MenuAutoClose.Menu.LOADOUT
                ? c.autoCloseLoadout : menu == MenuAutoClose.Menu.WARDROBE && c.autoCloseWardrobe);
    }

    private static List<String> lore(ItemStack stack) {
        var lore = stack.get(DataComponents.LORE);
        return lore == null ? List.of() : lore.lines().stream().map(line -> line.getString()).toList();
    }

    private static boolean selectable(MenuAutoClose.Menu menu, ItemStack stack) {
        return !stack.isEmpty() && MenuAutoClose.selectable(menu, stack.getHoverName().getString(), lore(stack));
    }

    private static ArmorIdentity identity(ItemStack stack) {
        if (stack.isEmpty()) return new ArmorIdentity(null, "", "", "");
        var data = stack.get(DataComponents.CUSTOM_DATA);
        var tag = data == null ? new net.minecraft.nbt.CompoundTag() : data.copyTag();
        var extra = tag.getCompoundOrEmpty("ExtraAttributes");
        String uuid = tag.getStringOr("uuid", extra.getStringOr("uuid", ""));
        String id = tag.getStringOr("id", extra.getStringOr("id", ""));
        return new ArmorIdentity(stack.getItem(), uuid, id, uuid.isBlank() && id.isBlank() ? stack.getHoverName().getString() : "");
    }

    private static List<ArmorIdentity> armor(Minecraft mc) {
        return ARMOR.stream().map(slot -> identity(mc.player.getItemBySlot(slot))).toList();
    }

    private static boolean changedArmor(Minecraft mc) {
        if (pending.menu != MenuAutoClose.Menu.WARDROBE) return false;
        var current = armor(mc);
        for (int i = 0; i < current.size(); i++) {
            var before = pending.armor.get(i); var after = current.get(i);
            // A real newly equipped piece, not a removal or durability-only change.
            if (after.item != null && !after.equals(before)) return true;
        }
        return false;
    }

    public static void clicked(AbstractContainerScreen<?> screen, Slot slot, int button, ContainerInput input) {
        clear();
        var mc = Minecraft.getInstance();
        if (button != 0 || input != ContainerInput.PICKUP || slot == null
                || mc.gui.screen() != screen || mc.player == null || mc.getCurrentServer() == null
                || !ServerAddress.isHypixel(mc.getCurrentServer().ip)
                || !(screen.getMenu() instanceof ChestMenu chest)
                || !chest.getCarried().isEmpty()
                || slot.index < 0 || slot.index >= chest.getRowCount() * 9) return;
        var menu = MenuAutoClose.menu(screen.getTitle().getString());
        if (menu == null || !enabled(menu)) return;
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return;
        int target = slot.index;
        if (!selectable(menu, stack)) {
            // Wardrobe armour previews occupy the same column as the Ready status
            // button. A manual click on a preview can select the same saved set.
            var equippable = stack.get(DataComponents.EQUIPPABLE);
            if (menu != MenuAutoClose.Menu.WARDROBE || equippable == null || !ARMOR.contains(equippable.slot())) return;
            target = -1;
            for (int i = slot.index % 9; i < chest.getRowCount() * 9; i += 9) {
                ItemStack possible = chest.getSlot(i).getItem();
                if (selectable(menu, possible) && MenuAutoClose.slotNumber(menu, possible.getHoverName().getString()) >= 0) {
                    if (target != -1) return; // ambiguous column: do not guess
                    target = i;
                }
            }
            if (target < 0) return;
            stack = chest.getSlot(target).getItem();
        }
        String name = stack.getHoverName().getString();
        pending = new Pending(screen, chest, menu, target, MenuAutoClose.slotNumber(menu, name),
                name, menu == MenuAutoClose.Menu.WARDROBE ? armor(mc) : List.of(), System.nanoTime() + TIMEOUT_NANOS);
    }

    private static boolean valid(Minecraft mc) {
        return pending != null && System.nanoTime() < pending.deadline
                && enabled(pending.menu) && mc.player != null
                && mc.getCurrentServer() != null && ServerAddress.isHypixel(mc.getCurrentServer().ip)
                && mc.gui.screen() == pending.screen && mc.player.containerMenu == pending.container;
    }

    /** Loadout confirmations can arrive without a changed status item. */
    static void receive(Component message, boolean overlay) {
        var mc = Minecraft.getInstance();
        if (!overlay && mc.isSameThread() && valid(mc) && pending.menu == MenuAutoClose.Menu.LOADOUT
                && MenuAutoClose.loadoutConfirmation(message.getString(), pending.name)) confirmed = true;
    }

    // Read authoritative server items only: vanilla can predict menu changes after a click.
    public static void serverSlot(int containerId, int slot, ItemStack stack) {
        var mc = Minecraft.getInstance();
        if (!mc.packetProcessor().isSameThread() || !valid(mc)
                || pending.container.containerId != containerId || slot < 0
                || slot >= pending.container.getRowCount() * 9 || stack.isEmpty()) return;
        String name = stack.getHoverName().getString();
        int number = MenuAutoClose.slotNumber(pending.menu, name);
        boolean sameTarget = slot == pending.slot && (pending.number < 0 || number < 0 || number == pending.number)
                || pending.number >= 0 && number == pending.number;
        if (sameTarget && MenuAutoClose.equipped(pending.menu, name, lore(stack))) confirmed = true;
    }

    public static void serverContents(int containerId, List<ItemStack> items) {
        var mc = Minecraft.getInstance();
        if (!mc.packetProcessor().isSameThread() || !valid(mc)
                || pending.container.containerId != containerId) return;
        for (int i = 0; i < Math.min(items.size(), pending.container.getRowCount() * 9); i++)
            serverSlot(containerId, i, items.get(i));
    }

    public static void tick(Minecraft mc) {
        if (!valid(mc)) {
            clear();
        } else if (confirmed || changedArmor(mc)) {
            var screen = pending.screen;
            clear();
            screen.onClose();
        }
    }
}
