package dev.krabs.enemyarmor.client;

import dev.krabs.enemyarmor.core.PlayerRecord;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Manual deletion of saved profiles for the current server. */
final class ProfilesScreen extends Screen {
    private final Screen parent;
    private int page;

    ProfilesScreen(Screen parent) {
        super(Component.literal("Saved profiles (click to delete)"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        List<PlayerRecord> all = new ArrayList<>(KrabsClient.TRACKER.all());
        all.sort(Comparator.comparing(r -> r.name, String.CASE_INSENSITIVE_ORDER));
        int perPage = Math.max(1, (height - 80) / 22);
        int pages = Math.max(1, (all.size() + perPage - 1) / perPage);
        page = Math.min(page, pages - 1);
        for (int i = page * perPage; i < Math.min(all.size(), (page + 1) * perPage); i++) {
            PlayerRecord r = all.get(i);
            String label = "Delete " + r.name + (r.live ? " (nearby)" : " (outdated)");
            addRenderableWidget(Button.builder(Component.literal(label), b -> {
                KrabsClient.TRACKER.remove(r.uuid);
                KrabsClient.save();
                rebuildWidgets();
            }).bounds(width / 2 - 110, 28 + (i % perPage) * 22, 220, 20).build());
        }
        int bottom = height - 26;
        addRenderableWidget(Button.builder(Component.literal("Page " + (page + 1) + "/" + pages), b -> {
            page = (page + 1) % pages;
            rebuildWidgets();
        }).bounds(width / 2 - 154, bottom, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Delete all"), b -> {
            KrabsClient.TRACKER.clear();
            if (KrabsClient.serverKey != null) KrabsClient.store.delete(KrabsClient.serverKey);
            rebuildWidgets();
        }).bounds(width / 2 - 50, bottom, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose())
                .bounds(width / 2 + 54, bottom, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        g.drawCenteredString(font, title, width / 2, 10, 0xFFFFFFFF);
    }

    @Override
    public void onClose() { minecraft.setScreen(parent); }
}
