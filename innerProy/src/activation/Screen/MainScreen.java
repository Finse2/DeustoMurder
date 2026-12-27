package activation.Screen;

import ui.replay.LiveSpectatorDialog;

import ui.replay.ReplayDialog;

import ui.cosmetics.InventoryDialog;

import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;

import Networking.match.PlayableMatchController;
import game.core.Game;
import Networking.Client;
import Networking.common.GameActionType;
import Networking.packets.GameStartPacket;
import Networking.packets.LobbyStatePacket;
import Networking.packets.LobbyReturnPacket;
import Networking.packets.GameOverPacket;
import Networking.packets.GameActionPacket;

import java.util.function.Consumer;
import activation.Screen.AnimatedBackGround.AnimatedBackGround;
import activation.Screen.Lobby.LobbyControl;
import activation.Screen.Lobby.LobbyRoster;
import activation.Screen.Lobby.LobbyScreen;
import game.core.GameSetup;
import game.history.GameHistory;
import model.Actor;
import model.Player;
import model.Room;
import model.Weapon;
import model.board.BoardFactory;
import model.board.RawPiece;

import ui.noir.NoirDialog;
import ui.noir.NoirTheme;
import ui.noir.NoirTextField;
import ui.noir.NoirComboBox;
import ui.noir.NoirActionButton;
import ui.noir.NoirMenuSelector;
import ui.noir.NoirInvestigatorTools;
import ui.noir.NoirDetectiveIdentity;
import ui.audio.MusicManager;
import ui.noir.NoirTitleBar;
import ui.noir.NoirWindowResizer;
import ui.noir.NoirFullscreenManager;
import ui.noir.NoirBrightnessOverlay;
import ui.noir.NoirToastManager;
import ui.noir.NoirPopupMenu;
import ui.noir.NoirFileChooser;
import ui.noir.NoirMessageDialog;
import ui.profile.ProfileData;
import ui.profile.ProfileDialog;
import ui.settings.GameSettings;
import ui.settings.SettingsManager;
import game.settings.SettingKey;
import game.statistics.StatisticsSnapshot;
import app.ApplicationContext;
import achievements.AchievementRecoveryService;
import ui.chat.Chat;
import ui.match.BoardLayout;
import ui.match.cardDisplayer.PlayersCardsRenderer;
import ui.match.cardDisplayer.PlayersHandsRendererHeader;
import ui.match.inGameScreen.InGameScreen;
import ui.match.inGameScreen.WinnerScreen;
import utils.AllFonts;
import utils.AllThemes;
import Networking.NetworkAddressResolver;
import Networking.NetworkAddressResolver.NetworkAddress;

import EasterEgg.EasterEggManager;
import EasterEgg.Triggers.KeySequenceTrigger;
import EasterEgg.Effects.SecretDossierDialog;
import EasterEgg.Triggers.TextTrigger;
import EasterEgg.Effects.BakerStreetDialog;
import EasterEgg.Effects.ArchitectDialog;
import EasterEgg.Lore.LoreManager;
import EasterEgg.Lore.LoreDiscovery;

import java.awt.event.KeyEvent;

/**
 * The MainScreen class represents the main user interface of the application.
 * It extends JFrame and provides functionality for hosting and joining games,
 * managing user profiles, and displaying various settings and statistics.
 */

public class MainScreen extends JFrame {
    /** Profile path stored as <code>Path</code>. */
    private static final Path PROFILE_PATH = Path.of(System.getProperty("user.home"), ".deustoCluedo", "profile.png");
    /** Default profile path stored as <code>Path</code>. */
    private static final Path DEFAULT_PROFILE_PATH = utils.AppPaths.resolve("innerProy", "ressources", "DefaultProfile.jpg");
    /** Profile button stored as <code>NoirInvestigatorTools.Tool</code>. */
    private NoirInvestigatorTools.Tool profileButton;
    /** Investigator tools stored as <code>NoirInvestigatorTools</code>. */
    private NoirInvestigatorTools investigatorTools;
    /** Menu settings stored as <code>SettingsManager</code>. */
    private final SettingsManager menuSettings = SettingsManager.getInstance();
    /** Menu music stored as <code>MusicManager</code>. */
    private final MusicManager menuMusic = MusicManager.getInstance();
    /** Menu brightness stored as <code>NoirBrightnessOverlay</code>. */
    private final NoirBrightnessOverlay menuBrightness = new NoirBrightnessOverlay();
    /** Menu fullscreen stored as <code>NoirFullscreenManager</code>. */
    private NoirFullscreenManager menuFullscreen;
    /** Menu toasts stored as <code>NoirToastManager</code>. */
    private NoirToastManager menuToasts;
    /** Changing menu fullscreen stored as <code>boolean</code>. */
    private boolean changingMenuFullscreen;
    /** Loading profile stored as <code>boolean</code>. */
    private boolean loadingProfile;
    /** Saving menu settings stored as <code>boolean</code>. */
    private boolean savingMenuSettings;
    /** Hosted lobby stored as <code>LobbyControl</code>. */
    private LobbyControl hostedLobby;
    /** Host client stored as <code>Client</code>. */
    private Client hostClient;
    /** Hosting server stored as <code>boolean</code>. */
    private boolean hostingServer;
    /** Joined client stored as <code>Client</code>. */
    private Client joinedClient;
    /** Joining server stored as <code>boolean</code>. */
    private boolean joiningServer = false;
    /** Visible lobby stored as <code>LobbyScreen</code>. */
    private LobbyScreen visibleLobby;
    /** Lobby revealing stored as <code>boolean</code>. */
    private boolean lobbyRevealing;
    /** Host roster stored as <code>LobbyRoster</code>. */
    private LobbyRoster hostRoster;
    /** Joined roster stored as <code>LobbyRoster</code>. */
    private LobbyRoster joinedRoster;
    /** Host user name stored as <code>String</code>. */
    private String HostUserName;
    /** Client user name stored as <code>String</code>. */
    private String ClientUserName;
    /** Animated back ground stored as <code>AnimatedBackGround</code>. */
    private AnimatedBackGround animatedBackGround;
    /** Animation finished stored as <code>boolean</code>. */
    private boolean animationFinished = false;
    /** Connection finished stored as <code>boolean</code>. */
    private boolean connectionFinished = false;
    /** Menu panels stored as <code>JPanel[]</code>. */
    private JPanel[] menuPanels;
    /** Menu selector stored as <code>NoirMenuSelector</code>. */
    private NoirMenuSelector menuSelector;
    /** Detective identity stored as <code>NoirDetectiveIdentity</code>. */
    private NoirDetectiveIdentity detectiveIdentity;
    /** Visible game stored as <code>InGameScreen</code>. */
    private InGameScreen visibleGame;
    /** Visible winner stored as <code>WinnerScreen</code>. */
    private WinnerScreen visibleWinner;
    /** Completed match ID stored as <code>UUID</code>. */
    private UUID completedMatchId;
    /** Pending game over stored as <code>GameOverPacket</code>. */
    private GameOverPacket pendingGameOver;
    /** Active match loading stored as <code>ui.noir.MatchLoadingScreen</code>. */
    private ui.noir.MatchLoadingScreen activeMatchLoading;
    /** Game action handler stored as <code>Consumer&lt;GameActionPacket&gt;</code>. */
    private Consumer<GameActionPacket> gameActionHandler = packet -> {};
    /** Easter egg manager stored as <code>EasterEggManager</code>. */
    private EasterEggManager easterEggManager;
    /** Lore manager stored as <code>LoreManager</code>. */
    private final LoreManager loreManager =
            app.ApplicationContext.getInstance()
                    .getLoreManager();
    /** Lore discovery pending stored as <code>boolean</code>. */
    private boolean loreDiscoveryPending;

    /** Match controller stored as <code>PlayableMatchController</code>. */
    private PlayableMatchController matchController;

    /** Pending lobby action stored as <code>Runnable</code>. */
    private Runnable pendingLobbyAction;
    // Capture the authoritative seats on the reader thread, before later lobby
    // revisions or Swing's transition delay can remove a departing player.
    record MatchStart(LobbyRoster roster, GameStartPacket packet, List<LobbyRoster.Entry> members) {
        MatchStart(LobbyRoster roster, GameStartPacket packet) {
            this(roster, packet, roster.snapshot().stream()
                    .sorted(java.util.Comparator.comparingInt(LobbyRoster.Entry::slot)).toList());
        }
    }
    private MatchStart pendingStart;
    /** Entrance actions stored as <code>List&lt;GameActionPacket&gt;</code>. */
    private final List<GameActionPacket> entranceActions = new ArrayList<>();

    /** Normal background stored as <code>Path</code>. */
    private static final Path NORMAL_BACKGROUND = utils.AppPaths.resolve("innerProy", "ressources", "CinematicMenu", "MainMenuBackground.png");

    /**
     * Constructor for the MainScreen class.
     * Initializes the main user interface, including the title, size, background image,
     * and various panels for hosting/joining games, settings, and profile management.
     */
    public MainScreen() {
        setTitle("DeustoMurder");
        setUndecorated(true);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(820, 650));
        setSize(1280, 800);
        animatedBackGround = new AnimatedBackGround();

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(18, 30, 0, 30));
        JLabel edition = new JLabel("D E U S T O   M U R D E R   /   0 1");
        edition.setFont(NoirTheme.SUBTITLE_FONT.deriveFont(12f));
        edition.setForeground(NoirTheme.GOLD);
        header.add(edition, BorderLayout.WEST);
        investigatorTools = new NoirInvestigatorTools(loadProfilePicture());
        investigatorTools.settingsButton().addActionListener(e -> openSettings());
        profileButton = investigatorTools.profileButton();
        profileButton.addActionListener(e -> openProfileStats());
        NoirPopupMenu profileMenu = new NoirPopupMenu("INVESTIGATOR PROFILE");
        profileMenu.addAction("Open profile", NoirPopupMenu.MenuIcon.SUMMARY, this::openProfileStats);
        profileMenu.addAction("Cosmetic inventory", NoirPopupMenu.MenuIcon.SUMMARY, () -> InventoryDialog.show(this));
        profileMenu.addAction("Open saved replay", NoirPopupMenu.MenuIcon.IMPORT, () -> ReplayDialog.openArchive(this));
        profileMenu.addAction("Watch live match", NoirPopupMenu.MenuIcon.SUMMARY, () -> LiveSpectatorDialog.connect(this));
        profileMenu.addAction("Change profile picture", NoirPopupMenu.MenuIcon.IMPORT, this::changeProfilePicture);
        profileButton.setComponentPopupMenu(profileMenu);
        header.add(investigatorTools, BorderLayout.EAST);

        JPanel menu = new JPanel();
        menu.setOpaque(false);
        menu.setLayout(new BoxLayout(menu, BoxLayout.Y_AXIS));
        detectiveIdentity = new NoirDetectiveIdentity();
        menu.add(detectiveIdentity);
        menu.add(Box.createVerticalStrut(15));
        menu.add(mainMenuLabel("Welcome, Detective.", NoirTheme.TEXT, new Font("Georgia", Font.PLAIN, 20)));
        menu.add(Box.createVerticalStrut(5));
        menu.add(mainMenuLabel("Every secret leaves a trace.", NoirTheme.SECONDARY_TEXT, NoirTheme.BODY_FONT.deriveFont(14f)));
        menu.add(Box.createVerticalStrut(20));
        menuSelector = new NoirMenuSelector(this::HostGame, this::JoinGame,
                () -> ui.offline.OfflineMatchScreen.open(this), this::Exit);
        menu.add(menuSelector);

        JPanel center = new JPanel(new GridBagLayout());
        center.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.weightx = 1; c.weighty = 1; c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(0, 48, 0, 20);
        center.add(menu, c);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.setBorder(BorderFactory.createEmptyBorder(0, 30, 18, 30));
        footer.add(mainMenuLabel("DEUSTO MURDER  /  V1.0", NoirTheme.SECONDARY_TEXT, NoirTheme.SUBTITLE_FONT), BorderLayout.WEST);
        footer.add(mainMenuLabel("EVERYONE IS A SUSPECT", NoirTheme.GOLD, NoirTheme.SUBTITLE_FONT), BorderLayout.EAST);

        animatedBackGround.add(header, BorderLayout.NORTH);
        animatedBackGround.add(center, BorderLayout.CENTER);
        animatedBackGround.add(footer, BorderLayout.SOUTH);
        menuPanels = new JPanel[]{header, center, footer};
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(NoirTheme.BACKGROUND);
        NoirTitleBar titleBar = new NoirTitleBar(this, "DeustoMurder",
                () -> dispatchEvent(new WindowEvent(this, WindowEvent.WINDOW_CLOSING)));
        root.add(titleBar, BorderLayout.NORTH);
        root.add(animatedBackGround, BorderLayout.CENTER);
        setContentPane(root);
        NoirWindowResizer windowResizer = new NoirWindowResizer(this);
        installMenuPreferences(titleBar, windowResizer);
        GameSettings initialPreferences = menuSettings.getSettings();
        animatedBackGround.setAmbientPreferences(initialPreferences.getSoundVolume(), initialPreferences.isMuted(), initialPreferences.isMovementAnimations());
        menuSelector.setPreferences(initialPreferences.getSoundVolume(), initialPreferences.isMuted(), initialPreferences.isMovementAnimations());
        detectiveIdentity.setAnimationsEnabled(initialPreferences.isMovementAnimations());
        investigatorTools.setAnimationsEnabled(initialPreferences.isMovementAnimations());
        menuMusic.setVolume(initialPreferences.getMusicVolume());
        menuMusic.setMuted(initialPreferences.isMuted());
        menuMusic.setMenuIntensity(1f);
        menuMusic.playMenuMusic();
        animatedBackGround.showStill(NORMAL_BACKGROUND);
        InventoryDialog.initialize();
        initializeEasterEggs();
        setLocationRelativeTo(null);
        setVisible(true);
    }

    /**
     * Returns the result of the main menu label operation.
     *
     * @param text text (<code>String</code>)
     * @param color color (<code>Color</code>)
     * @param font font (<code>Font</code>)
     * @return the resulting <code>JLabel</code> value
     */
    private JLabel mainMenuLabel(String text, Color color, Font font) {
        JLabel label = new JLabel(text);
        label.setForeground(color);
        label.setFont(font);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    /**
     * Shows the noir message.
     *
     * @param parent parent (<code>Component</code>)
     * @param unused unused (<code>Object</code>)
     * @param message message (<code>String</code>)
     * @param type type (<code>Color</code>)
     */
    private void showNoirMessage(Component parent, Object unused, String message, Color type) {
        NoirMessageDialog.Type style = type == CustomOptionPane.ERROR ? NoirMessageDialog.Type.ERROR
                : type == CustomOptionPane.WARNING ? NoirMessageDialog.Type.WARNING : NoirMessageDialog.Type.INFO;
        String title = style == NoirMessageDialog.Type.ERROR ? "INVESTIGATION ERROR"
                : style == NoirMessageDialog.Type.WARNING ? "ATTENTION, DETECTIVE" : "INVESTIGATION NOTICE";
        NoirMessageDialog.showMessage(parent, title, message, style);
    }

    /**
     * Returns the result of the request username operation.
     *
     * @return the resulting <code>String</code> value
     */
    private String requestUsername() {
        final String[] result = {null};
        NoirDialog dialog = new NoirDialog(this, "INVESTIGATOR IDENTITY",
                "Identify yourself before entering the investigation", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        NoirTextField name = new NoirTextField(menuSettings.getPlayerName());
        name.setPreferredSize(new Dimension(420, 42));
        JLabel status = new JLabel("Use a name other investigators can recognize.");
        status.setFont(NoirTheme.BODY_FONT);
        status.setForeground(NoirTheme.SECONDARY_TEXT);
        NoirActionButton cancel = new NoirActionButton("Cancel", "Return to the menu", NoirActionButton.Style.SECONDARY);
        NoirActionButton confirm = new NoirActionButton("Continue", "Enter the Courtyard", NoirActionButton.Style.PRIMARY);
        cancel.addActionListener(e -> dialog.closeDialog());
        confirm.addActionListener(e -> {
            String value = name.getText().trim();
            if (value.isBlank() || value.length() > 64) {
                status.setForeground(NoirTheme.DANGER);
                status.setText("Enter a name between 1 and 64 characters.");
                name.requestFocusInWindow();
                return;
            }
            result[0] = value;
            dialog.closeDialog();
        });
        name.addActionListener(e -> confirm.doClick());
        JPanel fields = new JPanel(new BorderLayout(0, 9));
        fields.setOpaque(false);
        fields.add(mainMenuLabel("DETECTIVE ALIAS", NoirTheme.GOLD, NoirTheme.SUBTITLE_FONT), BorderLayout.NORTH);
        fields.add(name, BorderLayout.CENTER);
        fields.add(status, BorderLayout.SOUTH);
        JPanel actions = new JPanel(new GridLayout(1, 2, 10, 0));
        actions.setOpaque(false);
        actions.add(cancel);
        actions.add(confirm);
        JPanel body = new JPanel(new BorderLayout(0, 20));
        body.setOpaque(false);
        body.add(fields, BorderLayout.CENTER);
        body.add(actions, BorderLayout.SOUTH);
        dialog.setBody(body);
        dialog.getRootPane().setDefaultButton(confirm);
        dialog.pack();
        dialog.setSize(Math.max(540, dialog.getWidth()), dialog.getHeight());
        dialog.addWindowListener(new WindowAdapter() {
            @Override public void windowOpened(WindowEvent e) {
                name.requestFocusInWindow();
                name.selectAll();
            }
        });
        dialog.open();
        return result[0];
    }

    /**
     * Hosts a game by establishing a server and connecting the host client.
     * This method checks if the user is already hosting a game, opens a connection dialog,
     * and starts a background task to host the game and connect the host client.
     */
    private void HostGame() {

        if (isConnectionBusy()) {
            showNoirMessage(
                    this, null,
                    "A connection is already active or in progress.",
                    CustomOptionPane.WARNING
            );
            return;
        }

        if (hostingServer || (hostedLobby != null && hostedLobby.isRunning())) {

            showNoirMessage(
                    this, null,
                    "You are already hosting a game.",
                    CustomOptionPane.WARNING
            );
            return;
        }

        ConnectionResult connection = openConnection();

        if (connection == null) {
            return;
        }

        String username = requestUsername();

        if (username == null || username.isBlank()) {
            return;
        }

        HostUserName = username.trim();

        int port = connection.port();
        hostingServer = true;

        startTransition();

        LobbyRoster roster = new LobbyRoster();

        new SwingWorker<HostedSession, Void>() {

            @Override
            protected HostedSession doInBackground() throws Exception {

                LobbyControl lobby = LobbyControl.host(port, connection.bluetooth());
                int actualPort = lobby.getPort();

                CompletableFuture<Integer> accepted = new CompletableFuture<>();

                String computerName = System.getenv().getOrDefault("COMPUTERNAME", "Host-PC");
                Client client = new Client(
                        "127.0.0.1",
                        actualPort,
                        lobbyListener(
                                roster, accepted, HostUserName, computerName
                        )
                );
                try {
                    client.connectAsHost(lobby.hostTicket(), HostUserName, computerName,
                            ApplicationContext.getInstance().getLocalPlayerId(),
                            LobbyRoster.portraitPixels(readImage(PROFILE_PATH)));
                    roster.setPortraitSender(client::updateLobbyPortrait);

                    int playerID = accepted.get(5, TimeUnit.SECONDS);

                    if (connection.bluetooth()) {
                        lobby.attachBluetooth(Networking.bluetooth.BluetoothBridge.host(actualPort));
                    }
                    return new HostedSession(lobby, client, playerID);

                } catch (Exception e) {
                    client.disconnect();
                    lobby.close();
                    throw e;
                }
            }
            /**
             * This method is called when the background task is completed.
             * It retrieves the hosted session, updates the UI, and opens the host lobby.
             * If an exception occurs during hosting, it displays an error message.
             */
            @Override
            protected void done() {

                try {
                    HostedSession session = get();

                    hostedLobby = session.lobby();
                    hostClient = session.client();
                    hostRoster = roster;
                    if (connection.bluetooth()) {
                        connectionValues.setBluetooth(hostedLobby.getBluetoothEndpoint(), connection.hostname());
                    } else {
                        connectionValues.setConnectionValues(connection.ip(), hostedLobby.getPort(), connection.hostname());
                    }

                    System.out.println("Server started successfully.");
                    System.out.println("Host connected successfully.");
                    System.out.println("Player ID: " + session.playerId());
                    System.out.println("Connected players: " + hostedLobby.getClientCount());

                    System.out.println("Host connected. Waiting for animation...");

                    connectionReady(() -> {

                        if (hostClient == null || !hostClient.isConnected()) {
                            transitionFailed(
                                    "The host connection was lost before opening the lobby."
                            );
                            return;
                        }

                        try {
                            openHostLobby();
                            hostingServer = false;

                        } catch (Exception ex) {
                            transitionFailed(ex.getMessage());
                        }
                    });
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    transitionFailed("Hosting interrupted.");

                } catch (ExecutionException e) {
                    transitionFailed(
                            "Failed to host: " + e.getCause().getMessage()
                    );

                } catch (Exception e) {
                    transitionFailed(e.getMessage());
                }
            }

        }.execute();
    }


    /**
     * Joins a game by connecting the client to an existing server.
     * This method checks if the user is already joining or connected to a game,
     * opens a connection dialog, and starts a background task to join the game.
     */
    private void JoinGame() {
        if (isConnectionBusy()) {
            showNoirMessage(
                    this, null,
                    "A connection is already active or in progress.",
                    CustomOptionPane.WARNING
            );
            return;
        }
        if (joiningServer || (joinedClient != null && joinedClient.isConnected())) {

            showNoirMessage(
                    this, null,
                    "You are already joining or connected to a game.",
                    CustomOptionPane.WARNING
            );
            return;
        }

        // Open the existing connection dialog
        connectionValues connection = ClientConnection();

        if (connection == null) {
            return;
        }

        String username = requestUsername();

        if (username == null || username.isBlank()) {
            return;
        }
        ClientUserName = username.trim();

        String ipAddress = connectionValues.getIpAddress();
        int port = connectionValues.getPort();
        var bluetoothEndpoint = connectionValues.getBluetooth();

        joiningServer = true;
        startTransition();
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        LobbyRoster roster = new LobbyRoster();
        // Listener callbacks can run on the EDT before SwingWorker.done().
        // The roster is the identity of this attempt, even before it has a Client.
        joinedRoster = roster;
        new SwingWorker<Client, Void>() {
            @Override
            protected Client doInBackground() throws Exception {

                CompletableFuture<Integer> accepted = new CompletableFuture<>();

                String computerName = System.getenv().getOrDefault("COMPUTERNAME", "Unknown-PC");
                var bridge = bluetoothEndpoint == null ? null :
                        Networking.bluetooth.BluetoothBridge.join(bluetoothEndpoint);
                Client client = null;
                try {
                    client = new Client(bridge == null ? ipAddress : "127.0.0.1",
                            bridge == null ? port : bridge.localPort(),
                            lobbyListener(roster, accepted, ClientUserName, computerName), bridge != null);
                    if (bridge != null) client.attachBluetooth(bridge);
                    int[] portrait = LobbyRoster.portraitPixels(readImage(PROFILE_PATH));
                    // Keep the first Bluetooth frame small. Portraits use the
                    // existing update channel once the guest is admitted.
                    client.connectWithPortrait(ClientUserName, computerName, bridge == null ? portrait : null);
                    roster.setPortraitSender(client::updateLobbyPortrait);

                    // Wait for the server to assign our player ID
                    int playerID = accepted.get(bridge == null ? 5 : 90, TimeUnit.SECONDS);

                    if (!client.isConnected()) {
                        throw new IOException(
                                "Connection lost while joining.");
                    }

                    if (bridge != null && portrait != null) client.updateLobbyPortrait(portrait);
                    System.out.println("Joined server successfully.");
                    System.out.println("Assigned Player ID: " + playerID);
                    return client;

                } catch (Exception e) {
                    if (client != null) client.disconnect();
                    if (bridge != null) bridge.close();
                    throw e;
                }
            }

            @Override
            protected void done() {

                if (joinedRoster != roster) {
                    // A cancelled or superseded worker must not reopen an old lobby.
                    try {
                        Client stale = get();
                        CompletableFuture.runAsync(stale::disconnect);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                    } catch (ExecutionException | java.util.concurrent.CancellationException ignored) {
                        // The failed worker already closed its transport.
                    }
                    return;
                }
                setCursor(Cursor.getDefaultCursor());
                try {
                    Client client = get();
                    if (!client.isConnected()) {
                        throw new IOException(
                                "The server disconnected."
                        );
                    }
                    joinedClient = client;
                    if (pendingGameOver != null) acceptCompletedMatch(roster, pendingGameOver);

                    connectionReady(() -> {

                        if (joinedClient == null || !joinedClient.isConnected()) {
                            transitionFailed(
                                    "The connection was lost before entering the lobby."
                            );
                            return;
                        }
                        try {
                            openJoinedLobby();
                            joiningServer = false;
                        } catch (Exception ex) {
                            transitionFailed(
                                    "Unable to open the lobby: " + ex.getMessage()
                            );
                        }
                    });

                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    transitionFailed("Joining interrupted.");

                } catch (ExecutionException e) {
                    transitionFailed(
                            "Failed to join: " + e.getCause().getMessage()
                    );

                } catch (IOException e) {
                    transitionFailed(e.getMessage());

                } catch (Exception e) {
                    transitionFailed(e.getMessage());
                }
            }

        }.execute();
    }
    /**
     * Exits the application by disposing of the main window.
     */
    private void Exit() {
        menuMusic.stop();
        suspendMenuFullscreen();
        animatedBackGround.disposePlayback();
        dispose();
    }

    /**
     * Opens a dialog for the user to input connection parameters, either through a server code or manual entry.
     * The method validates the input and returns a connectionValues object containing the host name, IP address, and port.
     *
     * @return A connectionValues object with the specified connection parameters, or null if the dialog was canceled.
     */


    private connectionValues ClientConnection() {

        final connectionValues[] result = {null};
        NoirDialog dialog = new NoirDialog(
                this,
                "JOIN GAME",
                "Join an ongoing investigation.",
                Dialog.ModalityType.APPLICATION_MODAL
        );

        dialog.setDefaultCloseOperation(
                JDialog.DISPOSE_ON_CLOSE
        );

        JPanel body = new JPanel(
                new BorderLayout(0, 15)
        );

        body.setOpaque(false);

        // CONNECTION METHOD

        NoirComboBox<String> methodSelector =
                new NoirComboBox<>(
                        new String[]{
                                "Invitation code",
                                "Manual connection"
                        }
                );

        body.add(
                createConnectionField(
                        "CONNECTION METHOD",
                        "Choose how to connect to the server.",
                        methodSelector
                ),
                BorderLayout.NORTH
        );

        // INPUT FIELDS

        NoirTextField codeField =
                new NoirTextField("");

        NoirTextField hostnameField =
                new NoirTextField("");

        NoirTextField ipField =
                new NoirTextField("");

        NoirTextField portField =
                new NoirTextField("5050");

        // INVITATION CODE PANEL

        JPanel codePanel = new JPanel();

        codePanel.setLayout(
                new BoxLayout(codePanel, BoxLayout.Y_AXIS)
        );

        codePanel.setOpaque(false);

        codePanel.add(
                createConnectionField(
                        "SERVER INVITATION CODE",
                        "Enter the invitation provided by the host.",
                        codeField
                )
        );

        codePanel.add(Box.createVerticalStrut(15));

        JLabel codeInformation = new JLabel(
                "<html>The server address and port will "
                        + "be retrieved automatically from "
                        + "your invitation code.</html>"
        );

        codeInformation.setFont(NoirTheme.BODY_FONT);

        codeInformation.setForeground(
                NoirTheme.SECONDARY_TEXT
        );

        codeInformation.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(NoirTheme.INNER_BORDER),
                        BorderFactory.createEmptyBorder(12, 12, 12, 12)
                )
        );

        codeInformation.setBackground(NoirTheme.PANEL);
        codeInformation.setOpaque(true);
        codeInformation.setAlignmentX(Component.LEFT_ALIGNMENT);

        codePanel.add(codeInformation);
        codePanel.add(Box.createVerticalGlue());

        // MANUAL CONNECTION PANEL

        JPanel manualPanel = new JPanel();

        manualPanel.setLayout(new BoxLayout(manualPanel, BoxLayout.Y_AXIS));

        manualPanel.setOpaque(false);

        manualPanel.add(
                createConnectionField(
                        "HOSTNAME",
                        "The name identifying the server.",
                        hostnameField
                )
        );

        manualPanel.add(Box.createVerticalStrut(12));

        manualPanel.add(
                createConnectionField(
                        "SERVER IP ADDRESS",
                        "Enter the IP address provided by the host.",
                        ipField
                )
        );

        manualPanel.add(Box.createVerticalStrut(12));

        manualPanel.add(
                createConnectionField(
                        "SERVER PORT",
                        "Enter the actual listening port.",
                        portField
                )
        );

        // SWITCH CONNECTION PANELS

        CardLayout cardLayout = new CardLayout();

        JPanel connectionPanels = new JPanel(cardLayout);

        connectionPanels.setOpaque(false);

        connectionPanels.add(codePanel, "CODE");
        connectionPanels.add(manualPanel, "MANUAL");
        cardLayout.show(connectionPanels, "CODE");

        methodSelector.addActionListener(event -> {

            boolean useCode = methodSelector.getSelectedIndex() == 0;

            cardLayout.show(
                    connectionPanels,
                    useCode ? "CODE" : "MANUAL"
            );

            if (useCode) {
                codeField.requestFocusInWindow();
            } else {
                hostnameField.requestFocusInWindow();
            }
        });

        body.add(
                connectionPanels,
                BorderLayout.CENTER
        );

        // EASTER EGGS


        TextTrigger forbiddenCode = new TextTrigger(
                "221B",
                () -> recordLoreDiscovery(
                        dialog,
                        LoreDiscovery.BAKER_STREET,
                        () -> new BakerStreetDialog(dialog).open()
                )
        );

        TextTrigger architectCode = new TextTrigger(
                "0xF1",
                () -> {
                    if (!loreDiscoveryPending) {
                        new ArchitectDialog(
                                dialog,
                                loreManager
                        ).open();
                    }
                }
        );


        // ACTION BUTTONS

        NoirActionButton cancel =
                new NoirActionButton(
                        "Cancel",
                        "Return to main menu",
                        NoirActionButton.Style.SECONDARY
                );

        NoirActionButton confirm =
                new NoirActionButton(
                        "Join server",
                        "Enter the investigation",
                        NoirActionButton.Style.PRIMARY
                );

        cancel.addActionListener(event -> dialog.dispose());

        confirm.addActionListener(event -> {

            try {
                String hostname;
                String ipAddress;
                int port;
                boolean useCode = methodSelector.getSelectedIndex() == 0;

                if (useCode) {
                    // CONNECTION USING INVITATION CODE
                    String code = codeField.getText().trim();

                    // THE FORBIDDEN CODE — EASTER EGG

                    if (forbiddenCode.accept(code)|| architectCode.accept(code)) {

                        codeField.setText("");
                        codeField.requestFocusInWindow();

                        return;
                    }

                    // NORMAL INVITATION VALIDATION

                    if (code.isBlank()) {
                        throw new IllegalArgumentException("Enter an invitation code.");
                    }

                    if (code.startsWith("BT1:") || code.startsWith("BT2:")) {
                        throw new IllegalArgumentException("Old Bluetooth invitation. Update both computers and create a new Bluetooth lobby.");
                    }
                    if (code.startsWith(ServerCode.BLUETOOTH_PREFIX)) {
                        var info = ServerCode.decodeBluetooth(code);
                        connectionValues.setBluetooth(info.endpoint(), info.hostname());
                        result[0] = new connectionValues();
                        dialog.dispose();
                        return;
                    }

                    ServerCode.ServerInfo info = ServerCode.decode(code);

                    hostname = info.hostname();
                    ipAddress = info.ip();
                    port = info.port();

                } else {

                    // MANUAL CONNECTION

                    hostname = hostnameField.getText().trim();
                    ipAddress = ipField.getText().trim();
                    port = Integer.parseInt(portField.getText().trim());
                }

                // VALIDATION

                if (hostname.isBlank()) {
                    throw new IllegalArgumentException("Hostname cannot be empty.");
                }

                if (ipAddress.isBlank()) {
                    throw new IllegalArgumentException("IP address cannot be empty.");
                }

                if (port < 1 || port > 65535) {
                    throw new IllegalArgumentException("Port must be between 1 and 65535.");
                }

                // STORE CONNECTION INFORMATION

                connectionValues.setConnectionValues(
                        ipAddress,
                        port,
                        hostname
                );

                result[0] = new connectionValues();
                dialog.dispose();

            } catch (NumberFormatException ex) {
                showNoirMessage(
                        dialog,
                        null,
                        "Please enter a valid numeric port.",
                        CustomOptionPane.ERROR
                );

            } catch (Exception ex) {
                showNoirMessage(
                        dialog,
                        null,
                        "Connection parameters error: "
                                + ex.getMessage(),
                        CustomOptionPane.ERROR
                );
            }
        });

        JPanel actions = new JPanel(new GridLayout(1, 2, 10, 0));

        actions.setOpaque(false);

        actions.add(cancel);
        actions.add(confirm);

        body.add(actions, BorderLayout.SOUTH);

        // OPEN DIALOG

        dialog.setBody(body);

        dialog.getRootPane().setDefaultButton(confirm);

        dialog.pack();

        dialog.setSize(
                Math.max(620, dialog.getWidth()),
                dialog.getHeight()
        );

        dialog.open();

        return result[0];
    }



    /**
     * Opens a dialog for the user to input connection parameters, either through a server code or manual entry.
     * The method validates the input and returns a connectionValues object containing the host name, IP address, and port.
     *
     * @return A connectionValues object with the specified connection parameters, or null if the dialog was canceled.
     */

    private ConnectionResult openConnection() {

        final ConnectionResult[] result = {null};

        List<NetworkAddress> addresses;
        try {
            addresses = NetworkAddressResolver.resolveAll();
        } catch (Exception ex) {
            addresses = List.of();
            System.err.println("Could not detect network interfaces: " + ex.getMessage());
        }

        // NOIR DIALOG

        NoirDialog dialog = new NoirDialog(
                this,
                "SERVER CONFIGURATION",
                "Establish your multiplayer investigation.",
                Dialog.ModalityType.APPLICATION_MODAL
        );
        dialog.setDefaultCloseOperation(
                JDialog.DISPOSE_ON_CLOSE
        );

        // MAIN BODY

        JPanel body = new JPanel(new BorderLayout(0, 15));
        body.setOpaque(false);

        // DEFAULT HOSTNAME

        String computerName = System.getenv("COMPUTERNAME");
        if (computerName == null || computerName.isBlank()) {
            computerName = System.getenv("HOSTNAME");
        }
        if (computerName == null || computerName.isBlank()) {
            computerName = "DeustoMurder";
        }

        // NOIR INPUT COMPONENTS

        NoirTextField hostnameField = new NoirTextField(computerName);

        NoirTextField portField = new NoirTextField("5050");

        NoirComboBox<NetworkAddress> networkSelector =
                new NoirComboBox<>(addresses.toArray(NetworkAddress[]::new));

        addresses.stream()
                .filter(address ->
                        address.type() !=
                                NetworkAddressResolver.NetworkType.VIRTUAL
                )
                .findFirst()
                .ifPresent(networkSelector::setSelectedItem);

        NoirComboBox<String> transportSelector = new NoirComboBox<>(new String[]{"Wi-Fi", "Bluetooth"});
        transportSelector.setSelectedIndex(0);
        transportSelector.getAccessibleContext().setAccessibleName("Connection type");

        // CONFIGURATION FIELDS

        JPanel fields = new JPanel();

        fields.setLayout(new BoxLayout(fields, BoxLayout.Y_AXIS));

        fields.setOpaque(false);

        fields.add(createConnectionField(
                "HOSTNAME",
                "The name identifying your server.",
                hostnameField
        ));

        fields.add(Box.createVerticalStrut(12));

        fields.add(createConnectionField(
                "NETWORK INTERFACE",
                "Select the network your guests will use.",
                networkSelector
        ));

        fields.add(Box.createVerticalStrut(12));

        fields.add(createConnectionField(
                "SERVER PORT",
                "Enter 0 for automatic port allocation.",
                portField
        ));

        fields.add(Box.createVerticalStrut(12));
        fields.add(createConnectionField(
                "CONNECTION TYPE",
                "Choose the connection used for this lobby.",
                transportSelector
        ));

        // ENDPOINT PREVIEW

        JPanel endpointPanel = new JPanel(
                new BorderLayout(0, 6)
        );

        endpointPanel.setBackground(NoirTheme.PANEL);

        endpointPanel.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(
                                NoirTheme.INNER_BORDER
                        ),
                        BorderFactory.createEmptyBorder(
                                12, 12, 12, 12
                        )
                )
        );

        JLabel endpointTitle = new JLabel("SELECTED ENDPOINT");

        endpointTitle.setFont(NoirTheme.SUBTITLE_FONT);
        endpointTitle.setForeground(NoirTheme.GOLD);

        JLabel endpointValue = new JLabel();

        endpointValue.setFont(NoirTheme.TITLE_FONT);
        endpointValue.setForeground(NoirTheme.TEXT);

        endpointPanel.add(
                endpointTitle,
                BorderLayout.NORTH
        );

        endpointPanel.add(
                endpointValue,
                BorderLayout.CENTER
        );

        Runnable updateEndpoint = () -> {
            NetworkAddress selected =
                    (NetworkAddress)
                            networkSelector.getSelectedItem();

            String portText = portField.getText().trim();
            boolean bluetooth = transportSelector.getSelectedIndex() == 1;
            networkSelector.setEnabled(!bluetooth);
            portField.setEnabled(!bluetooth);
            if (bluetooth) {
                endpointValue.setText("Bluetooth (automatic)");
                return;
            }
            endpointValue.setText(
                    selected == null
                            ? "No network selected"
                            : selected.ipAddress()
                            + ":"
                            + (portText.equals("0")
                            ? "AUTO"
                            : portText)
            );
        };

        transportSelector.addActionListener(event -> updateEndpoint.run());
        networkSelector.addActionListener(event -> updateEndpoint.run());

        portField.getDocument().addDocumentListener(
                new javax.swing.event.DocumentListener() {

                    @Override
                    public void insertUpdate(
                            javax.swing.event.DocumentEvent e
                    ) {
                        updateEndpoint.run();
                    }

                    @Override
                    public void removeUpdate(
                            javax.swing.event.DocumentEvent e
                    ) {
                        updateEndpoint.run();
                    }

                    @Override
                    public void changedUpdate(
                            javax.swing.event.DocumentEvent e
                    ) {
                        updateEndpoint.run();
                    }
                }
        );

        updateEndpoint.run();
        fields.add(Box.createVerticalStrut(15));
        fields.add(endpointPanel);
        body.add(fields, BorderLayout.CENTER);

        // ACTION BUTTONS

        NoirActionButton cancel =
                new NoirActionButton(
                        "Cancel",
                        "Return to main menu",
                        NoirActionButton.Style.SECONDARY
                );

        NoirActionButton confirm =
                new NoirActionButton(
                        "Host server",
                        "Open the lobby",
                        NoirActionButton.Style.PRIMARY
                );

        cancel.addActionListener(
                event -> dialog.dispose()
        );
        confirm.addActionListener(event -> {
            try {

                NetworkAddress selected = (NetworkAddress) networkSelector.getSelectedItem();

                boolean bluetooth = transportSelector.getSelectedIndex() == 1;
                if (!bluetooth && selected == null) {
                    throw new IllegalArgumentException(
                            "Select a network interface."
                    );
                }

                String hostname = hostnameField.getText().trim();

                if (hostname.isBlank()) {
                    throw new IllegalArgumentException("Hostname cannot be empty.");
                }

                if (hostname.getBytes(
                        java.nio.charset.StandardCharsets.UTF_8
                ).length > 255) {
                    throw new IllegalArgumentException("Hostname is too long.");
                }

                int port = bluetooth ? 0 : Integer.parseInt(portField.getText().trim());

                if (port < 0 || port > 65535) {
                    throw new IllegalArgumentException("Port must be between 0 and 65535.");
                }

                result[0] = new ConnectionResult(
                        bluetooth ? "127.0.0.1" : selected.ipAddress(),
                        port,
                        hostname,
                        bluetooth
                );
                dialog.dispose();

            } catch (NumberFormatException ex) {
                showNoirMessage(
                        dialog, null,
                        "Please enter a valid numeric port.",
                        CustomOptionPane.ERROR
                );

            } catch (Exception ex) {
                showNoirMessage(
                        dialog, null,
                        ex.getMessage(),
                        CustomOptionPane.ERROR
                );
            }
        });

        JPanel actions = new JPanel(
                new GridLayout(1, 2, 10, 0)
        );

        actions.setOpaque(false);
        actions.add(cancel);
        actions.add(confirm);
        body.add(actions, BorderLayout.SOUTH);

        // OPEN DIALOG

        dialog.setBody(body);
        dialog.getRootPane().setDefaultButton(confirm);
        dialog.pack();
        dialog.setSize(
                Math.max(620, dialog.getWidth()),
                dialog.getHeight()
        );

        dialog.open();
        return result[0];
    }


    /**
     * Creates the connection field.
     *
     * @param title title (<code>String</code>)
     * @param description description (<code>String</code>)
     * @param component component (<code>JComponent</code>)
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createConnectionField(
            String title,
            String description,
            JComponent component
    ) {

        JPanel panel = new JPanel(
                new BorderLayout(0, 6)
        );

        panel.setOpaque(false);
        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(NoirTheme.SUBTITLE_FONT);
        titleLabel.setForeground(NoirTheme.GOLD);
        JLabel descriptionLabel = new JLabel(description);
        descriptionLabel.setFont(NoirTheme.BODY_FONT);
        descriptionLabel.setForeground(NoirTheme.SECONDARY_TEXT);
        component.setPreferredSize(new Dimension(400, 38));
        panel.add(titleLabel, BorderLayout.NORTH);
        panel.add(component, BorderLayout.CENTER);
        panel.add(descriptionLabel, BorderLayout.SOUTH);

        panel.setMaximumSize(
                new Dimension(
                        Integer.MAX_VALUE,
                        panel.getPreferredSize().height
                )
        );

        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        return panel;
    }



    /**
     * Opens a settings dialog that allows the user to adjust various application settings.
     * Uses the same animated Noir dialog as the active match.
     */
    public void openSettings() {
        if (savingMenuSettings || isConnectionBusy()) return;
        ui.settings.SettingsDialog dialog = new ui.settings.SettingsDialog(
                this, menuSettings.getSettings(), this::saveMenuPreferences);
        dialog.setVisible(true);
    }

    /**
     * Performs the install menu preferences operation.
     *
     * @param titleBar title bar (<code>NoirTitleBar</code>)
     * @param resizer resizer (<code>NoirWindowResizer</code>)
     */
    private void installMenuPreferences(NoirTitleBar titleBar, NoirWindowResizer resizer) {
        JLayeredPane layeredPane = getLayeredPane();
        menuToasts = new NoirToastManager(layeredPane);
        layeredPane.add(menuBrightness, Integer.valueOf(500));
        Runnable resizeOverlay = () -> menuBrightness.setBounds(0, 0,
                layeredPane.getWidth(), layeredPane.getHeight());
        layeredPane.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentResized(java.awt.event.ComponentEvent e) {
                resizeOverlay.run();
            }
        });
        resizeOverlay.run();
        menuFullscreen = new NoirFullscreenManager(this, titleBar, resizer);
        menuFullscreen.setOnFullscreenChanged(enabled -> {
            if (changingMenuFullscreen) return;
            if (isConnectionBusy()) {
                suspendMenuFullscreen();
                return;
            }
            GameSettings current = menuSettings.getSettings();
            if (current.isFullscreen() != enabled) {
                current.setFullscreen(enabled);
                menuSettings.applySettings(current);
            }
        });
        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentShown(java.awt.event.ComponentEvent e) {
                if (isShowing() && !isConnectionBusy()) applyMenuPreferences();
            }
        });
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent e) {
                menuToasts.clear();
                menuMusic.stop();
            }
        });
    }

    /**
     * Applies the menu preferences.
     */
    private void applyMenuPreferences() {
        GameSettings current = menuSettings.getSettings();
        menuBrightness.setBrightness(current.getBrightness());
        animatedBackGround.setAmbientPreferences(current.getSoundVolume(), current.isMuted(), current.isMovementAnimations());
        menuSelector.setPreferences(current.getSoundVolume(), current.isMuted(), current.isMovementAnimations());
        detectiveIdentity.setAnimationsEnabled(current.isMovementAnimations());
        investigatorTools.setAnimationsEnabled(current.isMovementAnimations());
        menuSettings.applyCurrentSettings();
        if (isShowing() && !isConnectionBusy()) {
            changingMenuFullscreen = true;
            try {
                menuFullscreen.setFullscreen(current.isFullscreen());
            } finally {
                changingMenuFullscreen = false;
            }
        }
    }

    /**
     * Performs the suspend menu fullscreen operation.
     */
    private void suspendMenuFullscreen() {
        if (menuFullscreen == null || !menuFullscreen.isFullscreen()) return;
        changingMenuFullscreen = true;
        try {
            menuFullscreen.setFullscreen(false);
        } finally {
            changingMenuFullscreen = false;
        }
    }

    /**
     * Saves the menu preferences.
     */
    private void saveMenuPreferences() {
        applyMenuPreferences();
        GameSettings current = menuSettings.getSettings();
        savingMenuSettings = true;
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws Exception {
                ApplicationContext context = ApplicationContext.getInstance();
                var service = context.getSettingsService();
                var playerId = context.getLocalPlayerId();
                service.setInt(playerId, SettingKey.MUSIC_VOLUME, current.getMusicVolume());
                service.setInt(playerId, SettingKey.SOUND_EFFECTS_VOLUME, current.getSoundVolume());
                service.setBoolean(playerId, SettingKey.MUTE_AUDIO, current.isMuted());
                service.setInt(playerId, SettingKey.BRIGHTNESS, current.getBrightness());
                service.setBoolean(playerId, SettingKey.FULLSCREEN, current.isFullscreen());
                service.setBoolean(playerId, SettingKey.ANIMATIONS_ENABLED, current.isMovementAnimations());
                service.setBoolean(playerId, SettingKey.HIGHLIGHT_POSSIBLE_MOVES, current.isHighlightMoves());
                service.setString(playerId, SettingKey.DEFAULT_SERVER_ADDRESS, current.getServerAddress());
                service.setInt(playerId, SettingKey.DEFAULT_SERVER_PORT, current.getServerPort());
                String name = current.getPlayerName();
                if (!name.isBlank()) context.getProfileService().updateName(name);
                return null;
            }
            @Override protected void done() {
                savingMenuSettings = false;
                try {
                    get();
                    if (isShowing()) menuToasts.show(NoirToastManager.Type.SUCCESS,
                            "SETTINGS APPLIED", "Your investigation preferences have been saved.");
                } catch (Exception ex) {
                    utils.AppLog.error(MainScreen.class, "Could not synchronize settings with the database.", ex);
                    if (isShowing()) menuToasts.show(NoirToastManager.Type.WARNING,
                            "SETTINGS APPLIED LOCALLY", "Database synchronization may be incomplete.");
                }
            }
        }.execute();
    }

    /**
     * Opens the profile stats.
     */
    public void openProfileStats() {
        if (loadingProfile || isConnectionBusy()) return;
        loadingProfile = true;
        profileButton.setEnabled(false);
        new SwingWorker<ProfileData, Void>() {
            @Override protected ProfileData doInBackground() throws Exception {
                return ui.profile.ProfileStatistics.load("Investigator");
            }
            @Override protected void done() {
                loadingProfile = false;
                profileButton.setEnabled(true);
                if (!isShowing() || isConnectionBusy()) return;
                try {
                    ProfileDialog dialog = new ProfileDialog(
                            MainScreen.this,
                            get(),
                            loadProfilePicture(),
                            MainScreen.this::changeProfilePicture
                    );
                    dialog.setVisible(true);
                } catch (Exception ex) {
                    utils.AppLog.error(MainScreen.class, "Could not open the profile dialog.", ex);
                    menuToasts.show(NoirToastManager.Type.ERROR, "PROFILE UNAVAILABLE",
                            "Could not load your investigation statistics.");
                }
            }
        }.execute();
    }

    /**
     * Creates a custom-styled JButton for use in dialogs.
     *
     * @param text The text to display on the button.
     * @return A JButton with the specified text and custom styling.
     */
    private JButton createDialogButton(String text) {
        JButton button = new JButton(text);
        button.setBackground(AllThemes.GranateDM);
        button.setForeground(AllThemes.BeigeDM);
        button.setFont(AllFonts.GEORGIA_BOLD_14);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setBorder(BorderFactory.createEmptyBorder(10, 18, 10, 18));
        button.setOpaque(true);
        return button;
    }
    /**
     * Loads the user's profile picture from the specified path.
     * If the profile picture is not found, it loads a default profile picture.
     *
     * @return A BufferedImage representing the user's profile picture or the default picture.
     */
    private BufferedImage loadProfilePicture() {
        BufferedImage saved = readImage(PROFILE_PATH);
        if (saved != null) {
            return saved;
        }
        return readImage(DEFAULT_PROFILE_PATH);
    }
    /**
     * Reads an image from the specified path.
     *
     * @param path The path to the image file.
     * @return A BufferedImage representing the image, or null if the file is not found or cannot be read.
     */
    private BufferedImage readImage(Path path) {
        if (!Files.isRegularFile(path)) {
            return null;
        }
        try {
            return ImageIO.read(path.toFile());
        } catch (IOException ex) {
            System.err.println("Could not read image " + path + ": " + ex.getMessage());
            return null;
        }
    }
    /**
     * Opens a file chooser dialog to allow the user to select a new profile picture.
     * The selected image is resized if necessary and saved to the specified profile path.
     * If an error occurs during the process, an error message is displayed.
     */
    private void changeProfilePicture() {
        changeProfilePicture(this);
    }
    /**
     * Returns the result of the change profile picture operation.
     *
     * @param parent parent (<code>Component</code>)
     * @return the resulting <code>BufferedImage</code> value
     */
    private BufferedImage changeProfilePicture(Component parent) {

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Choose Profile Picture");
        chooser.setFileFilter(new FileNameExtensionFilter(
                "Image files (*.png, *.jpg, *.jpeg)",
                "png", "jpg", "jpeg"
        ));

        chooser.setAcceptAllFileFilterUsed(false);
        if (chooser.showOpenDialog(parent)
                != JFileChooser.APPROVE_OPTION) {
            return null;
        }
        try {
            BufferedImage selected =
                    ImageIO.read(chooser.getSelectedFile());
            if (selected == null) {
                throw new IOException(
                        "Unsupported or damaged image file."
                );
            }

            BufferedImage picture = resizeIfNecessary(selected, 512);
            Files.createDirectories(PROFILE_PATH.getParent());

            if (!ImageIO.write(
                    picture, "png", PROFILE_PATH.toFile()
            )) {
                throw new IOException(
                        "Could not save the profile image as PNG."
                );
            }

            // Refresh the main menu profile picture.
            profileButton.setPicture(picture);

            // Update the database asynchronously.
            new SwingWorker<Void, Void>() {

                @Override
                protected Void doInBackground() throws Exception {

                    ApplicationContext.getInstance()
                            .getProfileService()
                            .updateProfileImage(PROFILE_PATH);

                    return null;
                }

                @Override
                protected void done() {
                    try {
                        get();

                    } catch (Exception ex) {
                        showNoirMessage(
                                parent.isShowing()
                                        ? parent
                                        : MainScreen.this,
                                null,
                                "Picture saved locally, but JDBC "
                                        + "profile update failed: "
                                        + ex.getMessage(),
                                CustomOptionPane.ERROR
                        );
                    }
                }

            }.execute();

            // Return the picture to ProfileDialog.
            return picture;

        } catch (IOException | IllegalArgumentException ex) {

            showNoirMessage(
                    parent,
                    null,
                    "Could not update profile picture: "
                            + ex.getMessage(),
                    CustomOptionPane.ERROR
            );

            return null;
        }
    }
    /**
     * Resizes the given image if its width or height exceeds the specified maximum side length.
     * The aspect ratio of the image is preserved during resizing.
     *
     * @param source  The original BufferedImage to be resized.
     * @param maxSide The maximum allowed length for the width or height of the image.
     * @return A new BufferedImage that is resized if necessary, or the original image if no resizing is needed.
     */
    private BufferedImage resizeIfNecessary(BufferedImage source, int maxSide) {
        int originalWidth = source.getWidth();
        int originalHeight = source.getHeight();
        if (originalWidth <= maxSide && originalHeight <= maxSide) {
            return source;
        }

        double factor = Math.min((double) maxSide / originalWidth, (double) maxSide / originalHeight);
        int width = Math.max(1, (int) Math.round(originalWidth * factor));
        int height = Math.max(1, (int) Math.round(originalHeight * factor));
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = result.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g2.drawImage(source, 0, 0, width, height, null);
        g2.dispose();
        return result;
    }
    /**
     * Returns the result of the lobby listener operation.
     *
     * @param roster roster (<code>LobbyRoster</code>)
     * @param accepted accepted (<code>CompletableFuture&lt;Integer&gt;</code>)
     * @param name name (<code>String</code>)
     * @param computerName computer name (<code>String</code>)
     * @return the resulting <code>Client.Listener</code> value
     */
    private Client.Listener lobbyListener(LobbyRoster roster, CompletableFuture<Integer> accepted,
                                          String name, String computerName) {
        return new Client.Listener() {
            private int localID;
            private boolean authoritative;

            @Override public void onConnected(int id, boolean supportsLobbyState) {
                localID = id;
                authoritative = supportsLobbyState;
                if (!authoritative) {
                    roster.upsert(id, name, computerName);
                    accepted.complete(id);
                }
            }

            @Override public void onPlayerJoined(int id, String username, String computer) {
                if (!authoritative) roster.upsert(id, username, computer);
            }

            @Override public void onLobbyState(LobbyStatePacket packet) {
                roster.apply(packet, localID);
                accepted.complete(localID);
            }

            @Override public void onDisconnected() {
                roster.disconnect();
                accepted.completeExceptionally(new IOException("The server closed the connection."));
                SwingUtilities.invokeLater(() -> {
                    if (hostRoster!= roster && joinedRoster != roster) {
                        return;
                    }
                    if (visibleWinner != null) {
                        visibleWinner.dispose();
                    } else if (visibleGame != null) {
                        visibleGame.dispose();
                    } else if (visibleLobby != null) {
                        visibleLobby.dispose();
                    } else if (activeMatchLoading != null || pendingGameOver != null) {
                        releaseSession(() -> {
                            resetTransition();
                            MainScreen.this.setVisible(true);
                        });
                    }
                });
            }

            @Override public void onError(Exception error) {
                accepted.completeExceptionally(error);
            }
            @Override public boolean defersReady() { return true; }

            @Override public void onGameStarted(GameStartPacket packet) {
                if (!packet.isConfirmed()) return;
                MatchStart start = new MatchStart(roster, packet);
                SwingUtilities.invokeLater(() -> {
                    if (roster != hostRoster && roster != joinedRoster) return;
                    if (pendingStart != null || visibleGame != null || activeMatchLoading != null) return;
                    completedMatchId = null;
                    pendingGameOver = null;
                    roster.markMatchStarted();
                    if (lobbyRevealing || (visibleLobby == null && (hostingServer || joiningServer))) {
                        pendingStart = start;
                    } else {
                        beginMatchTransition(start);
                    }
                });
            }

            @Override
            public void onGameAction(GameActionPacket packet) {

                SwingUtilities.invokeLater(() -> {
                    if (roster != hostRoster && roster != joinedRoster) return;
                    if (packet.getActionType() == GameActionType.PLAYER_KICKED_AFK
                            && packet.getPlayerID() == localID) {
                        handleAfkKick(roster, packet.getX());
                        return;
                    }
                    if (pendingStart != null && pendingStart.roster() == roster) {
                        entranceActions.add(packet);
                    } else {
                        gameActionHandler.accept(packet);
                    }
                });
            }

            @Override public void onGameOverPacket(GameOverPacket result) {
                if (result.isPracticeMatch()) {
                    SwingUtilities.invokeLater(() -> acceptCompletedMatch(roster, result));
                    return;
                }
                AchievementRecoveryService recovery;
                UUID profileId;
                try {
                    ApplicationContext context = ApplicationContext.getInstance();
                    profileId = context.getLocalPlayerId();
                    recovery = context.getAchievementRecoveryService();
                    // Journal before revealing the results screen, so closing the
                    // window cannot normally lose an already-received reward.
                    recovery.enqueue(result, profileId, localID);
                } catch (Exception error) {
                    utils.AppLog.error(MainScreen.class, "Could not queue achievement match progression.", error);
                    SwingUtilities.invokeLater(() -> menuToasts.show(
                            NoirToastManager.Type.ERROR,
                            "PROGRESS NOT SAVED",
                            "The match result could not be stored for recovery."
                    ));
                    return;
                } finally {
                    // A storage failure must not prevent the normal winner transition.
                    SwingUtilities.invokeLater(() -> acceptCompletedMatch(roster, result));
                }

                // Keep the receiver free to process heartbeats and lobby replies during JDBC work.
                recovery.recoverAsync(profileId, report -> {
                    AchievementRecoveryService.logReport(report);
                    if (!report.complete()) {
                        SwingUtilities.invokeLater(() -> menuToasts.show(
                                NoirToastManager.Type.WARNING,
                                "PROGRESS PENDING",
                                "Your result is queued. Database synchronization will be retried."
                        ));
                    }
                });
            }

            @Override public void onLobbyReturn(LobbyReturnPacket packet) {
                SwingUtilities.invokeLater(() -> acceptLobbyReturn(roster, packet));
            }
        };
    }

    /** Accept one authoritative completion per match, including during loading. */
    private void acceptCompletedMatch(LobbyRoster roster, GameOverPacket result) {
        if (roster != hostRoster && roster != joinedRoster) return;
        Client client = roster == hostRoster ? hostClient : joinedClient;
        if (client == null && joiningServer && roster == joinedRoster && pendingStart != null
                && pendingStart.packet().getMatchId().equals(result.getMatchId())) {
            pendingGameOver = result;
            return;
        }
        if (client == null || !client.isConnected() || !result.isConfirmed()
                || result.getMatchId() == null
                || !result.getMatchId().equals(client.getCurrentMatchId())
                || result.getMatchId().equals(completedMatchId)) return;

        completedMatchId = result.getMatchId();
        pendingGameOver = result;
        if (visibleGame != null) showCompletedMatch(roster, client, result);
    }

    /**
     * Shows the completed match.
     *
     * @param roster roster (<code>LobbyRoster</code>)
     * @param client client (<code>Client</code>)
     * @param result result (<code>GameOverPacket</code>)
     */
    private void showCompletedMatch(LobbyRoster roster, Client client, GameOverPacket result) {
        if (visibleGame == null || visibleWinner != null) return;
        InGameScreen oldGame = visibleGame;
        Rectangle bounds = oldGame.getBounds();
        pendingGameOver = null;
        // Clear the identity BEFORE disposing: the game window's close listener
        // otherwise treats this as leaving the multiplayer session.
        visibleGame = null;
        if (activeMatchLoading != null) {
            activeMatchLoading.dispose();
            activeMatchLoading = null;
        }
        if (matchController != null) {
            matchController.close();
            matchController = null;
        }
        setGameActionHandler(null);
        oldGame.dispose();
        roster.setOnChanged(null);

        try {
            WinnerScreen winner = new WinnerScreen(result, client.getPlayerID(),
                    result.sessionEnded() ? null : () -> requestLobbyReturn(roster, client, result.getMatchId()));
            winner.setPublicReplay(oldGame.completedPublicReplay(result.getWinnerID()));
            visibleWinner = winner;
            winner.setBounds(bounds);
            winner.addWindowListener(new WindowAdapter() {
                @Override public void windowClosed(WindowEvent e) {
                    if (visibleWinner != winner) return;
                    // Closing the results window with X deliberately leaves the session.
                    visibleWinner = null;
                    releaseSession(() -> {
                        resetTransition();
                        MainScreen.this.setVisible(true);
                    });
                }
            });
            winner.setVisible(true);
        } catch (RuntimeException failure) {
            recoverCompletedSession(failure);
        }
    }

    /**
     * Performs the request lobby return operation.
     *
     * @param roster roster (<code>LobbyRoster</code>)
     * @param client client (<code>Client</code>)
     * @param matchId match ID (<code>UUID</code>)
     */
    private void requestLobbyReturn(LobbyRoster roster, Client client, UUID matchId) {
        WinnerScreen winner = visibleWinner;
        if (winner == null || !matchId.equals(completedMatchId)) return;
        CompletableFuture.runAsync(() -> client.requestLobbyReturn(matchId))
                .whenComplete((ignored, failure) -> SwingUtilities.invokeLater(() -> {
                    if (visibleWinner != winner || failure == null) return;
                    winner.setReturning(false);
                    showNoirMessage(winner, null, "Could not request a return to the lobby.",
                            CustomOptionPane.ERROR);
                }));
    }

    /**
     * Performs the accept lobby return operation.
     *
     * @param roster roster (<code>LobbyRoster</code>)
     * @param packet packet (<code>LobbyReturnPacket</code>)
     */
    private void acceptLobbyReturn(LobbyRoster roster, LobbyReturnPacket packet) {
        if (roster != hostRoster && roster != joinedRoster) return;
        if (completedMatchId == null || !completedMatchId.equals(packet.getMatchId())) return;
        if (packet.isRejected()) {
            if (visibleWinner != null) {
                visibleWinner.setReturning(false);
                showNoirMessage(visibleWinner, null, packet.getMessage(), CustomOptionPane.ERROR);
            }
            return;
        }
        if (!packet.isConfirmed() && !packet.isStatus()) return;
        roster.applyLobbyReturn(packet);
        if (!packet.isConfirmed() || visibleWinner == null) return;

        Client client = roster == hostRoster ? hostClient : joinedClient;
        if (client == null || !client.isConnected()) return;
        WinnerScreen winner = visibleWinner;
        Rectangle bounds = winner.getBounds();
        boolean host = roster == hostRoster;
        Runnable start = host ? () -> CompletableFuture.runAsync(() -> {
            try {
                client.startGame(roster.allowsSpectators(), roster.requestedBots(), roster.botDifficulty());
            } catch (IllegalStateException lostConnection) {
                // The disconnect callback owns the session shutdown.
            }
        }) : null;
        try {
            // No menu animation and no socket reconnect: reuse the same roster.
            LobbyScreen lobby = new LobbyScreen(roster, host, start, bounds);
            showLobby(lobby);
            lobbyRevealing = false;
            visibleWinner = null;
            winner.dispose();
        } catch (RuntimeException failure) {
            recoverCompletedSession(failure);
        }
    }

    /**
     * Performs the recover completed session operation.
     *
     * @param failure failure (<code>RuntimeException</code>)
     */
    private void recoverCompletedSession(RuntimeException failure) {
        utils.AppLog.error(MainScreen.class, "Recovering completed match session after a failure.", failure);
        WinnerScreen winner = visibleWinner;
        visibleWinner = null;
        if (winner != null) winner.dispose();
        LobbyScreen lobby = visibleLobby;
        visibleLobby = null;
        if (lobby != null) lobby.dispose();
        releaseSession(() -> {
            resetTransition();
            MainScreen.this.setVisible(true);
            showNoirMessage(MainScreen.this, null, "Unable to reopen the multiplayer session.",
                    CustomOptionPane.ERROR);
        });
    }

    /**
     * Opens the host lobby.
     *
     * @throws Exception if the operation reports this exception
     */
    private void openHostLobby() throws Exception {
        Rectangle bounds = getBounds();
        BufferedImage entranceFrame = AnimatedBackGround.captureWindow(this);
        suspendMenuFullscreen();
        Client client = hostClient;
        showLobby(new LobbyScreen(hostRoster, true, () -> CompletableFuture.runAsync(() -> {
            try {
                client.startGame(hostRoster.allowsSpectators(), hostRoster.requestedBots(), hostRoster.botDifficulty());
            } catch (IllegalStateException lostConnection) {
                // The disconnect callback restores the menu.
            }
        }), bounds, entranceFrame, this::finishLobbyReveal));
    }

    /**
     * Opens the joined lobby.
     *
     * @throws Exception if the operation reports this exception
     */
    private void openJoinedLobby() throws Exception {
        Rectangle bounds = getBounds();
        BufferedImage entranceFrame = AnimatedBackGround.captureWindow(this);
        suspendMenuFullscreen();
        showLobby(new LobbyScreen(joinedRoster, false, null, bounds, entranceFrame, this::finishLobbyReveal));
    }

    /**
     * Shows the lobby.
     *
     * @param screen screen (<code>LobbyScreen</code>)
     */
    private void showLobby(LobbyScreen screen) {
        visibleLobby = screen;
        lobbyRevealing = true;
        menuMusic.setMenuIntensity(.58f);
        screen.addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent e) {
                if (visibleLobby != screen) return;
                visibleLobby = null;
                releaseSession(() -> {
                    resetTransition();
                    MainScreen.this.setVisible(true);
                });
            }
        });
        menuToasts.clear();
        // Keep the old window intact until the overlay has revealed the new one.
    }

    /**
     * Finishes the lobby reveal.
     *
     * @param screen screen (<code>LobbyScreen</code>)
     */
    private void finishLobbyReveal(LobbyScreen screen) {
        if (visibleLobby != screen || !screen.isShowing()) return;
        lobbyRevealing = false;
        setVisible(false);
        animatedBackGround.stopPlayback();
        if (pendingStart != null) {
            beginMatchTransition(pendingStart);
        }
    }

    /**
     * Handles the AFK kick.
     *
     * @param roster roster (<code>LobbyRoster</code>)
     * @param missedTurns missed turns (<code>int</code>)
     */
    private void handleAfkKick(LobbyRoster roster, int missedTurns) {
        boolean preserveServer = roster == hostRoster && hostedLobby != null;

        // Detach window references before disposal so their windowClosed listeners
        // cannot trigger the normal host/server shutdown path.
        InGameScreen game = visibleGame;
        LobbyScreen lobby = visibleLobby;
        visibleGame = null;
        visibleLobby = null;
        roster.setOnChanged(null);

        releaseSession(preserveServer, () -> {
            resetTransition();
            MainScreen.this.setVisible(true);
            String message = "You were kicked for AFK after " + missedTurns
                    + " consecutive inactive turns.";
            if (preserveServer) {
                message += " Your server remains running for the other players. "
                        + "Keep this application open until they finish and disconnect.";
            }
            showNoirMessage(MainScreen.this, null, message, CustomOptionPane.WARNING);
        });

        if (game != null) game.dispose();
        if (lobby != null) lobby.dispose();
    }

    /** Socket shutdown may wait for a writer. Keep it off the Swing event thread. */
    private void releaseSession(Runnable whenClosed) {
        releaseSession(false, whenClosed);
    }

    /**
     * Performs the release session operation.
     *
     * @param preserveServer preserve server (<code>boolean</code>)
     * @param whenClosed when closed (<code>Runnable</code>)
     */
    private void releaseSession(boolean preserveServer, Runnable whenClosed) {
        completedMatchId = null;
        pendingGameOver = null;
        if (activeMatchLoading != null) {
            activeMatchLoading.dispose();
            activeMatchLoading = null;
        }
        WinnerScreen winner = visibleWinner;
        visibleWinner = null;
        if (winner != null) winner.dispose();

        if (matchController != null) {
            matchController.close();
            matchController = null;
        }

        setGameActionHandler(null);
        clearPendingEntrance();
        lobbyRevealing = false;
        animationFinished = false;
        connectionFinished = false;
        pendingLobbyAction = null;
        animatedBackGround.stopPlayback();

        Client host = hostClient;
        Client guest = joinedClient;

        LobbyControl server = preserveServer ? null : hostedLobby;

        hostClient = null;
        joinedClient = null;
        if (!preserveServer) hostedLobby = null;
        hostRoster = null;
        joinedRoster = null;
        hostingServer = true;
        CompletableFuture.runAsync(() -> {
            if (guest != null) guest.disconnect();
            if (host != null) host.disconnect();
            if (server != null) server.close();
        }).whenComplete((ignored, failure) -> SwingUtilities.invokeLater(() -> {
            hostingServer = false;
            joiningServer = false;
            whenClosed.run();
        }));
    }

    /**
     * Clears the pending entrance.
     */
    private void clearPendingEntrance() {
        pendingStart = null;
        entranceActions.clear();
    }

    /**
     * Starts the transition.
     */
    private void startTransition() {
        clearPendingEntrance();
        animationFinished = false;
        connectionFinished = false;
        pendingLobbyAction = null;

        menuToasts.clear();
        animatedBackGround.playCinematicTransition(() -> connectionFinished, () -> {
            animationFinished = true;
            checkTransition();
        });
        setMenuVisible(false);
    }
    /**
     * Performs the connection ready operation.
     *
     * @param openLobby open lobby (<code>Runnable</code>)
     */
    private void connectionReady(Runnable openLobby){
        connectionFinished = true;
        pendingLobbyAction = openLobby;

        checkTransition();
    }

    /**
     * Checks the transition.
     */
    private void checkTransition(){
        if (!animationFinished || !connectionFinished) {
            return;
        }
        if (pendingLobbyAction == null) {
            return;
        }
        Runnable action = pendingLobbyAction;
        pendingLobbyAction = null;
        action.run();
    }

    /**
     * Resets the transition.
     */
    private void resetTransition() {

        animationFinished = false;
        connectionFinished = false;
        pendingLobbyAction = null;

        animatedBackGround.showStill(NORMAL_BACKGROUND);
        menuMusic.setMenuIntensity(1f);
        menuMusic.resume();
        menuMusic.playMenuMusic();

        setMenuVisible(true);
        profileButton.setPicture(loadProfilePicture());
        if (isShowing()) applyMenuPreferences();
    }


    /**
     * Performs the transition failed operation.
     * Delegates to <code>releaseSession</code>.
     *
     * @param message message (<code>String</code>)
     */
    private void transitionFailed(String message) {

        releaseSession(() -> {
            setCursor(Cursor.getDefaultCursor());
            resetTransition();
            showNoirMessage(this, null, message, CustomOptionPane.ERROR);
        });
    }

    /**
     * Reports whether connection busy applies.
     *
     * @return whether connection busy applies
     */
    private boolean isConnectionBusy() {
        return hostingServer
                || joiningServer
                || (hostedLobby != null && hostedLobby.isRunning())
                || (hostClient != null && hostClient.isConnected())
                || (joinedClient != null && joinedClient.isConnected());
    }
    /**
     * Sets the menu visible.
     *
     * @param visible visible (<code>boolean</code>)
     */
    private void setMenuVisible(boolean visible) {

        for (JPanel panel : menuPanels) {
            panel.setVisible(visible);
        }

        animatedBackGround.revalidate();
        animatedBackGround.repaint();
    }

    /**
     * Entry point for <code>MainScreen</code>.
     * Delegates to <code>app.Main.main</code>.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {

        app.Main.main(args);
    }

    /**
     * Builds the board using the seats captured at the start of the match.
     *
     * @param start confirmed deal and its original participant snapshot
     */
    private void beginMatchTransition(MatchStart start) {
        LobbyRoster roster = start.roster();
        GameStartPacket packet = start.packet();
        if (visibleLobby == null || visibleGame != null || visibleWinner != null || !packet.isConfirmed()) return;
        if (roster != hostRoster && roster != joinedRoster) return;
        Client client = roster == hostRoster ? hostClient : joinedClient;
        if (client == null || !client.isConnected()) return;

        LobbyScreen previousLobby = visibleLobby;
        Rectangle matchBounds = previousLobby.getBounds();
        ui.noir.MatchLoadingScreen candidate = null;
        try {
            candidate = new ui.noir.MatchLoadingScreen(previousLobby);
            candidate.open();
        } catch (RuntimeException ex) {
            // A visual effect must never prevent a confirmed match from starting.
            if (candidate != null) candidate.dispose();
            candidate = null;
            utils.AppLog.error(MainScreen.class, "Match intro effect failed; starting without it.", ex);
        }
        final ui.noir.MatchLoadingScreen loading = candidate;
        activeMatchLoading = loading;
        List<GameActionPacket> pendingActions = new ArrayList<>();
        if (pendingStart == start) pendingActions.addAll(entranceActions);
        clearPendingEntrance();
        setGameActionHandler(pendingActions::add);
        visibleLobby = null;
        previousLobby.dispose();

        // Allow Swing to paint the loading screen before constructing the board.
        Timer transition = new Timer(loading == null ? 0 : 180, event -> {
            try {
                // A disconnect may already have released this session during the delay.
                if (roster != hostRoster && roster != joinedRoster) {
                    if (loading != null) loading.dispose();
                    return;
                }
                if (!client.isConnected() || roster.isDisconnected()) {
                    throw new IllegalStateException("The server closed the connection.");
                }
                InGameScreen screen = createGameScreen(start, client);
                visibleGame = screen;
                screen.addWindowListener(new WindowAdapter() {
                    @Override public void windowClosed(WindowEvent e) {
                        if (visibleGame != screen) return;
                        if (loading != null) loading.dispose();
                        visibleGame = null;
                        roster.setOnChanged(null);
                        releaseSession(() -> {
                            resetTransition();
                            MainScreen.this.setVisible(true);
                        });
                    }
                });

                // Replay actions that arrived while the loading screen was opening.
                screen.setBounds(matchBounds);
                screen.setVisible(true);
                if (loading != null) {
                    loading.setBounds(screen.getBounds());
                    loading.toFront();
                }
                for (GameActionPacket action : pendingActions) gameActionHandler.accept(action);
                pendingActions.clear();
                if (pendingGameOver != null && pendingGameOver.getMatchId().equals(packet.getMatchId())) {
                    showCompletedMatch(roster, client, pendingGameOver);
                } else {
                    PlayableMatchController openingController = matchController;
                    Runnable playDeal = () -> {
                        if (visibleGame == screen && matchController == openingController && openingController != null) {
                            openingController.playOpeningDeal();
                        }
                    };
                    if (loading != null && loading.isDisplayable()) {
                        loading.addWindowListener(new WindowAdapter() {
                            @Override public void windowClosed(WindowEvent e) {
                                SwingUtilities.invokeLater(playDeal);
                            }
                        });
                        loading.finish();
                    } else {
                        SwingUtilities.invokeLater(playDeal);
                    }
                }
            } catch (RuntimeException ex) {
                utils.AppLog.error(MainScreen.class, "Could not open the match screen.", ex);
                if (loading != null) loading.dispose();
                InGameScreen failedScreen = visibleGame;
                visibleGame = null;
                if (failedScreen != null) failedScreen.dispose();
                roster.setOnChanged(null);
                releaseSession(() -> {
                    resetTransition();
                    MainScreen.this.setVisible(true);
                    showNoirMessage(MainScreen.this, null,
                            ex.getMessage(), CustomOptionPane.ERROR);
                });
            }
        });
        transition.setRepeats(false);
        transition.start();
    }

    /**
     * Initializes the easter eggs.
     */
    private void initializeEasterEggs() {

        easterEggManager = new EasterEggManager(
                this,
                () -> !hostingServer
                        && !joiningServer
                        && visibleLobby == null
                        && visibleGame == null
        );
        int[] konamiCode = {

                KeyEvent.VK_UP,
                KeyEvent.VK_UP,

                KeyEvent.VK_DOWN,
                KeyEvent.VK_DOWN,

                KeyEvent.VK_LEFT,
                KeyEvent.VK_RIGHT,

                KeyEvent.VK_LEFT,
                KeyEvent.VK_RIGHT,

                KeyEvent.VK_B,
                KeyEvent.VK_A
        };
        easterEggManager.register(
                new KeySequenceTrigger(
                        konamiCode,
                        3000,
                        () -> SwingUtilities.invokeLater(
                                () -> recordLoreDiscovery(
                                        this,
                                        LoreDiscovery.CLASSIFIED_FILES,
                                        () -> new SecretDossierDialog(this).open()))));


        addWindowFocusListener(new WindowAdapter() {

            @Override
            public void windowLostFocus(WindowEvent e) {
                easterEggManager.reset();
            }
        });

        addWindowListener(new WindowAdapter() {

            @Override
            public void windowClosed(WindowEvent e) {
                easterEggManager.close();
            }
        });

        EasterEgg.Effects.MenuEasterEggs.register(this, easterEggManager);
        easterEggManager.install();
    }


    private InGameScreen createGameScreen(MatchStart start, Client client) {
        LobbyRoster roster = start.roster();
        GameStartPacket packet = start.packet();
        List<LobbyRoster.Entry> members = start.members();

        if (members.size() < 2 || members.size() > 4) {
            throw new IllegalStateException(
                    "Invalid number of players."
            );
        }

        // 2. Load the available characters.

        List<Actor> actors = GameSetup.createActors();
        Game game = new Game();

        // 3. Define the starting positions.

        int[][] startPositions = {
                {0, 5},
                {22, 5},
                {22, 15},
                {0, 16}
        };

        RawPiece[] pieces = new RawPiece[members.size()];

        // 4. Convert lobby members into game players.

        for (int i = 0; i < members.size(); i++) {
            LobbyRoster.Entry member = members.get(i);
            if (member.character() < 0
                    || member.character() >= actors.size()
                    || member.slot() < 0
                    || member.slot() >= startPositions.length) {
                throw new IllegalStateException(
                        "Invalid character or slot assignment."
                );
            }

            Actor actor = actors.get(member.character());
            Player player = new Player(
                    actor,
                    new ArrayList<>(),
                    member.playerID(),
                    member.name()
            );

            // Preserve the server-assigned player ID.

            player.setPlayerID(member.playerID());
            game.addPlayer(player);

            int[] position = startPositions[member.slot()];

            pieces[i] = new RawPiece(
                    player.getPiece(),
                    position[0],
                    position[1]
            );
        }

        // 5. Initialize the board.

        BoardLayout board = new BoardLayout(
                BoardLayout.GRID_ROWS,
                BoardLayout.GRID_COLUMNS,
                BoardFactory.createRawRooms(),
                pieces
        );

        // 6. Initialize the player's empty card hand.

        PlayersHandsRendererHeader[] headers = {
                new PlayersHandsRendererHeader(Actor.class, 0),
                new PlayersHandsRendererHeader(Weapon.class, 0),
                new PlayersHandsRendererHeader(Room.class, 0)
        };

        PlayersCardsRenderer hand =
                new PlayersCardsRenderer(
                        headers,
                        new Object[0]
                );

        // 7. Identify the local player.

        String localPlayer = members.stream()
                .filter(member -> member.playerID() == client.getPlayerID())
                .map(LobbyRoster.Entry::name)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Local player not found in the lobby."
                ));

        // 8. Initialize multiplayer chat.

        List<String> playerNames = members.stream()
                .map(LobbyRoster.Entry::name)
                .toList();
        Chat chat = new Chat(playerNames, localPlayer);
        chat.bind(client);

        // 9. Retrieve the local game history.

        GameHistory history = game.getGameHistory();

        // 10. Construct the game screen.

        InGameScreen screen = new InGameScreen(
                board,
                actors,
                hand,
                chat,
                history,
                roster
        );

        // Initialize the network match controller.

        matchController = new PlayableMatchController(
                game,
                client,
                screen,
                board,
                hand,
                chat
        );

        setGameActionHandler(matchController::handleGameAction);
        matchController.initializeMatch(packet);
        screen.bindNetworkConnection(client);

        return screen;
    }


    /**
     * Records the lore discovery.
     *
     * @param owner owner (<code>Window</code>)
     * @param discovery discovery (<code>LoreDiscovery</code>)
     * @param onSuccess on success (<code>Runnable</code>)
     */
    private void recordLoreDiscovery(
            Window owner,
            LoreDiscovery discovery,
            Runnable onSuccess
    ) {
        if (loreDiscoveryPending) {
            return;
        }
        loreDiscoveryPending = true;

        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                loreManager.discover(discovery);
                return null;
            }

            @Override
            protected void done() {

                loreDiscoveryPending = false;
                if (!owner.isShowing()) {
                    return;
                }

                try {
                    get();
                    onSuccess.run();

                } catch (Exception exception) {
                    utils.AppLog.error(MainScreen.class, "Could not record the lore discovery.", exception);
                    NoirMessageDialog.showMessage(owner, "ARCHIVE ERROR",
                            "Investigation progress could not be saved. Please try again.", NoirMessageDialog.Type.ERROR);
                }
            }

        }.execute();
    }


    /**
     * Sets the game action handler.
     * Updates <code>gameActionHandler</code>.
     *
     * @param handler handler (<code>Consumer&lt;GameActionPacket&gt;</code>)
     */
    private void setGameActionHandler(
            Consumer<GameActionPacket> handler
    ) {
        gameActionHandler = handler != null ? handler : packet -> {};}
}


/**
 * Represents the data record for connection result.
 * @param ip IP (<code>String</code>)
 * @param port port (<code>int</code>)
 * @param hostname hostname (<code>String</code>)
 */
record ConnectionResult(
        String ip,
        int port,
        String hostname,
        boolean bluetooth
){}
/**
 * A record to represent a setting option and its corresponding value.
 *
 * @param option The name of the setting option.
 * @param value  The value associated with the setting option.
 */
record Settings(String option, Object value) {
    /**
     * Converts this value to array.
     *
     * @param settings settings (<code>Settings[]</code>)
     * @return the resulting <code>Object[][]</code> value
     */
    public static Object[][] toArray(Settings[] settings) {
        Object[][] result = new Object[settings.length][2];
        for (int i = 0; i < settings.length; i++) {
            result[i][0] = settings[i].option();
            result[i][1] = settings[i].value();
        }
        return result;
    }
}
/**
 * A record to encapsulate the details of a hosted session, including the lobby control, client, and player ID.
 *
 * @param lobby    The LobbyControl instance managing the hosted game.
 * @param client   The Client instance representing the host's connection.
 * @param playerId The unique identifier for the host player.
 */
record HostedSession(LobbyControl lobby, Client client, int playerId){};
