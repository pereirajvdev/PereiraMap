package cn.net.rms.confluxmap.mc.navigation;

import cn.net.rms.confluxmap.core.model.DimensionId;
import cn.net.rms.confluxmap.core.navigation.PortalTraversal.Interior;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Inspect only portal blocks touching the player. Independent of the map's portal scanner. */
public final class PortalContact {
    private PortalContact() {
    }

    /**
     * When the clicked column sits on or directly above a loaded Nether portal, returns the lowest
     * interior portal block Y so map-created portal nodes align with {@link PortalContact#find}.
     */
    public static Integer findPortalBaseY(
        final ClientLevel world, final int x, final int approxY, final int z
    ) {
        if (world == null || !world.hasChunk(x >> 4, z >> 4)) {
            return null;
        }
        final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        Integer foundY = null;
        int bestDist = Integer.MAX_VALUE;
        for (int y = approxY - 6; y <= approxY + 2; y++) {
            if (portal(world, pos, x, y, z)) {
                final int dist = Math.abs(y - approxY);
                if (dist < bestDist) {
                    bestDist = dist;
                    foundY = y;
                }
            }
        }
        if (foundY == null) {
            return null;
        }
        final var state = world.getBlockState(pos.set(x, foundY, z));
        final Direction.Axis axis = state.getValue(BlockStateProperties.HORIZONTAL_AXIS);
        int bottom = foundY;
        while (foundY - bottom < 21 && portal(world, pos, x, bottom - 1, z, axis)) {
            bottom--;
        }
        return bottom;
    }

    static Interior find(final Minecraft client, final DimensionId dimension) {
        final var box = client.player.getBoundingBox();
        final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = (int) Math.floor(box.minY); y < box.maxY; y++) {
            for (int x = (int) Math.floor(box.minX); x < box.maxX; x++) {
                for (int z = (int) Math.floor(box.minZ); z < box.maxZ; z++) {
                    if (portal(client.level, pos, x, y, z)) {
                        return bounds(client.level, dimension, pos, x, y, z);
                    }
                }
            }
        }
        return null;
    }

    private static Interior bounds(final ClientLevel world, final DimensionId dimension,
                                   final BlockPos.MutableBlockPos pos, final int x, final int y, final int z) {
        int left = x, right = x, bottom = y, top = y, front = z, back = z;
        final var state = world.getBlockState(pos.set(x, y, z));
        if (!state.hasProperty(BlockStateProperties.HORIZONTAL_AXIS)) {
            return null;
        }
        final Direction.Axis axis = state.getValue(BlockStateProperties.HORIZONTAL_AXIS);
        // Vanilla Nether portals use HORIZONTAL_AXIS: Axis.X spans X and Y (fixed Z),
        // while Axis.Z spans Z and Y (fixed X). Require matching axis to isolate adjacent portals.
        while (y - bottom < 21 && portal(world, pos, x, bottom - 1, z, axis)) bottom--;
        while (top - y < 21 && portal(world, pos, x, top + 1, z, axis)) top++;
        if (axis == Direction.Axis.X) {
            while (x - left < 21 && portal(world, pos, left - 1, y, z, axis)) left--;
            while (right - x < 21 && portal(world, pos, right + 1, y, z, axis)) right++;
        } else {
            while (z - front < 21 && portal(world, pos, x, y, front - 1, axis)) front--;
            while (back - z < 21 && portal(world, pos, x, y, back + 1, axis)) back++;
        }
        return new Interior(dimension, left, bottom, front, right, top, back, axis == Direction.Axis.X);
    }

    private static boolean portal(final ClientLevel world, final BlockPos.MutableBlockPos pos,
                                  final int x, final int y, final int z) {
        final var state = world.getBlockState(pos.set(x, y, z));
        return state.is(Blocks.NETHER_PORTAL) && state.hasProperty(BlockStateProperties.HORIZONTAL_AXIS);
    }

    private static boolean portal(final ClientLevel world, final BlockPos.MutableBlockPos pos,
                                  final int x, final int y, final int z, final Direction.Axis axis) {
        final var state = world.getBlockState(pos.set(x, y, z));
        return state.is(Blocks.NETHER_PORTAL)
            && state.hasProperty(BlockStateProperties.HORIZONTAL_AXIS)
            && state.getValue(BlockStateProperties.HORIZONTAL_AXIS) == axis;
    }
}
