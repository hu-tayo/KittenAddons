package dev.kittenaddons;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.regex.Pattern;

final class Ragnarock {
    private static final Pattern STRENGTH = Pattern.compile(
            "(?iU)^(?:[❁\\p{Co}]\\s*)?Strength:\\s*\\+?([0-9][0-9,]*(?:\\.[0-9]+)?)(?=\\s|\\(|$)");
    private static final Pattern COUNTDOWN = Pattern.compile("(?iU)\\bCASTING\\s+IN\\s+[123]s\\b");
    private static final Pattern CASTING = Pattern.compile("(?iU)\\bCASTING\\b(?!\\s+IN\\b)");
    private static final Pattern CANCELLED = Pattern.compile("(?iU)\\bCANCELL?ED\\b");

    private Ragnarock() {}

    static BigDecimal strength(String lore) {
        var match = STRENGTH.matcher(RngMeterParser.strip(lore));
        return match.find() ? new BigDecimal(match.group(1).replace(",", "")) : null;
    }

    static long gained(BigDecimal strength) {
        return strength.multiply(BigDecimal.valueOf(15, 1)).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    static boolean rejected(String message) {
        return rejected(message, false);
    }

    static boolean rejected(String message, boolean actionBar) {
        String line = RngMeterParser.strip(message).toLowerCase(Locale.ROOT);
        // A named Ragnarok message belongs to the Berserk ultimate.
        if (line.contains("ragnarok")) return false;
        return (actionBar && (line.contains("not enough mana") || line.contains("on cooldown")))
                || line.startsWith("you don't have enough mana") || line.startsWith("you do not have enough mana")
                || line.startsWith("not enough mana") || line.startsWith("you don't have sufficient mana")
                || line.startsWith("you do not have sufficient mana")
                || line.startsWith("this ability is on cooldown") || line.startsWith("this ability is currently on cooldown")
                || line.startsWith("this item is on cooldown") || line.startsWith("you are on cooldown")
                || line.startsWith("ability is on cooldown") || line.startsWith("ragnarock is on cooldown");
    }

    static String partyCommand(String template, long strength) {
        String message = template.replace("%STRENGTH%", Long.toString(strength)).strip();
        return message.isEmpty() ? "" : "pc " + message;
    }

    static final class CastState {
        static final long WINDOW = 6_000;
        private static final long ACTION_BAR_GAP = 1_000;
        private enum Phase { IDLE, WAITING, COUNTDOWN, GAP }

        private Phase phase = Phase.IDLE;
        private long clickedAt;
        private long gapStarted;

        void rightClick(long now) {
            clickedAt = now;
            phase = Phase.WAITING;
        }

        void cancel() { phase = Phase.IDLE; }

        boolean active() { return phase != Phase.IDLE; }

        boolean expired(long now) {
            return now - clickedAt > WINDOW || (phase == Phase.GAP && now - gapStarted > ACTION_BAR_GAP);
        }

        boolean actionBar(String message, long now) {
            if (phase == Phase.IDLE) return false;
            if (expired(now)) {
                cancel();
                return false;
            }
            String line = RngMeterParser.strip(message);
            if (CANCELLED.matcher(line).find()) {
                cancel();
            } else if (COUNTDOWN.matcher(line).find()) {
                phase = Phase.COUNTDOWN;
            } else if (phase == Phase.COUNTDOWN || phase == Phase.GAP) {
                if (CASTING.matcher(line).find()) {
                    cancel();
                    return true;
                }
                if (phase == Phase.COUNTDOWN) {
                    gapStarted = now;
                    phase = Phase.GAP;
                }
            }
            return false;
        }
    }

    static final class PartyRateLimit {
        private static final long INTERVAL = 20_000;
        private long lastCast;
        private long lastSent;
        private boolean sent;

        boolean trySend(long cast, long now) {
            if (sent && (cast == lastCast || now - lastSent < INTERVAL)) return false;
            lastCast = cast;
            lastSent = now;
            sent = true;
            return true;
        }
    }
}
