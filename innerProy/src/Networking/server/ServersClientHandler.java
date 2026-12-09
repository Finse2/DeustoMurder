package Networking.server;

import Networking.common.Packet;
import Networking.packets.LobbyStatePacket;

import java.util.UUID;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.concurrent.atomic.AtomicBoolean;
/**
 * This class handles the communication between the server and a connected client.
 * It manages the input and output streams for the socket connection, processes incoming packets,
 * and sends packets to the client. It also handles disconnection of the client.
 */
final class ServersClientHandler implements Runnable {

    /** Profile ID stored as <code>UUID</code>. */
    private volatile UUID profileId;
    private boolean supportsPracticeMatches;
    void setSupportsPracticeMatches(boolean supported) { supportsPracticeMatches = supported; }
    boolean supportsPracticeMatches() { return supportsPracticeMatches; }

    /** Socket stored as <code>Socket</code>. */
    private final Socket socket;    //connects to the Client

    /** Server stored as <code>GameServer</code>. */
    private final GameServer server;

    /** Player ID stored as <code>int</code>. */
    private final int playerID; //unique ID that each machine has, if 2 clients have the same playerID then we throw both of them out

    /**the name the client chooses for itself*/
    private volatile String userName;

    /** Computer name stored as <code>String</code>. */
    private volatile String computerName;

    /**input for the socket*/
    private ObjectInputStream input;
    /**output for the socket*/
    private ObjectOutputStream output;

    /**boolean stated weather the selected player is active*/
    private final AtomicBoolean disconnected = new AtomicBoolean();
    /** Lobby slot stored as <code>int</code>. */
    private int lobbySlot = -1;
    /** Lobby character stored as <code>int</code>. */
    private int lobbyCharacter = -1;
    /** Receives lobby state stored as <code>boolean</code>. */
    private boolean receivesLobbyState;
    /** Portrait stored as <code>int[]</code>. */
    private int[] portrait;
/**
     * Constructor for the ServersClientHandler class.
     *
     * @param socket The socket connection to the client.
     * @param server The GameServer instance managing this client.
     * @param playerID The unique player ID assigned to this client.
     */
    ServersClientHandler(Socket socket, GameServer server, int playerID) {
        this.socket = socket;
        this.server = server;
        this.playerID = playerID;
    }
    /** Server-owned virtual endpoint. No socket, no database registration, no client thread. */
    static ServersClientHandler virtualBot(GameServer server, int id, int slot, int character, String name) {
        ServersClientHandler bot = new ServersClientHandler(null, server, id);
        bot.setProfileId(UUID.randomUUID()); // match-local identity, never persisted
        bot.setUserName(name); bot.setComputerName("Server AI");
        bot.assignLobbySlot(slot, character, false, null);
        return bot;
    }
    boolean isBot() { return socket == null; }
/**
     * The main loop for handling incoming packets from the client.
     * It reads packets from the input stream and passes them to the server for processing.
     * If an error occurs or the connection is lost, it disconnects the client.
     */
    @Override
    public void run() {
        if (isBot()) return;
        try {
            output = new ObjectOutputStream(socket.getOutputStream());
            output.flush();
            input = new ObjectInputStream(socket.getInputStream());

            while (!socket.isClosed()) {
                Object received = input.readObject();
                if (!(received instanceof Packet packet)) {
                    System.err.println("Ignoring non-packet data from player " + playerID);
                    continue;
                }
                server.handlePacket(packet, this);
            }
        } catch (ClassNotFoundException e) {
            System.err.println("Unable to deserialize a packet from player " + playerID + ": " + e.getMessage());
        } catch (IOException e) {
            if (!socket.isClosed()) {
                System.err.println("Connection lost for player " + playerID + ": " + e.getMessage());
            }
        } finally {
            disconnect();
        }
    }

    /**send binary through a packet*/
    synchronized void sendPacket(Packet packet) {
        if (packet == null || disconnected.get() || output == null) {
            return;
        }

        try {
            output.writeObject(packet);
            output.flush();
            output.reset();
        } catch (IOException e) {
            System.err.println("Failed to send packet to player " + playerID + ": " + e.getMessage());
            // The reader will remove this client once the socket closes. Calling
            // into GameServer while holding the output lock can deadlock a join.
            closeSocket();
        }
    }

    /**disconnects a player from the server*/
    void disconnect() {
        if (!disconnected.compareAndSet(false, true)) {
            return;
        }
        closeSocket();
        server.removeClient(this);
    }

    /**
     * Closes the socket.
     */
    private void closeSocket() {
        if (isBot()) return;
        try {
            socket.close();
        } catch (IOException e) {
            System.err.println("Error closing socket for player " + playerID + ": " + e.getMessage());
        }
    }

    /**
     * Performs the assign lobby slot operation.
     *
     * @param slot slot (<code>int</code>)
     * @param character character (<code>int</code>)
     * @param receivesState receives state (<code>boolean</code>)
     * @param pixels pixels (<code>int[]</code>)
     */
    void assignLobbySlot(int slot, int character, boolean receivesState, int[] pixels) {
        lobbySlot = slot;
        lobbyCharacter = character;
        receivesLobbyState = receivesState;
        portrait = pixels;
    }

    /**
     * Returns the result of the lobby slot operation.
     * Reads <code>lobbySlot</code>.
     *
     * @return the resulting <code>int</code> value
     */
    int lobbySlot() { return lobbySlot; }
    /**
     * Returns the result of the lobby character operation.
     * Reads <code>lobbyCharacter</code>.
     *
     * @return the resulting <code>int</code> value
     */
    int lobbyCharacter() { return lobbyCharacter; }
    /**
     * Returns the result of the receives lobby state operation.
     * Reads <code>receivesLobbyState</code>.
     *
     * @return the result of the check
     */
    boolean receivesLobbyState() { return receivesLobbyState; }
    /**
     * Sets the portrait.
     * Updates <code>portrait</code>.
     *
     * @param pixels pixels (<code>int[]</code>)
     */
    void setPortrait(int[] pixels) { portrait = pixels; }

    /**
     * Returns the result of the lobby member operation.
     *
     * @param host host (<code>boolean</code>)
     * @return the resulting <code>LobbyStatePacket.Member</code> value
     */
    LobbyStatePacket.Member lobbyMember(boolean host) {
        return new LobbyStatePacket.Member(playerID, userName, computerName, profileId,
                lobbySlot, lobbyCharacter, host, portrait);
    }
    /**
     * Returns the profile ID.
     * Reads <code>profileId</code>.
     *
     * @return the profile ID
     */
    UUID getProfileId() {
        return profileId;
    }

    /**
     * Sets the profile ID.
     * Updates <code>this.profileId</code>.
     *
     * @param profileId profile ID (<code>UUID</code>)
     */
    void setProfileId(UUID profileId) {
        this.profileId = profileId;
    }

    /**
     * Reports whether the joined is present.
     *
     * @return whether the joined is present
     */
    boolean hasJoined() {
        return profileId != null && userName != null;
    }

// Getters and Setters for playerID.
    /**
     * Returns the player ID.
     * Reads <code>playerID</code>.
     *
     * @return the player ID
     */
    int getPlayerID() {
        return playerID;
    }
// Getter for the user name.
    /**
     * Returns the user name.
     * Reads <code>userName</code>.
     *
     * @return the user name
     */
    String getUserName() {
        return userName;
    }
// Getter for the computer name.
    /**
     * Returns the computer name.
     * Reads <code>computerName</code>.
     *
     * @return the computer name
     */
    String getComputerName() {
        return computerName;
    }
// Setter for the user name.
    /**
     * Sets the user name.
     * Updates <code>this.userName</code>.
     *
     * @param userName user name (<code>String</code>)
     */
    void setUserName(String userName) {
        this.userName = userName;
    }
// Setter for the computer name.
    /**
     * Sets the computer name.
     * Updates <code>this.computerName</code>.
     *
     * @param computerName computer name (<code>String</code>)
     */
    void setComputerName(String computerName) {
        this.computerName = computerName;
    }
}
