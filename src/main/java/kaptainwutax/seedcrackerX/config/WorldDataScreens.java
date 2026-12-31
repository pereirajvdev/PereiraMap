package kaptainwutax.seedcrackerX.config;

import cn.net.rms.confluxmap.mc.ui.screen.WorldDataBlockDetailsScreen;
import cn.net.rms.confluxmap.mc.ui.screen.WorldDataSubscreens;
import cn.net.rms.confluxmap.mc.ui.screen.WorldsManagementScreen;
import net.minecraft.client.gui.screens.Screen;

/** Navigation entry points for the ConfigScreen-style World management screens. */
public final class WorldDataScreens {
    private WorldDataScreens() {}

    public static Screen root(final Screen parent) {
        return new WorldsManagementScreen(parent);
    }

    public static Screen groups(final Screen parent) {
        return root(parent);
    }

    public static Screen newWorld(final Screen parent) {
        return WorldDataSubscreens.newWorld(parent);
    }

    public static Screen blocks(final Screen parent) {
        return WorldDataSubscreens.dataBlocks(parent, null);
    }

    public static Screen blocks(final Screen parent, final String targetWorldId) {
        return WorldDataSubscreens.dataBlocks(parent, targetWorldId);
    }

    public static Screen observations(final Screen parent) {
        return WorldDataSubscreens.structures(parent, null);
    }

    public static Screen observations(final Screen parent, final String blockId) {
        return WorldDataSubscreens.structures(parent, blockId);
    }

    public static Screen groupDetails(final Screen parent, final String id) {
        return WorldDataSubscreens.worldDetails(parent, id);
    }

    public static Screen blockDetails(final Screen parent, final String id) {
        return new WorldDataBlockDetailsScreen(parent, id);
    }
}
