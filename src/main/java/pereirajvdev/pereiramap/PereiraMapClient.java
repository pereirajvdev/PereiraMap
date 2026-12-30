package pereirajvdev.pereiramap;

import cn.net.rms.confluxmap.ConfluxMapClient;
import cn.net.rms.confluxmap.api.ConfluxMapApi;
import cn.net.rms.confluxmap.api.MarkerApi.ApiMarker;
import kaptainwutax.seedcrackerX.SeedCracker;
import net.fabricmc.api.ClientModInitializer;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;

/** Starts the integrated map client and connects Seedcracker observations to its marker pipeline. */
public final class PereiraMapClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        new ConfluxMapClient().onInitializeClient();
        ConfluxMapApi.instance().ifPresent(api -> api.markers().registerProvider("pereiramap", PereiraMapClient::markers));
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
            dispatcher.register(literal("pereiramap")
                .then(literal("groups").executes(context -> {
                    Minecraft.getInstance().gui.setScreen(
                        kaptainwutax.seedcrackerX.config.WorldDataScreens.root(Minecraft.getInstance().gui.screen())
                    );
                    return 1;
                }))));
    }

    private static java.util.Collection<ApiMarker> markers() {
        var manager = SeedCracker.get().getWorldDataManager();
        String groupId = manager.getActiveGroupId();
        if (groupId == null) return java.util.List.of();
        return manager.getObservationsForGroup(groupId).stream()
            .filter(observation -> "feature".equals(observation.kind))
            .filter(observation -> kaptainwutax.seedcrackerX.Features.STRUCTURE_TYPES.stream()
                .anyMatch(structure -> structure.getClass().getSimpleName().equals(observation.type)))
            .map(observation -> new ApiMarker(
                observation.id,
                observation.dimensionId,
                ((double) observation.chunkX * 16.0) + 8.0,
                64.0,
                ((double) observation.chunkZ * 16.0) + 8.0,
                observation.type,
                0xFFE5B84B,
                "",
                true,
                true,
                100
            ))
            .toList();
    }
}
