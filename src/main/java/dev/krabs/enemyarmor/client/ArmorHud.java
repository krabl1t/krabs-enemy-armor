package dev.krabs.enemyarmor.client;

import dev.krabs.enemyarmor.core.*;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Draws all three display modes. Nametag mode projects the head position onto the HUD. */
final class ArmorHud {
    private static final int PAD = 3;
    private static final Map<String, ItemStack> ICONS = new HashMap<>();

    private record Cell(ItemStack icon, List<String> lines, int color, double fraction, boolean unknown) { }

    private record Panel(String title, List<Cell> cells, boolean detailed, boolean highlight, int width, int height) { }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        Config c = KrabsClient.config;
        if (!c.hudVisible || !c.trackingEnabled || mc.options.hideGui || mc.player == null || mc.level == null) return;
        long now = System.currentTimeMillis();
        UUID target = KrabsClient.target;

        switch (c.displayMode) {
            case TARGET -> {
                PlayerRecord r = target == null ? null : KrabsClient.TRACKER.get(target);
                if (r != null && r.live) place(g, c, List.of(panel(mc, c, r, true, false, now)));
            }
            case NEARBY -> {
                List<Panel> panels = new ArrayList<>();
                for (PlayerRecord r : KrabsClient.TRACKER.ranked(target, now)) {
                    if (panels.size() >= c.maxPlayersShown) break;
                    boolean isTarget = r.uuid.equals(target);
                    panels.add(panel(mc, c, r, isTarget, isTarget, now));
                }
                if (c.showOutdated) {
                    KrabsClient.TRACKER.all().stream().filter(r -> !r.live)
                            .sorted(Comparator.comparingLong((PlayerRecord r) -> -r.lastSeenMillis))
                            .limit(Math.max(0, c.maxPlayersShown - panels.size()))
                            .forEach(r -> panels.add(panel(mc, c, r, false, false, now)));
                }
                place(g, c, panels);
            }
            case NAMETAG -> nametags(g, mc, c, delta.getGameTimeDeltaPartialTick(false), target, now);
        }
    }

    private static Panel panel(Minecraft mc, Config c, PlayerRecord r, boolean isTarget, boolean highlight, long now) {
        boolean detailed = c.preset == Config.Preset.DETAILED
                || (c.preset == Config.Preset.COMPACT && c.expandTarget && isTarget);
        String title = r.name;
        if (!r.live) title += "  OUTDATED " + age(now - r.lastSeenMillis);
        else if (r.inCombat(now)) title += "  (combat)";

        List<Cell> cells = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            PieceState p = r.pieces[i];
            if (!p.present()) continue;
            boolean unknown = p.accuracy == Accuracy.UNKNOWN;
            String approx = p.accuracy == Accuracy.ESTIMATED ? "~" : "";
            String pct = unknown ? "?" : approx + p.percent() + "%";
            String points = (unknown ? "?" : approx + p.remaining) + " / " + p.maxDurability;
            String tag = !c.showAccuracy ? "" : switch (p.accuracy) {
                case EXACT -> "EXACT";
                case ESTIMATED -> "ESTIMATED";
                case UNKNOWN -> "UNKNOWN";
            };
            if (p.broken) pct = "BROKEN";

            List<String> lines = new ArrayList<>();
            if (detailed) {
                lines.add(PlayerRecord.SLOT_NAMES[i] + (c.showPercent ? ": " + pct : ""));
                if (c.showPoints) lines.add(points);
                if (!tag.isEmpty()) lines.add(tag);
            } else {
                String shortTag = tag.isEmpty() ? "" : switch (p.accuracy) {
                    case EXACT -> " E";
                    case ESTIMATED -> " ES";
                    case UNKNOWN -> " U";
                };
                if (c.preset == Config.Preset.MINIMALIST && c.showPoints) {
                    lines.add((unknown ? "?" : approx + p.remaining) + shortTag);
                } else if (c.showPercent) {
                    lines.add(pct + shortTag);
                } else if (c.showPoints) {
                    lines.add((unknown ? "?" : approx + p.remaining) + shortTag);
                }
            }
            double fraction = p.maxDurability <= 0 ? 0 : (double) p.remaining / p.maxDurability;
            int color = c.argb(r.live ? c.durabilityColor(p) : c.colorUnknown, 1);
            cells.add(new Cell(icon(p.itemId), lines, color, fraction, unknown));
        }

        int icon = c.iconSize, lineHeight = (int) Math.ceil(10 * c.textScale);
        int titleWidth = (int) Math.ceil(mc.font.width(title) * c.textScale);
        int width = 0, height = 0;
        for (Cell cell : cells) {
            int text = 0;
            for (String s : cell.lines) text = Math.max(text, (int) Math.ceil(mc.font.width(s) * c.textScale));
            int textHeight = cell.lines.size() * lineHeight + (c.showBar ? 3 : 0);
            if (detailed) {
                width = Math.max(width, icon + 4 + Math.max(text, 60));
                height += Math.max(icon, textHeight) + c.spacing;
            } else {
                width += Math.max(icon, text) + c.spacing + 2;
                height = Math.max(height, icon + textHeight + 1);
            }
        }
        if (cells.isEmpty()) height = 0;
        return new Panel(title, cells, detailed, highlight,
                Math.max(width, titleWidth) + PAD * 2, height + lineHeight + PAD * 2);
    }

    private static void draw(GuiGraphics g, Minecraft mc, Config c, Panel p, int x, int y) {
        if (c.showBackground) g.fill(x, y, x + p.width, y + p.height, c.argb(c.colorBackground, 0.5));
        if (p.highlight) {
            int col = c.argb(c.colorTarget, 1);
            g.fill(x, y, x + p.width, y + 1, col);
            g.fill(x, y + p.height - 1, x + p.width, y + p.height, col);
            g.fill(x, y, x + 1, y + p.height, col);
            g.fill(x + p.width - 1, y, x + p.width, y + p.height, col);
        }
        int lineHeight = (int) Math.ceil(10 * c.textScale);
        text(g, mc, c, p.title, x + PAD, y + PAD, c.argb(p.highlight ? c.colorTarget : c.colorText, 1));
        int cx = x + PAD, cy = y + PAD + lineHeight;
        int icon = c.iconSize;
        for (Cell cell : p.cells) {
            g.pose().pushMatrix();
            g.pose().translate(cx, cy);
            g.pose().scale(icon / 16f, icon / 16f);
            g.renderItem(cell.icon, 0, 0);
            g.pose().popMatrix();

            int textX = p.detailed ? cx + icon + 4 : cx;
            int textY = p.detailed ? cy : cy + icon + 1;
            int w = 0;
            for (String s : cell.lines) {
                text(g, mc, c, s, textX, textY, cell.color);
                textY += lineHeight;
                w = Math.max(w, (int) Math.ceil(mc.font.width(s) * c.textScale));
            }
            int cellWidth = Math.max(icon, w);
            if (c.showBar) {
                int barWidth = p.detailed ? 60 : cellWidth;
                g.fill(textX, textY, textX + barWidth, textY + 2, c.argb("#303030", 1));
                if (cell.unknown) { // dashed bar: nothing known
                    for (int i = 0; i < barWidth; i += 4)
                        g.fill(textX + i, textY, textX + Math.min(barWidth, i + 2), textY + 2, cell.color);
                } else {
                    g.fill(textX, textY, textX + (int) Math.round(barWidth * cell.fraction), textY + 2, cell.color);
                }
                textY += 3;
            }
            if (p.detailed) cy += Math.max(icon, textY - cy) + c.spacing;
            else cx += cellWidth + c.spacing + 2;
        }
    }

    private static void place(GuiGraphics g, Config c, List<Panel> panels) {
        if (panels.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        int width = 0, height = 0;
        for (Panel p : panels) {
            width = Math.max(width, p.width);
            height += p.height + c.spacing;
        }
        float s = (float) c.scale;
        int screenW = mc.getWindow().getGuiScaledWidth(), screenH = mc.getWindow().getGuiScaledHeight();
        float x = (float) (Math.max(0, screenW - width * s) * c.hudX);
        float y = (float) (Math.max(0, screenH - height * s) * c.hudY);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(s, s);
        int py = 0;
        for (Panel p : panels) {
            draw(g, mc, c, p, 0, py);
            py += p.height + c.spacing;
        }
        g.pose().popMatrix();
    }

    private static void nametags(GuiGraphics g, Minecraft mc, Config c, float partial, UUID target, long now) {
        double yaw = mc.player.getViewYRot(partial), pitch = mc.player.getViewXRot(partial);
        Vec3 camera = mc.player.getEyePosition(partial);
        if (!mc.options.getCameraType().isFirstPerson()) { // approximate the third-person camera
            if (mc.options.getCameraType().isMirrored()) {
                yaw += 180;
                pitch = -pitch;
            }
            double[] f = Projection.forward(yaw, pitch);
            camera = camera.subtract(f[0] * 4, f[1] * 4, f[2] * 4);
        }
        double fov = mc.options.fov().get() * (mc.player.isSprinting() ? 1.15 : 1.0);
        int screenW = mc.getWindow().getGuiScaledWidth(), screenH = mc.getWindow().getGuiScaledHeight();

        Map<UUID, AbstractClientPlayer> entities = new HashMap<>();
        for (AbstractClientPlayer p : mc.level.players()) entities.put(p.getUUID(), p);

        List<PlayerRecord> ranked = KrabsClient.TRACKER.ranked(target, now);
        ranked = new ArrayList<>(ranked.subList(0, Math.min(ranked.size(), c.maxPlayersShown)));
        Collections.reverse(ranked); // target drawn last, on top
        for (PlayerRecord r : ranked) {
            AbstractClientPlayer e = entities.get(r.uuid);
            // Never draw through walls.
            if (e == null || e.isInvisibleTo(mc.player) || !mc.player.hasLineOfSight(e)) continue;
            Vec3 d = e.getPosition(partial).add(0, e.getBbHeight() + 0.75, 0).subtract(camera);
            double[] at = Projection.toScreen(d.x, d.y, d.z, yaw, pitch, fov, screenW, screenH);
            if (at == null) continue;
            boolean isTarget = r.uuid.equals(target);
            Panel panel = panel(mc, c, r, isTarget, isTarget, now);
            float s = (float) (c.scale * Math.max(0.5, Math.min(1.0, 8.0 / Math.max(1, d.length()))));
            g.pose().pushMatrix();
            g.pose().translate((float) at[0] - panel.width * s / 2, (float) at[1] - panel.height * s);
            g.pose().scale(s, s);
            draw(g, mc, c, panel, 0, 0);
            g.pose().popMatrix();
        }
    }

    private static void text(GuiGraphics g, Minecraft mc, Config c, String s, int x, int y, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale((float) c.textScale, (float) c.textScale);
        g.drawString(mc.font, s, 0, 0, color, true);
        g.pose().popMatrix();
    }

    private static ItemStack icon(String itemId) {
        return ICONS.computeIfAbsent(itemId,
                id -> new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id))));
    }

    private static String age(long millis) {
        long s = millis / 1000;
        if (s < 60) return s + "s ago";
        if (s < 3600) return s / 60 + "m ago";
        if (s < 86400) return s / 3600 + "h ago";
        return s / 86400 + "d ago";
    }
}
