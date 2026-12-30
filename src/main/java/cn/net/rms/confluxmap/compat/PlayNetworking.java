package cn.net.rms.confluxmap.compat;

import io.netty.buffer.Unpooled;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
//#if MC>=12005
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//#endif
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.Identifier;

/** Preserves raw custom-channel bytes across Fabric's 1.20.5 CustomPayload API rewrite. */
public final class PlayNetworking {
    private PlayNetworking() {
    }

    @FunctionalInterface
    public interface ClientReceiver {
        void receive(Minecraft client, ClientPacketListener handler, byte[] payload);
    }

    @FunctionalInterface
    public interface ServerReceiver {
        void receive(MinecraftServer server, ServerPlayer player, byte[] payload);
    }

    public static void registerClient(final Identifier id, final ClientReceiver receiver) {
        //#if MC>=12005
        final Channel channel = channel(id);
        ClientPlayNetworking.registerGlobalReceiver(channel.type, (payload, context) ->
            receiver.receive(context.client(), context.player().connection, payload.bytes)
        );
        //#else
        //$$ ClientPlayNetworking.registerGlobalReceiver(id, (client, handler, buf, sender) ->
        //$$     receiver.receive(client, handler, readRemaining(buf))
        //$$ );
        //#endif
    }

    public static void registerServer(final Identifier id, final ServerReceiver receiver) {
        //#if MC>=12005
        final Channel channel = channel(id);
        ServerPlayNetworking.registerGlobalReceiver(channel.type, (payload, context) ->
            receiver.receive(context.server(), context.player(), payload.bytes)
        );
        //#else
        //$$ ServerPlayNetworking.registerGlobalReceiver(id, (server, player, handler, buf, sender) ->
        //$$     receiver.receive(server, player, readRemaining(buf))
        //$$ );
        //#endif
    }

    public static void sendClient(final Identifier id, final byte[] payload) {
        //#if MC>=12005
        ClientPlayNetworking.send(new RawPayload(channel(id), payload));
        //#else
        //$$ ClientPlayNetworking.send(id, new PacketByteBuf(Unpooled.wrappedBuffer(payload)));
        //#endif
    }

    public static boolean canSendServer(final ServerPlayer player, final Identifier id) {
        //#if MC>=12005
        return ServerPlayNetworking.canSend(player, channel(id).type);
        //#else
        //$$ return ServerPlayNetworking.canSend(player, id);
        //#endif
    }

    public static void sendServer(
        final ServerPlayer player,
        final Identifier id,
        final byte[] payload
    ) {
        //#if MC>=12005
        ServerPlayNetworking.send(player, new RawPayload(channel(id), payload));
        //#else
        //$$ ServerPlayNetworking.send(player, id, new PacketByteBuf(Unpooled.wrappedBuffer(payload)));
        //#endif
    }

    private static byte[] readRemaining(final FriendlyByteBuf buf) {
        final byte[] payload = new byte[buf.readableBytes()];
        buf.readBytes(payload);
        return payload;
    }

    //#if MC>=12005
    private static final Map<Identifier, Channel> CHANNELS = new ConcurrentHashMap<>();

    private static Channel channel(final Identifier id) {
        return CHANNELS.computeIfAbsent(id, Channel::new);
    }

    private static final class Channel {
        private final CustomPacketPayload.Type<RawPayload> type;
        private final StreamCodec<RegistryFriendlyByteBuf, RawPayload> codec;

        private Channel(final Identifier id) {
            type = new CustomPacketPayload.Type<>(id);
            codec = CustomPacketPayload.codec(
                (payload, buf) -> buf.writeBytes(payload.bytes),
                buf -> {
                    final byte[] bytes = new byte[buf.readableBytes()];
                    buf.readBytes(bytes);
                    return new RawPayload(this, bytes);
                }
            );
    //#if MC>=260100
            PayloadTypeRegistry.serverboundPlay().register(type, codec);
            PayloadTypeRegistry.clientboundPlay().register(type, codec);
    //#else
    //$$         PayloadTypeRegistry.playC2S().register(type, codec);
    //$$         PayloadTypeRegistry.playS2C().register(type, codec);
    //#endif
        }
    }

    private static final class RawPayload implements CustomPacketPayload {
        private final Channel channel;
        private final byte[] bytes;

        private RawPayload(final Channel channel, final byte[] bytes) {
            this.channel = channel;
            this.bytes = bytes;
        }

        @Override
        public Type<RawPayload> type() {
            return channel.type;
        }
    }
    //#endif
}
