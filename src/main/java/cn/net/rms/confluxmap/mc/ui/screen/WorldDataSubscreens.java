package cn.net.rms.confluxmap.mc.ui.screen;

import cn.net.rms.confluxmap.compat.Widgets;
import cn.net.rms.confluxmap.mc.ui.GuiDraw;
import kaptainwutax.seedcrackerX.SeedCracker;
import kaptainwutax.seedcrackerX.config.WorldDataScreens;
import kaptainwutax.seedcrackerX.cracker.storage.StoredObservation;
import kaptainwutax.seedcrackerX.cracker.storage.WorldAnalysisContext;
import kaptainwutax.seedcrackerX.cracker.storage.WorldDataBlock;
import kaptainwutax.seedcrackerX.cracker.storage.WorldDataGroup;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** ConfigScreen-style child screens for Worlds, data blocks, and structures. */
public final class WorldDataSubscreens {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        .withZone(ZoneId.systemDefault());

    private WorldDataSubscreens() {}

    public static Screen newWorld(final Screen parent) {
        return new WorldNameScreen(parent, null, "");
    }

    public static Screen renameWorld(final Screen parent, final String id, final String name) {
        return new WorldNameScreen(parent, id, name);
    }

    public static Screen dataBlocks(final Screen parent, final String targetWorldId) {
        return new DataBlocksScreen(parent, targetWorldId);
    }

    public static Screen structures(final Screen parent, final String blockId) {
        return new StructuresScreen(parent, blockId);
    }

    public static Screen worldDetails(final Screen parent, final String id) {
        return new WorldDetailsScreen(parent, id);
    }

    private static ManagerAccess manager() {
        return new ManagerAccess(SeedCracker.get().getWorldDataManager());
    }

    private record ManagerAccess(kaptainwutax.seedcrackerX.cracker.storage.WorldDataManager value) {
        List<WorldDataBlock> blocks() { return value.getBlocks(); }
        List<WorldDataGroup> worlds() { return value.getGroups(); }
        String activeWorldId() { return value.getActiveGroupId(); }
        void selectWorld(final String id) { value.selectGroup(id); }
        void assignBlock(final String blockId, final String worldId) { value.setBlockDefaultGroup(blockId, worldId); }
        void assignObservation(final String blockId, final String observationId, final String worldId) {
            value.setObservationGroup(blockId, observationId, worldId);
        }
        void deleteWorld(final String id) { value.deleteGroup(id); }
        void renameWorld(final String id, final String name) { value.renameGroup(id, name); }
        void setWorldDimension(final String id, final String dimension) { value.setGroupDimension(id, dimension); }
        void createWorld(final String name, final String dimension) { value.createGroup(name, dimension); }
        List<WorldAnalysisContext> contexts(final String id) { return value.getAnalysisContexts(id); }
        List<StoredObservation> observations(final String id) { return value.getObservationsForGroup(id); }
        void classifyBlock(final String id, final String dimensionId, final String type) {
            value.setBlockDimension(id, dimensionId, type);
        }
    }

    private static String worldName(final String id) {
        if (id == null) return "Unassigned";
        return manager().worlds().stream().filter(world -> world.id.equals(id))
            .map(world -> world.name).findFirst().orElse("Removed World");
    }

    private static String dimensionName(final WorldDataBlock block) {
        return switch (block.dimensionType) {
            case "overworld" -> "Overworld";
            case "none" -> "Nether";
            case "end" -> "End";
            default -> block.dimensionType;
        };
    }

    private record DisplayRow(String label, Runnable action, boolean enabled, String detailLabel, Runnable detail) {
        static DisplayRow info(final String text) { return new DisplayRow(text, () -> {}, false, null, null); }
        static DisplayRow action(final String text, final Runnable run) {
            return new DisplayRow(text, run, true, null, null);
        }
        static DisplayRow split(final String text, final Runnable run, final String detail, final Runnable open) {
            return new DisplayRow(text, run, true, detail, open);
        }
    }

    private abstract static class RowsScreen extends ConfluxScreen {
        protected static final int ROW_HEIGHT = 22;
        protected static final int MARGIN = 8;
        protected static final int BOTTOM = 30;
        protected final Screen parent;
        protected final RowScrollPane pane = new RowScrollPane(ROW_HEIGHT);
        protected int rowX;
        protected int rowWidth;
        protected int rowsTop = 48;
        protected int contentHeight;
        protected List<DisplayRow> rows = List.of();

        RowsScreen(final String title, final Screen parent) {
            super(Component.literal(title));
            this.parent = parent;
        }

        @Override
        protected void init() {
            rowWidth = Math.min(560, width - MARGIN * 2 - 10);
            rowX = (width - rowWidth) / 2;
            rebuild();
        }

        protected abstract void rebuild();

        protected void addRows(final List<DisplayRow> nextRows) {
            rows = nextRows;
            contentHeight = rows.size() * ROW_HEIGHT;
            final int viewport = viewportHeight();
            pane.scrollOffset(Math.min(pane.scrollOffset(), Math.max(0, contentHeight - viewport)));
            final int first = pane.scrollOffset() / ROW_HEIGHT;
            final int last = Math.min(rows.size(), first + viewport / ROW_HEIGHT + 2);
            for (int index = first; index < last; index++) {
                final DisplayRow row = rows.get(index);
                final int y = rowsTop + index * ROW_HEIGHT - pane.scrollOffset();
                if (y < rowsTop || y + ROW_HEIGHT > height - BOTTOM) continue;
                final int detailWidth = row.detail() == null ? 0 : 78;
                final var main = Widgets.button(rowX, y,
                    rowWidth - detailWidth - (detailWidth == 0 ? 0 : 4), ROW_HEIGHT - 2,
                    Component.literal(row.label()), ignored -> row.action().run());
                if (!row.enabled()) main.active = false;
                addRenderableWidget(main);
                if (row.detail() != null) {
                    addRenderableWidget(Widgets.button(rowX + rowWidth - detailWidth, y,
                        detailWidth, ROW_HEIGHT - 2, Component.literal(row.detailLabel()),
                        ignored -> row.detail().run()));
                }
            }
        }

        protected void addFooter(final String label, final Runnable action) {
            addRenderableWidget(Widgets.button(rowX, height - BOTTOM + 4, 150, 20,
                Component.literal(label), ignored -> action.run()));
            addRenderableWidget(Widgets.button(width - rowX - 90, height - BOTTOM + 4, 90, 20,
                Component.literal("Done"), ignored -> onClose()));
        }

        protected int viewportHeight() {
            return Math.max(ROW_HEIGHT, height - BOTTOM - rowsTop);
        }

        @Override
        public void onClose() {
            requestClose(parent);
        }

        //#if MC>=260100
        @Override
        public boolean mouseScrolled(final double mouseX, final double mouseY,
                                     final double horizontalAmount, final double amount) {
            if (pane.consumesScroll(mouseX, mouseY, amount, rowX, rowWidth, rowsTop, height - BOTTOM)) {
                if (pane.scrollBy(amount, contentHeight, viewportHeight())) rebuild();
                return true;
            }
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, amount);
        }
        //#else
        //$$ @Override
        //$$ public boolean mouseScrolled(final double mouseX, final double mouseY, final double amount) {
        //$$     if (pane.consumesScroll(mouseX, mouseY, amount, rowX, rowWidth, rowsTop, height - BOTTOM)) {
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
            pane.drawScrollbar(draw, rowX + rowWidth + 4, rowsTop, contentHeight, viewportHeight(),
                0xFF3A3A3A, 0xFFFFFFFF);
        }
    }

    private static final class DataBlocksScreen extends RowsScreen {
        private final Set<String> selected = new LinkedHashSet<>();
        private String targetWorldId;

        DataBlocksScreen(final Screen parent, final String targetWorldId) {
            super("Data Blocks", parent);
            this.targetWorldId = targetWorldId;
            rowsTop = 76;
        }

        @Override
        protected void rebuild() {
            clearWidgets();
            addRenderableWidget(Widgets.button(rowX, 44, 240, 22,
                Component.literal("Target World: " + worldName(targetWorldId)), ignored -> cycleWorld()));
            addRenderableWidget(Widgets.button(rowX + 246, 44, rowWidth - 246, 22,
                Component.literal("Assign selected (" + selected.size() + ")"), ignored -> assignSelected()));
            final List<DisplayRow> next = new ArrayList<>();
            for (final WorldDataBlock block : manager().blocks()) {
                final String mark = selected.contains(block.id) ? "[x] " : "[ ] ";
                final String label = mark + shortId(block.id) + " | " + dimensionName(block)
                    + " | " + block.observations.size() + " observations | " + worldName(block.defaultGroupId)
                    + " | " + block.sourceServer + " | " + DATE.format(Instant.ofEpochMilli(block.createdAt));
                next.add(DisplayRow.split(label, () -> toggle(block.id), "Details", () ->
                    Minecraft.getInstance().gui.setScreen(WorldDataScreens.blockDetails(this, block.id))));
            }
            if (next.isEmpty()) next.add(DisplayRow.info("No data blocks have been collected yet."));
            addRows(next);
            addFooter("Select all", this::selectAll);
        }

        private void toggle(final String id) {
            if (!selected.add(id)) selected.remove(id);
            rebuild();
        }

        private void selectAll() {
            if (selected.size() == manager().blocks().size()) selected.clear();
            else manager().blocks().forEach(block -> selected.add(block.id));
            rebuild();
        }

        private void cycleWorld() {
            final List<String> ids = new ArrayList<>();
            ids.add(null);
            manager().worlds().forEach(world -> ids.add(world.id));
            targetWorldId = ids.get((ids.indexOf(targetWorldId) + 1) % ids.size());
            rebuild();
        }

        private void assignSelected() {
            for (final String id : selected) manager().assignBlock(id, targetWorldId);
            selected.clear();
            rebuild();
        }
    }

    private static final class StructuresScreen extends RowsScreen {
        private final String onlyBlockId;
        private final Set<String> selected = new LinkedHashSet<>();
        private String targetWorldId;
        private String typeFilter;

        StructuresScreen(final Screen parent, final String onlyBlockId) {
            super("Structures and Observations", parent);
            this.onlyBlockId = onlyBlockId;
            rowsTop = 76;
        }

        @Override
        protected void rebuild() {
            clearWidgets();
            final List<ObservationRef> observations = filtered();
            final List<String> types = observations.stream().map(ref -> ref.observation().type).distinct().toList();
            addRenderableWidget(Widgets.button(rowX, 44, 170, 22,
                Component.literal("Type: " + (typeFilter == null ? "All" : typeFilter)), ignored -> cycleType(types)));
            addRenderableWidget(Widgets.button(rowX + 176, 44, 180, 22,
                Component.literal("Target World: " + worldName(targetWorldId)), ignored -> cycleWorld()));
            addRenderableWidget(Widgets.button(rowX + 362, 44, rowWidth - 362, 22,
                Component.literal("Assign selected (" + selected.size() + ")"), ignored -> assignSelected()));
            final List<DisplayRow> next = new ArrayList<>();
            for (final ObservationRef ref : observations) {
                final StoredObservation observation = ref.observation();
                final String key = selectionKey(ref);
                final String worldId = observation.groupId == null ? ref.block().defaultGroupId : observation.groupId;
                final String label = (selected.contains(key) ? "[x] " : "[ ] ") + observation.type
                    + " | chunk " + observation.chunkX + ", " + observation.chunkZ
                    + " | " + worldName(worldId) + " | " + shortId(ref.block().id);
                next.add(DisplayRow.split(label, () -> toggle(key), "Block", () ->
                    Minecraft.getInstance().gui.setScreen(WorldDataScreens.blockDetails(this, ref.block().id))));
            }
            if (next.isEmpty()) next.add(DisplayRow.info("No captured structures match this view."));
            addRows(next);
            addFooter("Select all", this::selectAll);
        }

        private List<ObservationRef> filtered() {
            final List<ObservationRef> all = new ArrayList<>();
            for (final WorldDataBlock block : manager().blocks()) {
                if (onlyBlockId != null && !onlyBlockId.equals(block.id)) continue;
                for (final StoredObservation observation : block.observations) {
                    all.add(new ObservationRef(block, observation));
                }
            }
            if (typeFilter == null) return all;
            return all.stream().filter(ref -> typeFilter.equals(ref.observation().type)).toList();
        }

        private void cycleType(final List<String> types) {
            if (types.isEmpty()) return;
            final int index = typeFilter == null ? -1 : types.indexOf(typeFilter);
            typeFilter = index + 1 >= types.size() ? null : types.get(index + 1);
            pane.scrollOffset(0);
            rebuild();
        }

        private void cycleWorld() {
            final List<String> ids = new ArrayList<>();
            ids.add(null);
            manager().worlds().forEach(world -> ids.add(world.id));
            targetWorldId = ids.get((ids.indexOf(targetWorldId) + 1) % ids.size());
            rebuild();
        }

        private void toggle(final String key) {
            if (!selected.add(key)) selected.remove(key);
            rebuild();
        }

        private void selectAll() {
            final List<ObservationRef> visible = filtered();
            if (selected.size() >= visible.size() && visible.stream().allMatch(ref -> selected.contains(selectionKey(ref)))) {
                visible.forEach(ref -> selected.remove(selectionKey(ref)));
            } else {
                visible.forEach(ref -> selected.add(selectionKey(ref)));
            }
            rebuild();
        }

        private void assignSelected() {
            for (final ObservationRef ref : filtered()) {
                final StoredObservation observation = ref.observation();
                if (selected.contains(selectionKey(ref))) {
                    manager().assignObservation(ref.block().id, observation.id, targetWorldId);
                }
            }
            selected.clear();
            rebuild();
        }

        private static String selectionKey(final ObservationRef ref) {
            return ref.block().id + ":" + ref.observation().id;
        }
    }

    private static final class WorldDetailsScreen extends RowsScreen {
        private final String worldId;

        WorldDetailsScreen(final Screen parent, final String worldId) {
            super("World Details", parent);
            this.worldId = worldId;
        }

        @Override
        protected void rebuild() {
            clearWidgets();
            final WorldDataGroup world = manager().worlds().stream()
                .filter(item -> item.id.equals(worldId)).findFirst().orElse(null);
            if (world == null) {
                addRows(List.of(DisplayRow.info("This World is no longer available.")));
                addFooter("Back", this::onClose);
                return;
            }
            final List<DisplayRow> next = new ArrayList<>();
            next.add(DisplayRow.info("ID: " + world.id));
            if (world.migrationConflict != null) next.add(DisplayRow.info("Migration conflict: " + world.migrationConflict));
            next.add(DisplayRow.info("Dimension: "
                + (world.dimensionId == null ? "any compatible dimension" : world.dimensionId)));
            final List<WorldAnalysisContext> contexts = manager().contexts(worldId);
            final int observationCount = manager().observations(worldId).size();
            final double currentBits = contexts.stream()
                .mapToDouble(context -> context.storage.getBaseBits()).max().orElse(0.0D);
            final double requiredBits = contexts.stream()
                .mapToDouble(context -> context.storage.getWantedBits()).max().orElse(32.0D);
            next.add(DisplayRow.info("Data blocks: " + world.blockIds.size() + " | Observations: " + observationCount));
            next.add(DisplayRow.info(String.format(Locale.ROOT, "Seed progress: %.1f / %.1f base bits", currentBits, requiredBits)));
            next.add(DisplayRow.info("The target comes from Seedcracker DataStorage; later phases may need more data."));
            next.add(DisplayRow.action("Assign existing data blocks", () ->
                Minecraft.getInstance().gui.setScreen(dataBlocks(this, worldId))));
            next.add(DisplayRow.action("Manage structures and observations", () ->
                Minecraft.getInstance().gui.setScreen(structures(this, null))));
            next.add(DisplayRow.action("Rename World", () ->
                Minecraft.getInstance().gui.setScreen(renameWorld(this, worldId, world.name))));
            next.add(DisplayRow.action("Delete World", () -> {
                manager().deleteWorld(worldId);
                onClose();
            }));
            for (final String blockId : world.blockIds) {
                final WorldDataBlock block = manager().blocks().stream()
                    .filter(item -> item.id.equals(blockId)).findFirst().orElse(null);
                if (block != null) next.add(DisplayRow.split(shortId(block.id) + " | " + dimensionName(block)
                    + " | " + block.sourceServer, () -> {}, "Block", () ->
                    Minecraft.getInstance().gui.setScreen(WorldDataScreens.blockDetails(this, block.id))));
            }
            for (final WorldAnalysisContext context : contexts) {
                final String seeds = context.storage.getTimeMachine().worldSeeds.stream()
                    .limit(2).map(String::valueOf).toList().toString();
                next.add(DisplayRow.info("Seed context " + context.id + " | " + seeds));
            }
            addRows(next);
            addFooter("Back", this::onClose);
        }
    }

    private static final class WorldNameScreen extends ConfluxScreen {
        private final Screen parent;
        private final String worldId;
        private final String initialName;
        private EditBox nameBox;
        private String dimensionId;

        WorldNameScreen(final Screen parent, final String worldId, final String initialName) {
            super(Component.literal(worldId == null ? "Create World" : "Rename World"));
            this.parent = parent;
            this.worldId = worldId;
            this.initialName = initialName;
            if (worldId != null) {
                dimensionId = manager().worlds().stream().filter(world -> world.id.equals(worldId))
                    .map(world -> world.dimensionId).findFirst().orElse(null);
            }
        }

        @Override
        protected void init() {
            final int rowWidth = Math.min(420, width - 32);
            final int x = (width - rowWidth) / 2;
            final int y = Math.max(54, height / 2 - 60);
            nameBox = new EditBox(font, x, y, rowWidth, 22, Component.literal("World name"));
            nameBox.setMaxLength(80);
            Widgets.setText(nameBox, initialName);
            addRenderableWidget(nameBox);
            addRenderableWidget(Widgets.button(x, y + 30, rowWidth, 22,
                Component.literal("Dimension: " + dimensionName()), ignored -> cycleDimension()));
            addRenderableWidget(Widgets.button(x, y + 60, (rowWidth - 6) / 2, 22,
                Component.literal("Save"), ignored -> save()));
            addRenderableWidget(Widgets.button(x + (rowWidth + 6) / 2, y + 60, (rowWidth - 6) / 2, 22,
                Component.literal("Cancel"), ignored -> onClose()));
        }

        private void cycleDimension() {
            final List<String> dimensions = new ArrayList<>();
            dimensions.add(null);
            dimensions.add("minecraft:overworld");
            dimensions.add("minecraft:the_nether");
            dimensions.add("minecraft:the_end");
            dimensionId = dimensions.get((dimensions.indexOf(dimensionId) + 1) % dimensions.size());
            final String name = Widgets.text(nameBox);
            clearWidgets();
            init();
            Widgets.setText(nameBox, name);
            setFocused(nameBox);
        }

        private String dimensionName() {
            return dimensionId == null ? "Any compatible dimension" : dimensionId;
        }

        private void save() {
            try {
                if (worldId == null) manager().createWorld(Widgets.text(nameBox), dimensionId);
                else {
                    manager().renameWorld(worldId, Widgets.text(nameBox));
                    manager().setWorldDimension(worldId, dimensionId);
                }
                onClose();
            } catch (final IllegalArgumentException ignored) {
                nameBox.setSuggestion("Enter a unique World name");
            }
        }

        @Override
        protected void renderContents(final GuiDraw draw, final int mouseX, final int mouseY, final float tickDelta) {
            draw.renderBackground(this, mouseX, mouseY, tickDelta);
            final String title = getTitle().getString();
            draw.drawTextWithShadow(font, title, width / 2f - font.width(title) / 2f, 8, 0xFFFFFFFF);
        }

        @Override
        public void onClose() {
            requestClose(parent);
        }
    }

    private static String shortId(final String id) {
        return id.substring(0, Math.min(8, id.length()));
    }

    private record ObservationRef(WorldDataBlock block, StoredObservation observation) {}
}
