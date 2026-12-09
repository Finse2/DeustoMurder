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
    private volatile boolean allowSpectators;
    private volatile int requestedBots;
    private volatile String botDifficulty = "DETECTIVE";
    public int requestedBots() { return requestedBots; }
    public String botDifficulty() { return botDifficulty; }
    public void configureBots(int count, String difficulty) {
        requestedBots = Math.max(0, Math.min(3, count));
        botDifficulty = java.util.Objects.requireNonNull(difficulty);
    }
    public boolean allowsSpectators() { return allowSpectators; }
    public void setAllowSpectators(boolean allowed) { allowSpectators = allowed; }
    /**
     * Represents the data record for entry.
     * @param playerID player ID (<code>int</code>)
     * @param name name (<code>String</code>)
     * @param computerName computer name (<code>String</code>)
     * @param profileId profile ID (<code>UUID</code>)
     * @param slot slot (<code>int</code>)
     * @param character character (<code>int</code>)
     * @param host host (<code>boolean</code>)
     * @param initiallyPresent initially present (<code>boolean</code>)
     * @param picture picture (<code>BufferedImage</code>)
     */
    public record Entry(int playerID, String name, String computerName, UUID profileId,
                        int slot, int character, boolean host, boolean initiallyPresent, BufferedImage picture) {}

    /** Players stored as <code>Map&lt;Integer, Entry&gt;</code>. */
    private final Map<Integer, Entry> players = new HashMap<>();
    /** Portraits stored as <code>Map&lt;Integer, int[]&gt;</code>. */
    private final Map<Integer, int[]> portraits = new HashMap<>();
    /** Snapshot stored as <code>List&lt;Entry&gt;</code>. */
    private List<Entry> snapshot = List.of();
    /** Revision stored as <code>long</code>. */
    private long revision = -1;
    /** Disconnected stored as <code>boolean</code>. */
    private boolean disconnected;
    /** Match started stored as <code>boolean</code>. */
    private boolean matchStarted;
    /** Returned players stored as <code>int</code>. */
    private int returnedPlayers;
    /** Expected return players stored as <code>int</code>. */
    private int expectedReturnPlayers;
    /** On changed stored as <code>Runnable</code>. */
    private Runnable onChanged;
    /** Notification pending stored as <code>boolean</code>. */
    private boolean notificationPending;
    /** Portrait sender stored as <code>Consumer&lt;int[]&gt;</code>. */
    private Consumer<int[]> portraitSender;
    /** Last upload stored as <code>CompletableFuture&lt;Void&gt;</code>. */
    private CompletableFuture<Void> lastUpload = CompletableFuture.completedFuture(null);

    /**
     * Applies the value or state handled by this method.
     * Execution is synchronized on the method's monitor.
     *
     * @param state state (<code>LobbyStatePacket</code>)
     * @param localID local ID (<code>int</code>)
     */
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

    /**
     * Disconnects the value or state handled by this method.
     * Execution is synchronized on the method's monitor.
     */
    public synchronized void disconnect() {
        disconnected = true;
        portraitSender = null;
        players.clear();
        portraits.clear();
        publish();
    }
    /**
     * Performs the mark match started operation.
     * Execution is synchronized on the method's monitor.
     */
    public synchronized void markMatchStarted() {
        if (disconnected || matchStarted) return;
        matchStarted = true;
        returnedPlayers = 0;
        expectedReturnPlayers = 0;
        notifyChanged();
    }
    /** Called only for a server acknowledgement of the current completed match. */
    public synchronized void applyLobbyReturn(LobbyReturnPacket packet) {
        if (disconnected || packet == null || (!packet.isConfirmed() && !packet.isStatus())) return;
        if (packet.isConfirmed()) matchStarted = false;
        returnedPlayers = packet.getReturnedPlayers();
        expectedReturnPlayers = packet.getExpectedPlayers();
        notifyChanged();
    }

    /**
     * Reports whether waiting for returns applies.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether waiting for returns applies
     */
    public synchronized boolean isWaitingForReturns() {
        return returnedPlayers < expectedReturnPlayers;
    }
    /**
     * Returns the returned players.
     * Reads <code>returnedPlayers</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the returned players
     */
    public synchronized int getReturnedPlayers() { return returnedPlayers; }
    /**
     * Returns the expected return players.
     * Reads <code>expectedReturnPlayers</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the expected return players
     */
    public synchronized int getExpectedReturnPlayers() { return expectedReturnPlayers; }
    /**
     * Reports whether match started applies.
     * Reads <code>matchStarted</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether match started applies
     */
    public synchronized boolean isMatchStarted() { return matchStarted; }
    /**
     * Reports whether disconnected applies.
     * Reads <code>disconnected</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether disconnected applies
     */
    public synchronized boolean isDisconnected() { return disconnected; }
    /**
     * Returns the result of the snapshot operation.
     * Reads <code>snapshot</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the resulting <code>List&lt;Entry&gt;</code> value
     */
    public synchronized List<Entry> snapshot() { return snapshot; }
    /**
     * Sets the on changed.
     * Execution is synchronized on the method's monitor.
     *
     * @param callback callback (<code>Runnable</code>)
     */
    public synchronized void setOnChanged(Runnable callback) {
        onChanged = callback;
        notifyChanged();
    }

    /**
     * Performs the publish operation.
     */
    private void publish() {
        snapshot = players.values().stream().sorted(Comparator.comparingInt(Entry::playerID)).toList();
        notifyChanged();
    }
    /**
     * Notifies the changed.
     */
    private void notifyChanged() {
        if (onChanged == null || notificationPending) return;
        notificationPending = true;
        SwingUtilities.invokeLater(() -> {Runnable callback;
            synchronized (this) {
                notificationPending = false;
                callback = onChanged;}
            if (callback != null) callback.run();
        });
    }

    /**
     * Sets the portrait sender.
     * Execution is synchronized on the method's monitor.
     *
     * @param sender sender (<code>Consumer&lt;int[]&gt;</code>)
     */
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

    /**
     * Returns the result of the portrait pixels operation.
     *
     * @param source source (<code>BufferedImage</code>)
     * @return the resulting <code>int[]</code> value
     */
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

    /**
     * Returns the result of the decode portrait operation.
     *
     * @param pixels pixels (<code>int[]</code>)
     * @return the resulting <code>BufferedImage</code> value
     */
    private static BufferedImage decodePortrait(int[] pixels) {
        if (pixels == null) return null;
        int side = LobbyPortraitPacket.SIDE;
        BufferedImage result = new BufferedImage(side, side, BufferedImage.TYPE_INT_RGB);
        result.setRGB(0, 0, side, side, pixels, 0, side);
        return result;
    }
}
