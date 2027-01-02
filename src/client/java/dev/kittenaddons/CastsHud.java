package dev.kittenaddons;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CastsHud {
    private static final Logger LOGGER = LoggerFactory.getLogger("kittenaddons");
    private static ItemStack lastItem = ItemStack.EMPTY;
    private static int cost = -1;
    private static int mana = -1;
    private static long manaTime;
    private static int consecutiveFailures;

    private CastsHud() {}

    static void tick(Minecraft mc) {
        if (!KittenAddonsClient.config.hyperionModuleEnabled) { clear(); return; }
        ItemStack held = mc.player == null ? ItemStack.EMPTY : mc.player.getMainHandItem();
        if (ItemStack.matches(lastItem, held)) return;
        lastItem = held.copy();
        cost = -1;
        if (!HyperionDetector.isHyperion(held)) return;
        var lore = held.get(DataComponents.LORE);
        if (lore == null) return;
        for (var line : lore.lines()) {
            var parsed = ManaTextParser.manaCost(line.getString());
            if (parsed.isPresent()) {
                cost = parsed.getAsInt();
                return;
            }
        }
    }

    public static void receive(Component message) {
        if (!KittenAddonsClient.config.hyperionModuleEnabled) return;
        String raw = message.getString();
        var parsed = ManaTextParser.mana(raw);
        if (!parsed.valid()) {
            // Minecraft components can carry colours as styles instead of literal section codes.
            StringBuilder formatted = new StringBuilder();
            boolean[] aqua = {false};
            message.visit((style, text) -> {
                boolean isAqua = TextColor.AQUA.equals(style.getColor());
                if (isAqua != aqua[0]) formatted.append(isAqua ? "\u00a7b" : "\u00a7r");
                aqua[0] = isAqua;
                formatted.append(text);
                return Optional.empty();
            }, Style.EMPTY);
            parsed = ManaTextParser.mana(formatted.toString());
        }
        if (parsed.valid()) {
            consecutiveFailures = 0;
            mana = parsed.current();
            manaTime = System.nanoTime();
        } else if (++consecutiveFailures == 20) {
            LOGGER.warn("[CastsDebug] Could not parse mana from 20 consecutive action bar messages. Last raw text: [{}]; component: {}", raw, message);
        }
    }

    static void clear() { lastItem = ItemStack.EMPTY; cost = -1; mana = -1; manaTime = 0; consecutiveFailures = 0; }

    static int castsRemaining() {
        return cost > 0 && mana >= 0 && System.nanoTime() - manaTime <= 3_000_000_000L ? mana / cost : -1;
    }

    static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        if (!KittenAddonsClient.config.hyperionModuleEnabled || !KittenAddonsClient.config.castsDisplay || mc.gui.screen() instanceof HitCounterEditor
                || mc.player == null || !HyperionDetector.isHyperion(mc.player.getMainHandItem()) || cost < 1) return;
        int casts = castsRemaining();
        boolean fresh = casts >= 0;
        draw(graphics, mc.font, fresh ? casts + " casts" : "? casts",
                fresh && casts <= KittenAddonsClient.config.castsWarningThreshold ? 0xFFFF5555 : 0xFF55FFFF);
    }

    static HitCounterHud.Bounds bounds(Font font, String text, int width, int height) {
        var config = KittenAddonsClient.config;
        return HitCounterHud.bounds(font, KittenAddonsClient.config.hudText.format(HudTextSettings.Element.CASTS, text), width, height, config.castsX, config.castsY, config.castsScale);
    }

    static void draw(GuiGraphicsExtractor graphics, Font font, String text, int color) {
        var bounds = bounds(font, text, graphics.guiWidth(), graphics.guiHeight());
        var pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.translate(bounds.x(), bounds.y());
            float scale = (float) KittenAddonsClient.config.castsScale;
            pose.scale(scale, scale);
            graphics.text(font, KittenAddonsClient.config.hudText.format(HudTextSettings.Element.CASTS, text), 0, 0, 0xFF000000 | (color == 0xFFFF5555 ? KittenAddonsClient.config.hudText.castsWarningColor : KittenAddonsClient.config.hudText.castsColor), KittenAddonsClient.config.hudText.shadow);
        } finally { pose.popMatrix(); }
    }
}
