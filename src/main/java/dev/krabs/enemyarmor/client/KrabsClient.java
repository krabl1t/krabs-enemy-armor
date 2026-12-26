package dev.krabs.enemyarmor.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.krabs.enemyarmor.core.Config;
import dev.krabs.enemyarmor.core.ProfileStore;
import dev.krabs.enemyarmor.core.Tracker;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;
import java.util.UUID;

/** Client entry point. Only reads what the server already sent; sends no packets. */
public final class KrabsClient implements ClientModInitializer {
    public static final String MOD_ID = "krabs_enemy_armor";

    static Config config;
    static Path configFile;
    static final Tracker TRACKER = new Tracker();
    static ProfileStore store;
    static String serverKey;
    static UUID target;
    private static ClientLevel lastLevel;
    private static int ticks;

    @Override
    public void onInitializeClient() {
        Path dir = FabricLoader.getInstance().getConfigDir();
        configFile = dir.resolve("krabs-enemyarmor.json");
        config = Config.load(configFile);
        store = new ProfileStore(dir.resolve("krabs-enemyarmor").resolve("profiles"));

        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
        KeyMapping settings = key("settings", GLFW.GLFW_KEY_K, category);
        KeyMapping mode = key("mode", GLFW.GLFW_KEY_J, category);
        KeyMapping toggle = key("toggle", InputConstants.UNKNOWN.getValue(), category);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (settings.consumeClick()) {
                config = Config.load(configFile); // picks up hand edits
                client.setScreen(new SettingsScreen(null));
            }
            while (mode.consumeClick()) {
                Config.DisplayMode[] all = Config.DisplayMode.values();
                config.displayMode = all[(config.displayMode.ordinal() + 1) % all.length];
                config.save(configFile);
            }
            while (toggle.consumeClick()) {
                config.hudVisible = !config.hudVisible;
                config.save(configFile);
            }
            tick(client);
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(() -> join(client)));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(KrabsClient::leave));
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> save());
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "armor"), ArmorHud::render);
    }

    private static KeyMapping key(String name, int code, KeyMapping.Category category) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key." + MOD_ID + "." + name, InputConstants.Type.KEYSYM, code, category));
    }

    private static void join(Minecraft client) {
        TRACKER.reset();
        lastLevel = null;
        ServerData server = client.getCurrentServer();
        if (client.getSingleplayerServer() != null) {
            serverKey = "world-" + client.getSingleplayerServer().getWorldData().getLevelName();
        } else {
            serverKey = server != null ? server.ip : "unknown-server";
        }
        if (config.persistProfiles) TRACKER.load(store.load(serverKey, config.expireDays, System.currentTimeMillis()));
    }

    private static void leave() {
        save();
        TRACKER.reset();
        serverKey = null;
        target = null;
    }

    static void save() {
        if (config.persistProfiles && serverKey != null) store.save(serverKey, TRACKER.all());
    }

    private static void tick(Minecraft client) {
        if (client.level == null || client.player == null || serverKey == null) return;
        if (client.level != lastLevel) { // dimension change or respawn into a new world
            lastLevel = client.level;
            TRACKER.markAllOutdated();
            target = null;
        }
        if (!config.trackingEnabled) {
            TRACKER.markAllOutdated();
            target = null;
            return;
        }
        ticks++;
        if (ticks % 1200 == 0) save();
        if (ticks % config.updateIntervalTicks == 0) Scanner.scan(client);
    }
}
