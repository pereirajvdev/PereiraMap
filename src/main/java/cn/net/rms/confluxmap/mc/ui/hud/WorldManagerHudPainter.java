package cn.net.rms.confluxmap.mc.ui.hud;

import cn.net.rms.confluxmap.core.config.ConfluxConfig;
import cn.net.rms.confluxmap.core.util.Argb;
import cn.net.rms.confluxmap.mc.render.GuiShapes;
import cn.net.rms.confluxmap.mc.ui.GuiDraw;
import kaptainwutax.seedcrackerX.SeedCracker;
import kaptainwutax.seedcrackerX.cracker.storage.WorldAnalysisContext;
import kaptainwutax.seedcrackerX.cracker.storage.WorldDataGroup;
import net.minecraft.client.Minecraft;

import java.util.List;
import java.util.Locale;

/** Active World and seed-search progress rendered in the minimap HUD pass. */
final class WorldManagerHudPainter {
    private static final int PANEL_WIDTH = 194;
    private static final int PANEL_HEIGHT = 48;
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
        final String activeWorldId = manager.getActiveGroupId();
        final WorldDataGroup activeWorld = manager.getGroups().stream()
            .filter(group -> group.id.equals(activeWorldId)).findFirst().orElse(null);
        final int screenWidth = client.getWindow().getGuiScaledWidth();
        final int screenHeight = client.getWindow().getGuiScaledHeight();
        int panelX = mapX >= PANEL_WIDTH + 10 ? mapX - PANEL_WIDTH - 6 : mapX + mapSize + 6;
        panelX = Math.max(4, Math.min(panelX, screenWidth - PANEL_WIDTH - 4));
        final int panelY = Math.max(4, Math.min(mapY, screenHeight - PANEL_HEIGHT - 4));
        final var matrices = draw.matrices();
        GuiShapes.fillRect(matrices, panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT,
            Argb.scaleAlpha(0xE8101118, alpha));
        GuiShapes.fillRect(matrices, panelX, panelY, PANEL_WIDTH, 1, Argb.scaleAlpha(0xCC78D8C6, alpha));

        if (activeWorld == null) {
            draw.drawTextWithShadow(client.font, "Mundo ativo", panelX + 7, panelY + 5,
                Argb.scaleAlpha(TEXT, alpha));
            draw.drawTextWithShadow(client.font, "Nenhum mundo selecionado", panelX + 7, panelY + 20,
                Argb.scaleAlpha(MUTED, alpha));
            return;
        }

        final long structuresFound = manager.getObservationsForGroup(activeWorld.id).stream()
            .filter(observation -> "feature".equals(observation.kind)).count();
        final List<WorldAnalysisContext> contexts = manager.getAnalysisContexts(activeWorld.id);
        final double currentBits = contexts.stream()
            .mapToDouble(context -> context.storage.getBaseBits()).max().orElse(0.0D);
        final double wantedBits = contexts.stream()
            .mapToDouble(context -> context.storage.getWantedBits()).max().orElse(32.0D);
        final double missingBits = Math.max(0.0D, wantedBits - currentBits);

        draw.drawTextWithShadow(client.font, fit("Mundo: " + activeWorld.name, PANEL_WIDTH - 14),
            panelX + 7, panelY + 5, Argb.scaleAlpha(ACTIVE, alpha));
        draw.drawTextWithShadow(client.font, fit("Estruturas encontradas: " + structuresFound, PANEL_WIDTH - 14),
            panelX + 7, panelY + 19, Argb.scaleAlpha(TEXT, alpha));
        final String progress = missingBits > 0.0D
            ? String.format(Locale.ROOT, "Faltam %.1f bits base", missingBits)
            : "Limiar de bits base atingido";
        draw.drawTextWithShadow(client.font, fit(progress, PANEL_WIDTH - 14), panelX + 7, panelY + 32,
            Argb.scaleAlpha(MUTED, alpha));
    }

    private String fit(final String value, final int maxWidth) {
        if (client.font.width(value) <= maxWidth) return value;
        String result = value;
        while (!result.isEmpty() && client.font.width(result + "...") > maxWidth) {
            result = result.substring(0, result.length() - 1);
        }
        return result + "...";
    }
}
