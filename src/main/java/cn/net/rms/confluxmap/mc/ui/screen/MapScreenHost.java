package cn.net.rms.confluxmap.mc.ui.screen;

import cn.net.rms.confluxmap.core.color.DaylightModel;
import cn.net.rms.confluxmap.core.config.ConfluxConfig;
import cn.net.rms.confluxmap.core.predict.PredictionTileService;
import cn.net.rms.confluxmap.mc.net.ChunkLoadStateClient;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.AbstractWidget;

/**
 * Narrow host seam for map sub-controllers that need widgets, screens or frame geometry but
 * must not reach into {@link FullscreenMapScreen}'s mutable fields directly.
 */
interface MapScreenHost {
    /** The host map screen itself, for screen re-selection when a child flow closes. */
    FullscreenMapScreen screen();

    /** Immutable frame for the map's current fullscreen viewport. */
    MapFrameContext currentFrameContext();

    int currentLod();

    Font font();

    ConfluxConfig config();

    DaylightModel daylightModel();

    PredictionTileService predictionTiles();

    ChunkLoadStateClient chunkLoadStates();

    /** Whether the chunk load-state overlay is currently showing band levels. */
    boolean loadStateLevelsShown();

    <T extends AbstractWidget> T addWidget(T widget);

    void clearMapWidgets();

    void openChildScreen(Screen child);

    void rebuildToolbar();

    void clearMapPointerPress();

    void cancelAnnotationPointer();
}
