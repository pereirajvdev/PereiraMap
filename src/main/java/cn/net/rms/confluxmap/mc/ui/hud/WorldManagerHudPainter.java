package cn.net.rms.confluxmap.mc.ui.hud;

import kaptainwutax.seedcrackerX.SeedCracker;
import kaptainwutax.seedcrackerX.cracker.storage.WorldAnalysisContext;
import kaptainwutax.seedcrackerX.cracker.storage.WorldDataGroup;
import cn.net.rms.confluxmap.core.config.ConfluxConfig;
import cn.net.rms.confluxmap.core.util.Argb;
import cn.net.rms.confluxmap.mc.render.GuiShapes;
import cn.net.rms.confluxmap.mc.ui.GuiDraw;
import net.minecraft.client.Minecraft;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Compact world and seed-analysis summary rendered in the minimap HUD pass. */
final class WorldManagerHudPainter {
    private static final int PANEL_WIDTH = 194;
    private static final int ROW_HEIGHT = 13;
    private static final int MAX_GROUPS = 5;
    private static final int TEXT = 0xFFF2F2F5;
    private static final int MUTED = 0xFFB9BAC5;
    private static final int ACTIVE = 0xFF78D8C6;

    private final Minecraft client;
    private final ConfluxConfig config;

    WorldManagerHudPainter(final Minecraft client, final ConfluxConfig config) {
        this.client = client;
        this.config = config;
    }

    void draw(final GuiDraw draw, final int mapX, final int mapY, final int mapSize, final float alpha) {
        if (!config.worldManagerHudEnabled || SeedCracker.get() == null
            || SeedCracker.get().getWorldDataManager() == null) {
            return;
        }
        final var manager = SeedCracker.get().getWorldDataManager();
        final List<WorldDataGroup> groups = manager.getGroups().stream()
            .sorted(Comparator.comparing((WorldDataGroup group) -> !group.active))
            .toList();
        final int visibleCount = Math.min(groups.size(), MAX_GROUPS);
        final int rows = Math.max(1, visibleCount);
        final int panelHeight = 22 + rows * ROW_HEIGHT;
        final int screenWidth = client.getWindow().getGuiScaledWidth();
        final int screenHeight = client.getWindow().getGuiScaledHeight();
        int panelX = mapX >= PANEL_WIDTH + 10 ? mapX - PANEL_WIDTH - 6 : mapX + mapSize + 6;
        panelX = Math.max(4, Math.min(panelX, screenWidth - PANEL_WIDTH - 4));
        final int panelY = Math.max(4, Math.min(mapY, screenHeight - panelHeight - 4));
        final var matrices = draw.matrices();
        GuiShapes.fillRect(matrices, panelX, panelY, PANEL_WIDTH, panelHeight,
            Argb.scaleAlpha(0xE8101118, alpha));
        GuiShapes.fillRect(matrices, panelX, panelY, PANEL_WIDTH, 1, Argb.scaleAlpha(0xCC78D8C6, alpha));
        draw.drawTextWithShadow(client.font, "Mundos  ·  " + groups.size(), panelX + 7, panelY + 5,
            Argb.scaleAlpha(TEXT, alpha));

        if (groups.isEmpty()) {
            draw.drawTextWithShadow(client.font, "Nenhum mundo cadastrado", panelX + 7, panelY + 19,
                Argb.scaleAlpha(MUTED, alpha));
            return;
        }
        int y = panelY + 19;
        for (int i = 0; i < visibleCount; i++) {
            final WorldDataGroup group = groups.get(i);
            final int observations = manager.getObservationsForGroup(group.id).size();
            final List<WorldAnalysisContext> contexts = manager.getAnalysisContexts(group.id);
            final double currentBits = contexts.stream()
                .mapToDouble(context -> context.storage.getBaseBits()).max().orElse(0.0D);
            final double wantedBits = contexts.stream()
                .mapToDouble(context -> context.storage.getWantedBits()).max().orElse(32.0D);
            final String label = String.format(Locale.ROOT, "%s  ·  %d obs  ·  %.0f/%.0f bits",
                group.name, observations, currentBits, wantedBits);
            draw.drawTextWithShadow(client.font, fit(label, PANEL_WIDTH - 14), panelX + 7, y,
                Argb.scaleAlpha(group.active ? ACTIVE : TEXT, alpha));
            y += ROW_HEIGHT;
        }
        if (groups.size() > visibleCount) {
            draw.drawTextWithShadow(client.font, "+" + (groups.size() - visibleCount) + " mundos",
                panelX + 7, y, Argb.scaleAlpha(MUTED, alpha));
        }
    }

    private String fit(final String value, final int maxWidth) {
        if (client.font.width(value) <= maxWidth) return value;
        String result = value;
        while (!result.isEmpty() && client.font.width(result + "…") > maxWidth) {
            result = result.substring(0, result.length() - 1);
        }
        return result + "…";
    }
}
