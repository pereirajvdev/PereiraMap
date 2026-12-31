package cn.net.rms.confluxmap.mc.ui.screen;

import cn.net.rms.confluxmap.compat.Texts;
import cn.net.rms.confluxmap.compat.Widgets;
import cn.net.rms.confluxmap.mc.ui.GuiDraw;
import kaptainwutax.seedcrackerX.SeedCracker;
import kaptainwutax.seedcrackerX.config.WorldDataScreens;
import kaptainwutax.seedcrackerX.cracker.storage.StoredObservation;
import kaptainwutax.seedcrackerX.cracker.storage.WorldDataBlock;
import kaptainwutax.seedcrackerX.cracker.storage.WorldDataGroup;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** ConfigScreen-style front page for Seedcracker Worlds and captured structures. */
public final class WorldsManagementScreen extends ConfluxScreen {
    private enum Tab { WORLDS, BLOCKS, STRUCTURES }

    private static final int MARGIN = 8;
    private static final int TAB_Y = 26;
    private static final int TAB_HEIGHT = 20;
    private static final int TAB_GAP = 4;
    private static final int ROW_HEIGHT = 22;
    private static final int BOTTOM_MARGIN = 30;

    private final Screen parent;
    private final RowScrollPane pane = new RowScrollPane(ROW_HEIGHT);
    private Tab tab = Tab.WORLDS;
    private EditBox search;
    private String query = "";
    private int rowX;
    private int rowWidth;
    private int contentHeight;
    private List<Row> visibleRows = List.of();

    public WorldsManagementScreen(final Screen parent) {
        super(Component.literal("Worlds and Structures"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        rowWidth = Math.min(560, width - MARGIN * 2 - 10);
        rowX = (width - rowWidth) / 2;
        rebuild();
    }

    private void rebuild() {
        clearWidgets();
        addTabs();
        final int top = rowsTop();
        if (search == null || Widgets.x(search) != rowX || Widgets.y(search) != top - ROW_HEIGHT) {
            search = new EditBox(font, rowX, top - ROW_HEIGHT, rowWidth, ROW_HEIGHT - 2,
                Texts.translatable("confluxmap.screen.config.search"));
            search.setMaxLength(64);
            Widgets.setText(search, query);
        }
        search.setSuggestion(query.isEmpty()
            ? Texts.translatable("confluxmap.screen.config.search").getString() : null);
        addRenderableWidget(search);

        visibleRows = makeRows().stream().filter(row -> matches(row.label())).toList();
        contentHeight = visibleRows.size() * ROW_HEIGHT;
        final int viewport = viewportHeight();
        pane.scrollOffset(Math.min(pane.scrollOffset(), Math.max(0, contentHeight - viewport)));
        final int first = pane.scrollOffset() / ROW_HEIGHT;
        final int last = Math.min(visibleRows.size(), first + viewport / ROW_HEIGHT + 2);
        for (int i = first; i < last; i++) {
            final Row row = visibleRows.get(i);
            final int y = top + i * ROW_HEIGHT - pane.scrollOffset();
            if (y < top || y + ROW_HEIGHT > height - BOTTOM_MARGIN) continue;
            final int detailWidth = row.detail() == null ? 0 : 78;
            addRenderableWidget(Widgets.button(
                rowX, y, rowWidth - detailWidth - (detailWidth == 0 ? 0 : 4), ROW_HEIGHT - 2,
                Component.literal(row.label()), ignored -> row.action().run()
            ));
            if (row.detail() != null) {
                addRenderableWidget(Widgets.button(
                    rowX + rowWidth - detailWidth, y, detailWidth, ROW_HEIGHT - 2,
                    Component.literal(row.detailLabel()), ignored -> row.detail().run()
                ));
            }
        }
        addRenderableWidget(Widgets.button(rowX, height - BOTTOM_MARGIN + 4, 150, 20,
            Component.literal(footerAction()), ignored -> footerActionRun()));
        addRenderableWidget(Widgets.button(width - rowX - 90, height - BOTTOM_MARGIN + 4, 90, 20,
            Texts.translatable("confluxmap.screen.waypoint.done"), ignored -> onClose()));
    }

    private void addTabs() {
        final Tab[] values = Tab.values();
        final ConfigTabLayout layout = ConfigTabLayout.fit(width, values.length, MARGIN, TAB_GAP, TAB_Y, TAB_HEIGHT);
        final int startX = width / 2 - layout.totalWidth() / 2;
        for (int i = 0; i < values.length; i++) {
            final Tab value = values[i];
            final String label = (value == tab ? "• " : "") + tabLabel(value);
            addRenderableWidget(Widgets.button(
                startX + i % layout.columns() * (layout.tabWidth() + TAB_GAP),
                TAB_Y + i / layout.columns() * (TAB_HEIGHT + TAB_GAP),
                layout.tabWidth(), TAB_HEIGHT, Component.literal(label), ignored -> {
                    tab = value;
                    pane.scrollOffset(0);
                    rebuild();
                }
            ));
        }
    }

    private List<Row> makeRows() {
        final var manager = SeedCracker.get().getWorldDataManager();
        final List<Row> rows = new ArrayList<>();
        if (tab == Tab.WORLDS) {
            for (final WorldDataGroup world : manager.getGroups()) {
                final String active = world.id.equals(manager.getActiveGroupId()) ? "  ·  ACTIVE" : "";
                rows.add(new Row(world.name + active + "  ·  " + world.blockIds.size() + " blocks",
                    () -> manager.selectGroup(world.id), "Details", () -> Minecraft.getInstance().gui.setScreen(
                        WorldDataScreens.groupDetails(this, world.id))));
            }
            if (rows.isEmpty()) rows.add(new Row("No Worlds yet. Use Add World to create one.", () -> {}, null, null));
        } else if (tab == Tab.BLOCKS) {
            rows.add(new Row("Associate collection blocks with a World", () -> Minecraft.getInstance().gui.setScreen(
                WorldDataScreens.blocks(this)), null, null));
            for (final WorldDataBlock block : manager.getBlocks()) {
                final String label = shortId(block.id) + "  ·  " + dimensionName(block) + "  ·  "
                    + block.observations.size() + " observations  ·  " + worldName(block.defaultGroupId);
                rows.add(new Row(label, () -> Minecraft.getInstance().gui.setScreen(
                    WorldDataScreens.blockDetails(this, block.id)), null, null));
            }
        } else {
            rows.add(new Row("Assign captured structures to Worlds", () -> Minecraft.getInstance().gui.setScreen(
                WorldDataScreens.observations(this)), null, null));
            for (final WorldDataBlock block : manager.getBlocks()) {
                for (final StoredObservation observation : block.observations) {
                    if (!"feature".equals(observation.kind)) continue;
                    final String groupId = observation.groupId == null ? block.defaultGroupId : observation.groupId;
                    final String label = observation.type + "  ·  " + observation.chunkX + ", " + observation.chunkZ
                        + "  ·  " + worldName(groupId);
                    rows.add(new Row(label, () -> Minecraft.getInstance().gui.setScreen(
                        WorldDataScreens.observations(this)), "Block", () -> Minecraft.getInstance().gui.setScreen(
                        WorldDataScreens.blockDetails(this, block.id))));
                }
            }
        }
        return rows;
    }

    private String footerAction() {
        return switch (tab) {
            case WORLDS -> "Add World";
            case BLOCKS -> "Assign Blocks";
            case STRUCTURES -> "Assign Structures";
        };
    }

    private void footerActionRun() {
        switch (tab) {
            case WORLDS -> Minecraft.getInstance().gui.setScreen(WorldDataScreens.newWorld(this));
            case BLOCKS -> Minecraft.getInstance().gui.setScreen(WorldDataScreens.blocks(this));
            case STRUCTURES -> Minecraft.getInstance().gui.setScreen(WorldDataScreens.observations(this));
        }
    }

    private boolean matches(final String value) {
        return query.isBlank() || value.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT));
    }

    private int rowsTop() {
        return ConfigTabLayout.fit(
            width, Tab.values().length, MARGIN, TAB_GAP, TAB_Y, TAB_HEIGHT
        ).contentTop() + ROW_HEIGHT + 4;
    }

    private int viewportHeight() {
        return Math.max(ROW_HEIGHT, height - BOTTOM_MARGIN - rowsTop());
    }

    private String tabLabel(final Tab value) {
        return switch (value) {
            case WORLDS -> "Worlds";
            case BLOCKS -> "Data Blocks";
            case STRUCTURES -> "Structures";
        };
    }

    private String worldName(final String id) {
        if (id == null) return "Unassigned";
        return SeedCracker.get().getWorldDataManager().getGroups().stream()
            .filter(world -> world.id.equals(id)).map(world -> world.name).findFirst().orElse("Removed World");
    }

    private static String shortId(final String id) {
        return id.substring(0, Math.min(8, id.length()));
    }

    private static String dimensionName(final WorldDataBlock block) {
        return switch (block.dimensionType) {
            case "overworld" -> "Overworld";
            case "none" -> "Nether";
            case "end" -> "End";
            default -> block.dimensionType;
        };
    }

    @Override
    public void tick() {
        super.tick();
        if (search != null) {
            final String current = Widgets.text(search);
            if (!current.equals(query)) {
                final boolean refocus = getFocused() == search;
                query = current;
                pane.scrollOffset(0);
                rebuild();
                if (refocus) setFocused(search);
            }
        }
    }

    //#if MC>=260100
    @Override
    public boolean mouseScrolled(final double mouseX, final double mouseY,
                                 final double horizontalAmount, final double amount) {
        if (pane.blocksScroll(getFocused())) return true;
        if (pane.consumesScroll(mouseX, mouseY, amount, rowX, rowWidth,
            rowsTop(), height - BOTTOM_MARGIN)) {
            if (pane.scrollBy(amount, contentHeight, viewportHeight())) rebuild();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, amount);
    }
    //#else
    //$$ @Override
    //$$ public boolean mouseScrolled(final double mouseX, final double mouseY, final double amount) {
    //$$     if (pane.blocksScroll(getFocused())) return true;
    //$$     if (pane.consumesScroll(mouseX, mouseY, amount, rowX, rowWidth, rowsTop(), height - BOTTOM_MARGIN)) {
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
        pane.drawScrollbar(draw, rowX + rowWidth + 4, rowsTop(), contentHeight, viewportHeight(),
            0xFF3A3A3A, 0xFFFFFFFF);
    }

    @Override
    public void onClose() {
        requestClose(parent);
    }

    private record Row(String label, Runnable action, String detailLabel, Runnable detail) {}
}
