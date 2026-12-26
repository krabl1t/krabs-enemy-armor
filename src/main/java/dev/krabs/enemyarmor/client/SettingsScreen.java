package dev.krabs.enemyarmor.client;

import dev.krabs.enemyarmor.core.Config;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Buttons only: click to cycle a value. Changes apply and save immediately. */
final class SettingsScreen extends Screen {
    private static final String[] PAGES = {"Tracking", "Layout", "Elements", "Colors"};
    private static final String[] PALETTE = {"#55FF55", "#FFFF55", "#FFAA00", "#FF5555", "#AA0000",
            "#AAAAAA", "#FFFFFF", "#000000", "#55FFFF", "#5555FF", "#FF55FF", "#003366"};

    private record Option(Supplier<String> label, Runnable next) { }

    private final Screen parent;
    private int page;

    SettingsScreen(Screen parent) {
        super(Component.literal("Krabs-EnemyArmor"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int columnW = 150, left = width / 2 - columnW - 4;
        for (int i = 0; i < PAGES.length; i++) {
            int index = i;
            Button tab = Button.builder(Component.literal(PAGES[i]), b -> { page = index; rebuildWidgets(); })
                    .bounds(width / 2 - 162 + i * 82, 24, 78, 20).build();
            tab.active = page != i;
            addRenderableWidget(tab);
        }
        List<Option> options = options();
        for (int i = 0; i < options.size(); i++) {
            Option o = options.get(i);
            addRenderableWidget(Button.builder(Component.literal(o.label.get()), b -> {
                o.next.run();
                KrabsClient.config.sanitize().save(KrabsClient.configFile);
                b.setMessage(Component.literal(o.label.get()));
            }).bounds(left + (i % 2) * (columnW + 8), 50 + (i / 2) * 22, columnW, 20).build());
        }
        int bottom = height - 26;
        addRenderableWidget(Button.builder(Component.literal("Reset to default"), b -> {
            KrabsClient.config = new Config();
            KrabsClient.config.save(KrabsClient.configFile);
            rebuildWidgets();
        }).bounds(width / 2 - 154, bottom, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Profiles..."),
                b -> minecraft.setScreen(new ProfilesScreen(this)))
                .bounds(width / 2 - 50, bottom, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(width / 2 + 54, bottom, 100, 20).build());
    }

    private List<Option> options() {
        List<Option> o = new ArrayList<>();
        Config c = KrabsClient.config;
        switch (page) {
            case 0 -> {
                o.add(toggle("Tracking", () -> c.trackingEnabled, () -> c.trackingEnabled = !c.trackingEnabled));
                o.add(toggle("Show HUD", () -> c.hudVisible, () -> c.hudVisible = !c.hudVisible));
                o.add(new Option(() -> "Range: " + c.trackingDistance + " blocks",
                        () -> c.trackingDistance = step(c.trackingDistance, 8, 8, 128)));
                o.add(new Option(() -> "Mode: " + c.displayMode, () -> c.displayMode =
                        Config.DisplayMode.values()[(c.displayMode.ordinal() + 1) % 3]));
                o.add(new Option(() -> "Update every " + c.updateIntervalTicks + " tick(s)",
                        () -> c.updateIntervalTicks = step(c.updateIntervalTicks, 1, 1, 10)));
                o.add(new Option(() -> "Max players shown: " + c.maxPlayersShown,
                        () -> c.maxPlayersShown = step(c.maxPlayersShown, 1, 1, 12)));
                o.add(toggle("Save profiles", () -> c.persistProfiles, () -> c.persistProfiles = !c.persistProfiles));
                o.add(new Option(() -> "Expire after: " + (c.expireDays == 0 ? "never" : c.expireDays + " days"),
                        () -> c.expireDays = c.expireDays >= 90 ? 0 : c.expireDays >= 30 ? 90
                                : c.expireDays >= 7 ? 30 : c.expireDays >= 1 ? 7 : 1));
                o.add(toggle("List outdated", () -> c.showOutdated, () -> c.showOutdated = !c.showOutdated));
                o.add(new Option(() -> "Target angle: " + (int) c.targetAngleDegrees,
                        () -> c.targetAngleDegrees = step((int) c.targetAngleDegrees, 2, 2, 20)));
            }
            case 1 -> {
                o.add(new Option(() -> "Preset: " + c.preset,
                        () -> c.preset = Config.Preset.values()[(c.preset.ordinal() + 1) % 3]));
                o.add(toggle("Expand target", () -> c.expandTarget, () -> c.expandTarget = !c.expandTarget));
                o.add(new Option(() -> "Position X: " + pct(c.hudX), () -> c.hudX = step(c.hudX, 0.1, 0, 1)));
                o.add(new Option(() -> "Position Y: " + pct(c.hudY), () -> c.hudY = step(c.hudY, 0.1, 0, 1)));
                o.add(new Option(() -> "Scale: " + pct(c.scale), () -> c.scale = step(c.scale, 0.25, 0.5, 2.5)));
                o.add(new Option(() -> "Opacity: " + pct(c.opacity), () -> c.opacity = step(c.opacity, 0.2, 0.2, 1)));
                o.add(new Option(() -> "Text size: " + pct(c.textScale),
                        () -> c.textScale = step(c.textScale, 0.25, 0.5, 2)));
                o.add(new Option(() -> "Icon size: " + c.iconSize, () -> c.iconSize = step(c.iconSize, 4, 8, 32)));
                o.add(new Option(() -> "Spacing: " + c.spacing, () -> c.spacing = step(c.spacing, 1, 0, 10)));
                o.add(toggle("Background", () -> c.showBackground, () -> c.showBackground = !c.showBackground));
            }
            case 2 -> {
                o.add(toggle("Durability bar", () -> c.showBar, () -> c.showBar = !c.showBar));
                o.add(toggle("Percentage", () -> c.showPercent, () -> c.showPercent = !c.showPercent));
                o.add(toggle("Exact points", () -> c.showPoints, () -> c.showPoints = !c.showPoints));
                o.add(toggle("Accuracy labels", () -> c.showAccuracy, () -> c.showAccuracy = !c.showAccuracy));
            }
            default -> {
                o.add(color("Green 70-100", () -> c.colorGreen, v -> c.colorGreen = v));
                o.add(color("Yellow 40-69", () -> c.colorYellow, v -> c.colorYellow = v));
                o.add(color("Orange 20-39", () -> c.colorOrange, v -> c.colorOrange = v));
                o.add(color("Red 1-19", () -> c.colorRed, v -> c.colorRed = v));
                o.add(color("Broken", () -> c.colorBroken, v -> c.colorBroken = v));
                o.add(color("Unknown", () -> c.colorUnknown, v -> c.colorUnknown = v));
                o.add(color("Text", () -> c.colorText, v -> c.colorText = v));
                o.add(color("Background", () -> c.colorBackground, v -> c.colorBackground = v));
                o.add(color("Target", () -> c.colorTarget, v -> c.colorTarget = v));
            }
        }
        return o;
    }

    private static Option toggle(String name, Supplier<Boolean> value, Runnable flip) {
        return new Option(() -> name + ": " + (value.get() ? "ON" : "OFF"), flip);
    }

    private static Option color(String name, Supplier<String> get, java.util.function.Consumer<String> set) {
        return new Option(() -> name + ": " + get.get(), () -> {
            int i = 0;
            while (i < PALETTE.length && !PALETTE[i].equalsIgnoreCase(get.get())) i++;
            set.accept(PALETTE[(i + 1) % PALETTE.length]);
        });
    }

    private static int step(int v, int by, int min, int max) { return v + by > max ? min : v + by; }

    private static double step(double v, double by, double min, double max) {
        return v + by > max + 1e-9 ? min : Math.round((v + by) * 100) / 100.0;
    }

    private static String pct(double v) { return Math.round(v * 100) + "%"; }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        g.drawCenteredString(font, title, width / 2, 9, 0xFFFFFFFF);
    }

    @Override
    public void onClose() { minecraft.setScreen(parent); }
}
