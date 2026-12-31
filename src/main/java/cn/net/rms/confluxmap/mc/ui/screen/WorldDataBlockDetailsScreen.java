package cn.net.rms.confluxmap.mc.ui.screen;

import cn.net.rms.confluxmap.compat.Widgets;
import cn.net.rms.confluxmap.mc.ui.GuiDraw;
import kaptainwutax.seedcrackerX.SeedCracker;
import kaptainwutax.seedcrackerX.config.WorldDataScreens;
import kaptainwutax.seedcrackerX.cracker.storage.WorldAnalysisContext;
import kaptainwutax.seedcrackerX.cracker.storage.WorldDataBlock;
import kaptainwutax.seedcrackerX.cracker.storage.WorldDataGroup;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** ConfigScreen-style details and actions for one collected data block. */
public final class WorldDataBlockDetailsScreen extends ConfluxScreen {
    private static final int MARGIN = 8;
    private static final int ROW_HEIGHT = 22;
    private static final int TOP = 42;
    private static final int BOTTOM_MARGIN = 30;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        .withZone(ZoneId.systemDefault());

    private final Screen parent;
    private final String blockId;
    private final RowScrollPane pane = new RowScrollPane(ROW_HEIGHT);
    private int rowX;
    private int rowWidth;
    private int contentHeight;
    private List<Row> visibleRows = List.of();

    public WorldDataBlockDetailsScreen(final Screen parent, final String blockId) {
        super(Component.literal("Data Block Details"));
        this.parent = parent;
        this.blockId = blockId;
    }

    @Override
    protected void init() {
        rowWidth = Math.min(560, width - MARGIN * 2 - 10);
        rowX = (width - rowWidth) / 2;
        rebuild();
    }

    private void rebuild() {
        clearWidgets();
        final WorldDataBlock block = findBlock();
        final List<Row> rows = block == null ? List.of()
            : makeRows(block);
        visibleRows = rows;
        contentHeight = rows.size() * ROW_HEIGHT;
        final int viewport = viewportHeight();
        pane.scrollOffset(Math.min(pane.scrollOffset(), Math.max(0, contentHeight - viewport)));
        final int first = pane.scrollOffset() / ROW_HEIGHT;
        final int last = Math.min(rows.size(), first + viewport / ROW_HEIGHT + 2);
        for (int index = first; index < last; index++) {
            final Row row = rows.get(index);
            final int y = TOP + index * ROW_HEIGHT - pane.scrollOffset();
            if (y < TOP || y + ROW_HEIGHT > height - BOTTOM_MARGIN) continue;
            final var button = Widgets.button(rowX, y, rowWidth, ROW_HEIGHT - 2,
                Component.literal(row.label()), ignored -> row.action().run());
            if (!row.enabled()) button.active = false;
            addRenderableWidget(button);
        }
        addRenderableWidget(Widgets.button(rowX, height - BOTTOM_MARGIN + 4, 90, 20,
            Component.literal("Back"), ignored -> onClose()));
        addRenderableWidget(Widgets.button(width - rowX - 90, height - BOTTOM_MARGIN + 4, 90, 20,
            Component.literal("Done"), ignored -> onClose()));
    }

    private List<Row> makeRows(final WorldDataBlock block) {
        final List<Row> rows = new ArrayList<>();
        rows.add(Row.info("Server: " + block.sourceServer));
        rows.add(Row.info("Dimension: " + dimensionName(block) + " (" + block.dimensionId + ")"));
        rows.add(Row.info("Created: " + DATE.format(Instant.ofEpochMilli(block.createdAt))));
        rows.add(Row.info("Observations: " + block.observations.size()
            + " | Default World: " + worldName(block.defaultGroupId)));
        rows.add(Row.action("Manage structures and observations", () ->
            Minecraft.getInstance().gui.setScreen(WorldDataScreens.observations(this, blockId))));
        rows.add(Row.action("Change default World", () ->
            Minecraft.getInstance().gui.setScreen(WorldDataScreens.blocks(this, block.defaultGroupId))));
        if (block.legacy || "unknown".equals(block.dimensionType)) {
            rows.add(Row.action("Classify dimension: " + dimensionName(block), () -> cycleDimension(block)));
        }
        for (final WorldAnalysisContext context : SeedCracker.get().getWorldDataManager().getAnalysisContexts().stream()
            .filter(item -> item.sourceBlockIds.contains(blockId)).toList()) {
            final String seeds = context.storage.getTimeMachine().worldSeeds.stream()
                .limit(2).map(String::valueOf).toList().toString();
            rows.add(Row.info("Context " + context.id + " | seeds " + seeds));
        }
        return rows;
    }

    private void cycleDimension(final WorldDataBlock block) {
        final List<String[]> dimensions = List.of(
            new String[]{"minecraft:overworld", "overworld"},
            new String[]{"minecraft:the_nether", "none"},
            new String[]{"minecraft:the_end", "end"}
        );
        int current = -1;
        for (int index = 0; index < dimensions.size(); index++) {
            if (dimensions.get(index)[0].equals(block.dimensionId)) current = index;
        }
        final String[] next = dimensions.get((current + 1) % dimensions.size());
        SeedCracker.get().getWorldDataManager().setBlockDimension(blockId, next[0], next[1]);
        pane.scrollOffset(0);
        rebuild();
    }

    private WorldDataBlock findBlock() {
        return SeedCracker.get().getWorldDataManager().getBlocks().stream()
            .filter(block -> block.id.equals(blockId)).findFirst().orElse(null);
    }

    private String worldName(final String id) {
        if (id == null) return "Unassigned";
        return SeedCracker.get().getWorldDataManager().getGroups().stream()
            .filter(world -> world.id.equals(id)).map(world -> world.name).findFirst().orElse("Removed World");
    }

    private int viewportHeight() {
        return Math.max(ROW_HEIGHT, height - BOTTOM_MARGIN - TOP);
    }

    private static String dimensionName(final WorldDataBlock block) {
        return switch (block.dimensionType) {
            case "overworld" -> "Overworld";
            case "none" -> "Nether";
            case "end" -> "End";
            default -> block.dimensionType;
        };
    }

    //#if MC>=260100
    @Override
    public boolean mouseScrolled(final double mouseX, final double mouseY,
                                 final double horizontalAmount, final double amount) {
        if (pane.consumesScroll(mouseX, mouseY, amount, rowX, rowWidth, TOP, height - BOTTOM_MARGIN)) {
            if (pane.scrollBy(amount, contentHeight, viewportHeight())) rebuild();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, amount);
    }
    //#else
    //$$ @Override
    //$$ public boolean mouseScrolled(final double mouseX, final double mouseY, final double amount) {
    //$$     if (pane.consumesScroll(mouseX, mouseY, amount, rowX, rowWidth, TOP, height - BOTTOM_MARGIN)) {
    //$$         if (pane.scrollBy(amount, contentHeight, viewportHeight())) rebuild();
    //$$         return true;
    //$$     }
    //$$     return super.mouseScrolled(mouseX, mouseY, amount);
    //$$ }
    //#endif

    @Override
    protected void renderContents(final GuiDraw draw, final int mouseX, final int mouseY, final float tickDelta) {
        draw.renderBackground(this, mouseX, mouseY, tickDelta);
        final String title = getTitle().getString();
        draw.drawTextWithShadow(font, title, width / 2f - font.width(title) / 2f, 8, 0xFFFFFFFF);
        if (visibleRows.isEmpty()) {
            draw.drawTextWithShadow(font, "This data block is no longer available.", rowX, TOP + 4, 0xFFBBBBBB);
        }
        pane.drawScrollbar(draw, rowX + rowWidth + 4, TOP, contentHeight, viewportHeight(),
            0xFF3A3A3A, 0xFFFFFFFF);
    }

    @Override
    public void onClose() {
        requestClose(parent);
    }

    private record Row(String label, Runnable action, boolean enabled) {
        static Row info(final String label) { return new Row(label, () -> {}, false); }
        static Row action(final String label, final Runnable action) { return new Row(label, action, true); }
    }
}
