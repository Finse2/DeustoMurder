package activation.Screen.Lobby;

import Networking.packets.LobbyPortraitPacket;
import Networking.packets.LobbyStatePacket;
import Networking.packets.LobbyReturnPacket;
import javax.swing.SwingUtilities;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** The connection listener writes snapshots. Swing observes a stable, immutable list. */
public final class LobbyRoster {
    public record Entry(int playerID, String name, String computerName, UUID profileId,
                        int slot, int character, boolean host, boolean initiallyPresent, BufferedImage picture) {}

    private final Map<Integer, Entry> players = new HashMap<>();
    private final Map<Integer, int[]> portraits = new HashMap<>();
    private List<Entry> snapshot = List.of();
    private long revision = -1;
    private boolean disconnected;
    private boolean matchStarted;
    private int returnedPlayers;
    private int expectedReturnPlayers;
    private Runnable onChanged;
    private boolean notificationPending;
    private Consumer<int[]> portraitSender;
    private CompletableFuture<Void> lastUpload = CompletableFuture.completedFuture(null);

    public synchronized void apply(LobbyStatePacket state, int localID) {
        if (disconnected || state.revision() <= revision) return;
        boolean first = revision < 0;
        Map<Integer, Entry> updated = new HashMap<>();
        for (LobbyStatePacket.Member member : state.members()) {
            // A pre-casting server can still report its fifth and sixth physical slots.
            if (member.slot() >= LobbyStatePacket.CAPACITY) continue;
            int id = member.playerID();
            Entry previous = players.get(id);
            int[] pixels = member.portrait();
            BufferedImage picture;
            if (previous != null && Arrays.equals(portraits.get(id), pixels)) {
                picture = previous.picture();
            } else {
                picture = decodePortrait(pixels);
            }
            boolean present = previous != null ? previous.initiallyPresent() : first && id != localID;
            updated.put(id, new Entry(id, member.name(), member.computerName(), member.profileId(),
                    member.slot(), member.character(), member.host(), present, picture));
            if (pixels != null) portraits.put(id, pixels);
            else portraits.remove(id);
        }
        portraits.keySet().retainAll(updated.keySet());
        players.clear();
        players.putAll(updated);
        revision = state.revision();
        publish();
    }

    /** Compatibility for local mocks and servers predating authoritative lobby snapshots. */
    public synchronized void upsert(int playerID, String name, String computerName) {
        if (disconnected || revision >= 0) return;
        Entry previous = players.get(playerID);
        boolean[] occupied = new boolean[LobbyStatePacket.CAPACITY];
        for (Entry entry : players.values()) occupied[entry.slot()] = true;
        int slot = previous == null ? 0 : previous.slot();
        if (previous == null) {
            while (slot < occupied.length && occupied[slot]) slot++;
            if (slot == occupied.length) return;
        }
        players.put(playerID, new Entry(playerID, name, computerName, null, slot, slot,
                false, false, null));
        publish();
    }

    public synchronized void disconnect() {
        disconnected = true;
        portraitSender = null;
        players.clear();
        portraits.clear();
        publish();
    }

    public synchronized void markMatchStarted() {
        if (disconnected || matchStarted) return;
        matchStarted = true;
        returnedPlayers = 0;
        expectedReturnPlayers = 0;
        notifyChanged();
    }

    /** Called only for a server acknowledgement of the current completed match. */
    public synchronized void applyLobbyReturn(LobbyReturnPacket packet) {
        if (disconnected || packet == null
                || (!packet.isConfirmed() && !packet.isStatus())) return;
        if (packet.isConfirmed()) matchStarted = false;
        returnedPlayers = packet.getReturnedPlayers();
        expectedReturnPlayers = packet.getExpectedPlayers();
        notifyChanged();
    }

    public synchronized boolean isWaitingForReturns() {
        return returnedPlayers < expectedReturnPlayers;
    }

    public synchronized int getReturnedPlayers() { return returnedPlayers; }
    public synchronized int getExpectedReturnPlayers() { return expectedReturnPlayers; }

    public synchronized boolean isMatchStarted() { return matchStarted; }
    public synchronized boolean isDisconnected() { return disconnected; }
    public synchronized List<Entry> snapshot() { return snapshot; }

    public synchronized void setOnChanged(Runnable callback) {
        onChanged = callback;
        notifyChanged();
    }

    private void publish() {
        snapshot = players.values().stream().sorted(Comparator.comparingInt(Entry::playerID)).toList();
        notifyChanged();
    }

    private void notifyChanged() {
        if (onChanged == null || notificationPending) return;
        notificationPending = true;
        SwingUtilities.invokeLater(() -> {
            Runnable callback;
            synchronized (this) {
                notificationPending = false;
                callback = onChanged;
            }
            if (callback != null) callback.run();
        });
    }

    public synchronized void setPortraitSender(Consumer<int[]> sender) {
        if (!disconnected) portraitSender = sender;
    }

    /** Preserve the order of saves even when a previous socket write is still pending. */
    public synchronized void updateLocalPicture(BufferedImage image) {
        Consumer<int[]> sender = portraitSender;
        if (sender == null) return;
        lastUpload = lastUpload.handleAsync((ignored, failure) -> {
            synchronized (this) {
                if (portraitSender != sender) return null;
            }
            try {
                sender.accept(portraitPixels(image));
            } catch (IllegalStateException disconnectedWhileSaving) {
                // The saved local profile remains available on the next join.
            }
            return null;
        });
    }

    public static int[] portraitPixels(BufferedImage source) {
        if (source == null) return null;
        int side = LobbyPortraitPacket.SIDE;
        int crop = Math.min(source.getWidth(), source.getHeight());
        int x = (source.getWidth() - crop) / 2;
        int y = (source.getHeight() - crop) / 2;
        BufferedImage thumb = new BufferedImage(side, side, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = thumb.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(source, 0, 0, side, side, x, y, x + crop, y + crop, null);
        g.dispose();
        return thumb.getRGB(0, 0, side, side, null, 0, side);
    }

    private static BufferedImage decodePortrait(int[] pixels) {
        if (pixels == null) return null;
        int side = LobbyPortraitPacket.SIDE;
        BufferedImage result = new BufferedImage(side, side, BufferedImage.TYPE_INT_RGB);
        result.setRGB(0, 0, side, side, pixels, 0, side);
        return result;
    }
}
