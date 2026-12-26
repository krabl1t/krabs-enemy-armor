package dev.krabs.enemyarmor.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/** All settings. Saved as config/krabs-enemyarmor.json; colors are "#RRGGBB". */
public final class Config {
    public enum DisplayMode { NAMETAG, TARGET, NEARBY }
    public enum Preset { COMPACT, MINIMALIST, DETAILED }

    public boolean trackingEnabled = true;
    public boolean hudVisible = true;
    public int trackingDistance = 32;
    public int updateIntervalTicks = 1;
    public DisplayMode displayMode = DisplayMode.TARGET;
    public Preset preset = Preset.COMPACT;
    public boolean expandTarget = true;
    public int maxPlayersShown = 5;
    public double targetAngleDegrees = 6;

    /** HUD position as a fraction of the free screen space: 0 = left/top, 1 = right/bottom. */
    public double hudX = 0.02;
    public double hudY = 0.25;
    public double scale = 1.0;
    public double opacity = 1.0;
    public double textScale = 1.0;
    public int iconSize = 16;
    public int spacing = 2;
    public boolean showBackground = true;
    public boolean showBar = true;
    public boolean showPercent = true;
    public boolean showPoints = true;
    public boolean showAccuracy = true;
    public boolean showOutdated = false;

    public boolean persistProfiles = true;
    /** 0 = never expire. */
    public int expireDays = 30;

    public String colorGreen = "#55FF55";
    public String colorYellow = "#FFFF55";
    public String colorOrange = "#FFAA00";
    public String colorRed = "#FF5555";
    public String colorBroken = "#AA0000";
    public String colorUnknown = "#AAAAAA";
    public String colorText = "#FFFFFF";
    public String colorBackground = "#000000";
    public String colorTarget = "#55FFFF";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static Config load(Path file) {
        if (Files.exists(file)) {
            try {
                Config c = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Config.class);
                if (c != null) return c.sanitize();
            } catch (IOException | RuntimeException e) {
                try { Files.copy(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING); }
                catch (IOException ignored) { }
            }
        }
        Config c = new Config();
        c.save(file);
        return c;
    }

    public void save(Path file) {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Files.writeString(file, GSON.toJson(sanitize()), StandardCharsets.UTF_8);
        } catch (IOException ignored) { }
    }

    public Config sanitize() {
        Config d = DEFAULTS;
        if (displayMode == null) displayMode = d.displayMode;
        if (preset == null) preset = d.preset;
        trackingDistance = clamp(trackingDistance, 4, 128);
        updateIntervalTicks = clamp(updateIntervalTicks, 1, 20);
        maxPlayersShown = clamp(maxPlayersShown, 1, 12);
        targetAngleDegrees = clamp(targetAngleDegrees, 1, 30);
        hudX = clamp(hudX, 0, 1);
        hudY = clamp(hudY, 0, 1);
        scale = clamp(scale, 0.5, 2.5);
        opacity = clamp(opacity, 0.2, 1);
        textScale = clamp(textScale, 0.5, 2);
        iconSize = clamp(iconSize, 8, 32);
        spacing = clamp(spacing, 0, 10);
        expireDays = clamp(expireDays, 0, 3650);
        colorGreen = color(colorGreen, d.colorGreen);
        colorYellow = color(colorYellow, d.colorYellow);
        colorOrange = color(colorOrange, d.colorOrange);
        colorRed = color(colorRed, d.colorRed);
        colorBroken = color(colorBroken, d.colorBroken);
        colorUnknown = color(colorUnknown, d.colorUnknown);
        colorText = color(colorText, d.colorText);
        colorBackground = color(colorBackground, d.colorBackground);
        colorTarget = color(colorTarget, d.colorTarget);
        return this;
    }

    private static final Config DEFAULTS = new Config();

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
    private static double clamp(double v, double lo, double hi) { return Double.isNaN(v) ? lo : Math.max(lo, Math.min(hi, v)); }
    private static String color(String v, String fallback) { return v != null && v.matches("#[0-9a-fA-F]{6}") ? v : fallback; }

    /** ARGB with the configured opacity multiplied by alpha. */
    public int argb(String hex, double alpha) {
        int a = (int) Math.round(255 * Math.max(0, Math.min(1, alpha * opacity)));
        return (a << 24) | Integer.parseInt(hex.substring(1), 16);
    }

    public String durabilityColor(PieceState p) {
        if (p.accuracy == Accuracy.UNKNOWN) return colorUnknown;
        int pct = p.percent();
        if (pct >= 70) return colorGreen;
        if (pct >= 40) return colorYellow;
        if (pct >= 20) return colorOrange;
        return pct >= 1 ? colorRed : colorBroken;
    }
}
