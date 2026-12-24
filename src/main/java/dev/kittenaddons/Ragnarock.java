package dev.kittenaddons;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.regex.Pattern;

final class Ragnarock {
    private static final Pattern STRENGTH = Pattern.compile(
            "(?iU)^(?:[❁\\p{Co}]\\s*)?Strength:\\s*\\+?([0-9][0-9,]*(?:\\.[0-9]+)?)(?=\\s|\\(|$)");
    private static final Pattern PARTY_JOIN = Pattern.compile(
            "(?:You (?:have )?joined .+['’]s party[!.]|You (?:have )?joined the party[!.]|"
                    + "(?:\\[[^]]+] )?[A-Za-z0-9_]{1,16} joined the party\\.|Party Leader: .+|"
                    + "Party Finder > .+ joined the .+ group!.*)");
    private static final Pattern PARTY_LEAVE = Pattern.compile(
            "(?:You (?:have )?left the party[!.]|You (?:have been|were) kicked from the party(?: by .+|[!.])|"
                    + "The party was disbanded.*|.+ has disbanded the party[!.]|"
                    + "You are not (?:currently )?in a party[!.])");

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

    static boolean inPartyAfter(String message, boolean inParty) {
        for (String raw : message.lines().toList()) {
            String line = RngMeterParser.strip(raw);
            if (PARTY_LEAVE.matcher(line).matches()) inParty = false;
            else if (PARTY_JOIN.matcher(line).matches()) inParty = true;
        }
        return inParty;
    }

    static final class PartyRateLimit {
        private static final long INTERVAL = 15_000;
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
