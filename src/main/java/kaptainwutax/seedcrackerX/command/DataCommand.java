package kaptainwutax.seedcrackerX.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.seedfinding.mcfeature.structure.RegionStructure;
import kaptainwutax.seedcrackerX.SeedCracker;
import kaptainwutax.seedcrackerX.config.StructureSave;
import kaptainwutax.seedcrackerX.cracker.DataAddedEvent;
import kaptainwutax.seedcrackerX.cracker.storage.DataStorage;
import kaptainwutax.seedcrackerX.cracker.storage.WorldDataGroup;
import kaptainwutax.seedcrackerX.util.Log;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.locale.Language;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.*;

public class DataCommand extends ClientCommand {

    @Override
    public String getName() {
        return "data";
    }

    @Override
    public void build(LiteralArgumentBuilder<FabricClientCommandSource> builder) {
        builder.then(literal("clear")
                .then(argument("world", StringArgumentType.greedyString()).executes(this::clearWorld))
        );

        builder.then(literal("bits")
                .executes(this::printBits)
        );

        builder.then(literal("restore")
                .executes(this::restoreData)
        );
    }

    private int clearWorld(CommandContext<FabricClientCommandSource> context) {
        String requestedWorld = StringArgumentType.getString(context, "world").trim();
        WorldDataGroup world = SeedCracker.get().getWorldDataManager().getGroups().stream()
                .filter(group -> group.id.equals(requestedWorld))
                .findFirst()
                .orElseGet(() -> SeedCracker.get().getWorldDataManager().getGroups().stream()
                        .filter(group -> group.name.equalsIgnoreCase(requestedWorld))
                        .findFirst().orElse(null));
        if (world == null) {
            sendFeedback("Unknown World: " + requestedWorld, ChatFormatting.RED);
            return 0;
        }

        int clearedStructures = SeedCracker.get().getWorldDataManager().clearWorldData(world.id);
        sendFeedback(Language.getInstance().getOrDefault("data.clearWorldData")
                .formatted(clearedStructures, world.name), ChatFormatting.GREEN);
        return 0;
    }

    private int printBits(CommandContext<FabricClientCommandSource> context) {
        DataStorage s = SeedCracker.get().getDataStorage();
        String message = Language.getInstance().getOrDefault("data.collectedBits").formatted((int) s.getBaseBits(), (int) s.getWantedBits());
        String message2 = Language.getInstance().getOrDefault("data.collectedLiftingBits").formatted((int) s.getLiftingBits(), 40);
        sendFeedback(message, ChatFormatting.GREEN);
        sendFeedback(message2, ChatFormatting.GREEN);
        return 0;
    }

    private int restoreData(CommandContext<FabricClientCommandSource> context) {
        var preloaded = StructureSave.loadStructures();
        if (!preloaded.isEmpty()) {
            for (RegionStructure.Data<?> data : preloaded) {
                SeedCracker.get().getDataStorage().addBaseData(data, DataAddedEvent.POKE_LIFTING);
            }
            Log.warn("data.restoreStructures",preloaded.size());
        } else {
            Log.warn("data.restoreFailed");
        }
        return 0;
    }

}

