package dev.kittenaddons;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class PresentationSettingsTest {
    @TempDir Path temp;

    @Test void defaultsAndRagWindow() {
        var c = new OverlayConfig();
        assertEquals("&d&lka &7» ", c.notifications.prefix);
        assertEquals(0xFFFFFF, c.notifications.bodyColor);
        assertEquals("Rag window: 16.3B damage (43 hits)", c.notifications.rag(16_300_000_000d, 43));
        assertEquals("Rag window: no damage recorded", c.notifications.rag(0, 0));
        for (var notice : NotificationSettings.Notice.values()) assertNotNull(c.notifications.template(notice));
    }

    @Test void customTokensAreNotRecursiveAndBlankDisables() {
        var n = new NotificationSettings();
        n.templates.put(NotificationSettings.Notice.RAG_WINDOW, "&e{hits} hits: {damage}");
        assertEquals("&e43 hits: 16.3B", n.rag(16_300_000_000d, 43));
        n.templates.put(NotificationSettings.Notice.FLOOR_NOTE, "[{message}] {other}");
        assertEquals("[{damage} $5] {other}", n.render(NotificationSettings.Notice.FLOOR_NOTE, "{damage} $5"));
        n.templates.put(NotificationSettings.Notice.RAG_NO_HITS, "");
        assertEquals("", n.rag(0,0));
    }

    @Test void oldDefaultsMigrateButCustomMessagesSurvive() {
        var c = new OverlayConfig();
        c.rng.normalMessage = "&b[RNG] &f{floor} RNG meter: {current}/{required} ({percent}%) · +{gained} this run · ~{runs} runs to {item}";
        c.rng.fullMessage = "&6&lRNG meter full! &e{item} on {floor}";
        c.rng.claimMessage = "[RNG] Got {item} on {floor}! Meter reset to 0.";
        c.ragnarock.chatFormat = "[Ragnarock] Strength gained: %STRENGTH%";
        c.ragnarock.partyFormat = "Custom party %STRENGTH%";
        c.sanitize();
        assertEquals(RngSettings.NORMAL_MESSAGE,c.rng.normalMessage);
        assertEquals(RngSettings.FULL_MESSAGE,c.rng.fullMessage);
        assertEquals(RngSettings.CLAIM_MESSAGE,c.rng.claimMessage);
        assertEquals(RagnarockSettings.CHAT_FORMAT,c.ragnarock.chatFormat);
        assertEquals("Custom party %STRENGTH%",c.ragnarock.partyFormat);
        c.rng.normalMessage = "&eMy custom {item}";
        c.ragnarock.chatFormat = "&aMy Strength %STRENGTH%";
        c.sanitize();
        assertEquals("&eMy custom {item}",c.rng.normalMessage);
        assertEquals("&aMy Strength %STRENGTH%",c.ragnarock.chatFormat);
    }

    @Test void chatAndHudCustomizationSurviveReload() throws Exception {
        var c = new OverlayConfig();
        c.notifications.prefix = "&aCustom » ";
        c.notifications.bodyColor = 0x123456;
        c.notifications.templates.put(NotificationSettings.Notice.RAG_WINDOW, "{damage}/{hits}");
        c.notifications.templates.put(NotificationSettings.Notice.RNG_RESET, "");
        c.hudText.formats.put(HudTextSettings.Element.COUNTER,"Targets: {text}");
        c.hudText.counterColor=0xFECAFE;
        c.hudText.rngBar=false; c.hudText.shadow=false;
        var file = temp.resolve("settings.json");
        c.save(file);
        var loaded = OverlayConfig.load(file);
        assertEquals("&aCustom » ",loaded.notifications.prefix);
        assertEquals(0x123456,loaded.notifications.bodyColor);
        assertEquals("16.3B/43",loaded.notifications.rag(16_300_000_000d,43));
        assertEquals("",loaded.notifications.template(NotificationSettings.Notice.RNG_RESET));
        assertEquals("Targets: 12 mobs",loaded.hudText.format(HudTextSettings.Element.COUNTER,"12 mobs"));
        assertEquals(0xFECAFE,loaded.hudText.counterColor);
        assertFalse(loaded.hudText.rngBar); assertFalse(loaded.hudText.shadow);
    }

    @Test void missingStylesRecoverDefaults() {
        var c = new OverlayConfig();
        c.notifications = null; c.hudText = null;
        c.sanitize();
        assertEquals(NotificationSettings.DEFAULT_PREFIX,c.notifications.prefix);
        assertEquals("{text}",c.hudText.template(HudTextSettings.Element.RAGNAROCK));
        assertTrue(c.hudText.shadow);
    }
}
