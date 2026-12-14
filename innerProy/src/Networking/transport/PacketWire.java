package Networking.transport;

import Networking.common.*;
import Networking.match.NetworkAchievementResult;
import Networking.match.NetworkMatchResult;
import Networking.match.NetworkPlayerResult;
import Networking.packets.*;

import java.io.*;
import java.net.Socket;
import java.util.*;
import java.util.concurrent.*;

/** One bounded serialization stream per message. A connection has one reader and one writer. */
public final class PacketWire implements PacketWriter.Sink {
    public enum Receiver { SERVER, PLAYER, SPECTATOR }
    private static final int MAGIC = 0x444D0002; // DM, protocol 2
    private static final int MAX_BYTES = 128 * 1024;
    private static final int PIXELS = LobbyPortraitPacket.SIDE * LobbyPortraitPacket.SIDE;
    private static final Set<Class<?>> COMMON = Set.of(
            Packet.class, PacketType.class, Enum.class, String.class, UUID.class,
            ChatChannel.class, GameActionType.class, LobbyReturnPacket.Phase.class,
            int[].class, Number.class, Integer.class, Long.class);
    private static final Set<Class<?>> CLIENT_REQUESTS = Set.of(
            JoinPacket.class, GameStartPacket.class, GameOverPacket.class, GameActionPacket.class,
            PlayerMovePacket.class, CardShowPacket.class, LobbyPortraitPacket.class, LobbyReturnPacket.class,
            ChatMessagePacket.class, PingPacket.class, SpectatorRequestPacket.class, ReadyPacket.class);
    private static final Set<Class<?>> PLAYER_RESPONSES = Set.of(
            JoinAcceptedPacket.class, PlayerJoinedPacket.class, LobbyStatePacket.class,
            GameStartPacket.class, GameOverPacket.class, GameActionPacket.class,
            PlayerMovePacket.class, CardShowPacket.class, LobbyReturnPacket.class,
            ChatMessagePacket.class, PingPacket.class);
    private static final Set<Class<?>> RESULT_DATA = Set.of(
            LobbyStatePacket.Member.class, GameStartPacket.CardData.class, NetworkPlayerResult.class,
            NetworkPlayerResult.Result.class, NetworkMatchResult.class, NetworkAchievementResult.class,
            Set.of().getClass(), Set.of(1).getClass(), Map.of().getClass(), Map.of(1,1).getClass());
    private static final Set<Class<?>> SPECTATOR_DATA = Set.of(
            SpectatorSnapshotPacket.class, Packet.class, PacketType.class, Enum.class, String.class,
            int[].class, boolean[].class, String[].class);

    private static final ScheduledThreadPoolExecutor DEADLINES = new ScheduledThreadPoolExecutor(
            1, Thread.ofPlatform().daemon().name("network-deadlines").factory());
    static { DEADLINES.setRemoveOnCancelPolicy(true); }

    private final Socket socket;
    private final Receiver receiver;
    private final DataInputStream input;
    private final DataOutputStream output;

    public PacketWire(Socket socket, Receiver receiver, int handshakeMillis) throws IOException {
        this.socket = socket;
        this.receiver = receiver;
        socket.setTcpNoDelay(true);
        input = new DataInputStream(socket.getInputStream());
        output = new DataOutputStream(socket.getOutputStream());
        ScheduledFuture<?> deadline = deadline(handshakeMillis);
        try {
            output.writeInt(MAGIC);
            output.flush();
            if (input.readInt() != MAGIC) throw new IOException("Incompatible game version. Update all players.");
        } finally {
            deadline.cancel(false);
        }
    }

    // A socket read timeout alone cannot bound partial frames or a stalled write.
    private ScheduledFuture<?> deadline(int millis) {
        return DEADLINES.schedule(this::close, millis, TimeUnit.MILLISECONDS);
    }

    public void close() {
        try { socket.close(); } catch (IOException ignored) { }
    }

    private static Class<? extends Packet> packetClass(PacketType type) {
        return switch (type) {
            case JOIN -> JoinPacket.class;
            case JOIN_ACCEPTED -> JoinAcceptedPacket.class;
            case PLAYER_JOINED -> PlayerJoinedPacket.class;
            case GAME_START -> GameStartPacket.class;
            case PLAYER_MOVE -> PlayerMovePacket.class;
            case CARD_SHOW -> CardShowPacket.class;
            case GAME_OVER -> GameOverPacket.class;
            case CHAT_MESSAGE -> ChatMessagePacket.class;
            case LOBBY_STATE -> LobbyStatePacket.class;
            case LOBBY_PORTRAIT -> LobbyPortraitPacket.class;
            case GAME_ACTION -> GameActionPacket.class;
            case LOBBY_RETURN -> LobbyReturnPacket.class;
            case PING -> PingPacket.class;
            case SPECTATOR_REQUEST -> SpectatorRequestPacket.class;
            case READY -> ReadyPacket.class;
            case SPECTATOR_SNAPSHOT -> SpectatorSnapshotPacket.class;
        };
    }

    public Packet read(int timeoutMillis) throws IOException {
        ScheduledFuture<?> deadline = deadline(timeoutMillis);
        byte[] frame;
        try {
            int length = input.readInt();
            if (length <= 0 || length > MAX_BYTES) throw new IOException("Invalid packet size");
            frame = new byte[length];
            input.readFully(frame);
        } finally {
            deadline.cancel(false);
        }
        try (ObjectInputStream stream = new ObjectInputStream(new ByteArrayInputStream(frame))) {
            stream.setObjectInputFilter(info -> filter(receiver, info));
            Object value = stream.readObject();
            if (!(value instanceof Packet packet) || packet.getPacketType() == null
                    || packetClass(packet.getPacketType()) != packet.getClass())
                throw new IOException("Invalid packet");
            return packet;
        } catch (ClassNotFoundException | RuntimeException e) {
            throw new IOException("Invalid packet data", e);
        }
    }

    public void write(Packet packet) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream stream = new ObjectOutputStream(bytes)) {
            stream.writeObject(packet);
        }
        if (bytes.size() > MAX_BYTES) throw new IOException("Outgoing packet too large");
        ScheduledFuture<?> deadline = deadline(15_000);
        try {
            output.writeInt(bytes.size());
            bytes.writeTo(output);
            output.flush();
        } finally {
            deadline.cancel(false);
        }
    }

    static ObjectInputFilter.Status filter(Receiver receiver, ObjectInputFilter.FilterInfo info) {
        Class<?> type = info.serialClass();
        long limit = receiver == Receiver.SPECTATOR ? 32 : type == int[].class ? PIXELS : 128;
        if (info.depth() > 14 || info.references() > 1024 || info.arrayLength() > limit
                || info.streamBytes() > MAX_BYTES) return ObjectInputFilter.Status.REJECTED;
        if (type == null) return ObjectInputFilter.Status.UNDECIDED;
        boolean allowed;
        if (receiver == Receiver.SPECTATOR) {
            allowed = SPECTATOR_DATA.contains(type);
        } else {
            // CollSer is the JDK serialization proxy for List/Set/Map.copyOf.
            allowed = COMMON.contains(type) || type == Object[].class
                    || type.getName().equals("java.util.CollSer")
                    || type == List.of().getClass() || type == List.of(1).getClass()
                    || (receiver == Receiver.SERVER ? CLIENT_REQUESTS.contains(type)
                    : PLAYER_RESPONSES.contains(type) || RESULT_DATA.contains(type));
        }
        return allowed ? ObjectInputFilter.Status.ALLOWED : ObjectInputFilter.Status.REJECTED;
    }
}
