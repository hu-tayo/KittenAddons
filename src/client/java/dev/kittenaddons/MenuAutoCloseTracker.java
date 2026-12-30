package dev.kittenaddons;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class MenuAutoCloseTracker {
    private static final long TIMEOUT_NANOS = 2_000_000_000L;
    private record Pending(AbstractContainerScreen<?> screen, ChestMenu container,
                           MenuAutoClose.Menu menu, int slot, long deadline) {}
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
        if (stack.isEmpty() || !MenuAutoClose.selectable(menu, stack.getHoverName().getString(), lore(stack))) return;
        pending = new Pending(screen, chest, menu, slot.index, System.nanoTime() + TIMEOUT_NANOS);
    }

    private static boolean valid(Minecraft mc) {
        return pending != null && System.nanoTime() < pending.deadline
                && enabled(pending.menu) && mc.player != null
                && mc.gui.screen() == pending.screen && mc.player.containerMenu == pending.container;
    }

    // Read authoritative server items only: vanilla can predict changes after a click.
    public static void serverSlot(int containerId, int slot, ItemStack stack) {
        var mc = Minecraft.getInstance();
        if (!mc.packetProcessor().isSameThread() || !valid(mc)
                || pending.container.containerId != containerId || pending.slot != slot) return;
        confirmed = !stack.isEmpty()
                && MenuAutoClose.equipped(pending.menu, stack.getHoverName().getString(), lore(stack));
    }

    public static void serverContents(int containerId, List<ItemStack> items) {
        var mc = Minecraft.getInstance();
        if (!mc.packetProcessor().isSameThread() || !valid(mc)
                || pending.container.containerId != containerId || pending.slot >= items.size()) return;
        serverSlot(containerId, pending.slot, items.get(pending.slot));
    }

    public static void tick(Minecraft mc) {
        if (!valid(mc)) {
            clear();
        } else if (confirmed) {
            var screen = pending.screen;
            clear();
            screen.onClose();
        }
    }
}
