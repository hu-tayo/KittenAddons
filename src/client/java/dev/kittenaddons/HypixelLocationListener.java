package dev.kittenaddons;

import java.lang.reflect.Proxy;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Optional bridge to the installed Hypixel Mod API; the overlay also works without it. */
final class HypixelLocationListener {
    private static final Logger LOGGER = LoggerFactory.getLogger("kittenaddons");

    private HypixelLocationListener() {}

    static void register() {
        try {
            Class<?> api = Class.forName("net.hypixel.modapi.HypixelModAPI");
            Class<?> packet = Class.forName("net.hypixel.modapi.packet.impl.clientbound.event.ClientboundLocationPacket");
            Class<?> handler = Class.forName("net.hypixel.modapi.handler.ClientboundPacketHandler");
            Class<?> serverType = Class.forName("net.hypixel.data.type.ServerType");
            var getServer = packet.getMethod("getServerName");
            var getType = packet.getMethod("getServerType");
            var getMode = packet.getMethod("getMode");
            var getMap = packet.getMethod("getMap");
            var typeName = serverType.getMethod("name");
            Object callback = Proxy.newProxyInstance(handler.getClassLoader(), new Class<?>[]{handler}, (proxy, method, args) -> {
                switch (method.getName()) {
                    case "handle" -> {
                        if (!RngMeterTracker.settings().enabled && !BloodRushTracker.enabled()) return null;
                        try {
                            Object location = args[0];
                            String server = (String) getServer.invoke(location);
                            var typeValue = (Optional<?>) getType.invoke(location);
                            String type = typeValue.isPresent() ? (String) typeName.invoke(typeValue.get()) : "";
                            String mode = ((Optional<?>) getMode.invoke(location)).map(Object::toString).orElse("");
                            String map = ((Optional<?>) getMap.invoke(location)).map(Object::toString).orElse("");
                            var mc = Minecraft.getInstance();
                            if (mc.isSameThread()) RngMeterTracker.location(server, type, mode, map);
                            else mc.execute(() -> RngMeterTracker.location(server, type, mode, map));
                        } catch (ReflectiveOperationException ex) {
                            LOGGER.warn("[RngDebug] Cannot read Hypixel Mod API location", ex);
                        }
                    }
                    case "hashCode" -> { return System.identityHashCode(proxy); }
                    case "equals" -> { return proxy == args[0]; }
                    case "toString" -> { return "KittenAddons location handler"; }
                    default -> {}
                }
                return null;
            });
            Object instance = api.getMethod("getInstance").invoke(null);
            api.getMethod("registerHandler", Class.class, handler).invoke(instance, packet, callback);
            api.getMethod("subscribeToEventPacket", Class.class).invoke(instance, packet);
            LOGGER.info("[RngDebug] Hypixel Mod API location listener registered");
        } catch (ClassNotFoundException ignored) {
            // The optional mod is not installed.
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            LOGGER.warn("[RngDebug] Cannot register Hypixel Mod API location listener; using chat and sidebar", ex);
        }
    }
}
