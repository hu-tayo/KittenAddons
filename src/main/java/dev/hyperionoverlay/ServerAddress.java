package dev.hyperionoverlay;

import java.util.Locale;

public final class ServerAddress {
    private ServerAddress() {}
    public static boolean isHypixel(String address) {
        if (address == null) return false;
        String host = address.trim().toLowerCase(Locale.ROOT).split(":", 2)[0];
        if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        return host.equals("hypixel.net") || host.endsWith(".hypixel.net");
    }
}
