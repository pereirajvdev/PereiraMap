package cn.net.rms.confluxmap.compat;

//#if MC>=12111
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
//#endif
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;

/** Server-safe access seams for player/command methods whose signatures changed after 1.17.1. */
public final class ServerAccess {
    private ServerAccess() {
    }

    public static String playerName(final ServerPlayer player) {
        //#if MC>=12003
        return player.getName().getString();
        //#else
        //$$ return player.getEntityName();
        //#endif
    }

    public static void sendSystemMessage(final ServerPlayer player, final Component message) {
        //#if MC>=260100
        player.sendSystemMessage(message);
        //#else
        //$$ player.sendMessage(message, false);
        //#endif
    }

    public static void sendFeedback(
        final CommandSourceStack source,
        final Component message,
        final boolean broadcastToOps
    ) {
        //#if MC>=12000
        source.sendSuccess(() -> message, broadcastToOps);
        //#else
        //$$ source.sendFeedback(message, broadcastToOps);
        //#endif
    }

    public static boolean hasPermission(final CommandSourceStack source, final int level) {
        //#if MC>=12111
        return source.permissions().hasPermission(
            new Permission.HasCommandLevel(PermissionLevel.byId(level))
        );
        //#else
        //$$ return source.hasPermissionLevel(level);
        //#endif
    }

    public static boolean hasPermission(final ServerPlayer player, final int level) {
        //#if MC>=12111
        return player.permissions().hasPermission(
            new Permission.HasCommandLevel(PermissionLevel.byId(level))
        );
        //#else
        //$$ return player.hasPermissionLevel(level);
        //#endif
    }
}
