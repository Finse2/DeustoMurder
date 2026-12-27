// En esta clase ha colaborado ChatGPT.
package ui.match.inGameScreen;

import game.replay.PublicReplay;

import ui.audio.MusicManager;
import EasterEgg.Triggers.CaffeineRoomTracker;
import ui.lobby.LobbyRoster;
import game.history.GameHistory;
import game.turns.RoundManager;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.InputEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import administration.AdminService;
import app.ApplicationContext;
import EasterEgg.Effects.RootTerminalDialog;
import java.util.Optional;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import javax.swing.*;
import model.Actor;
import model.Player;
import model.Room;
import model.Weapon;
import ui.TurnTransitionOverlay;
import ui.chat.Chat;
import ui.chat.ChatRenderer;
import ui.match.AccusationCard;
import ui.match.BoardLayout;
import ui.match.PlayerTokenRenderer;
import ui.noir.*;
import ui.profile.ProfileData;
import ui.profile.ProfileDialog;
import ui.settings.GameSettings;
import ui.settings.SettingsDialog;
import ui.settings.SettingsManager;
import java.util.function.Consumer;
import utils.AllFonts;
import utils.AllPaths.DefaultCardModels.ActorsData;
import utils.AllThemes;
import ui.curtain.NoirCurtainPanel;
import model.Card;

/**
 * Contenedor principal de la partida. El tablero se muestra dentro de un
 * JScrollPane y permite zoom y desplazamiento horizontal y vertical.
 */
public final class InGameScreen extends JFrame {
    private final PublicReplay publicReplay = new PublicReplay();
    public void recordPublicReplay(PublicReplay.Event event, int actor, int current, List<PublicReplay.Piece> pieces) {
        // Presentation must never break an authoritative match on malformed data.
        try { publicReplay.record(event, actor, current, pieces); }
        catch (IllegalArgumentException ex) { System.err.println("[REPLAY] " + ex.getMessage()); }
    }
    public List<PublicReplay.Frame> publicReplaySnapshot() { return publicReplay.snapshot(); }
    public List<PublicReplay.Frame> completedPublicReplay(int winnerId) {
        List<PublicReplay.Frame> frames = publicReplay.snapshot();
        if (!frames.isEmpty()) publicReplay.record(PublicReplay.Event.FINISHED, winnerId, -1, frames.getLast().pieces());
        return publicReplay.snapshot();
    }


    private final CaffeineRoomTracker caffeineRoomTracker = new CaffeineRoomTracker();

    /** Record a confirmed local-player movement, without affecting gameplay. */
    public void recordCaffeineRoomEntry(String origin, String destination) {
        recordCaffeineRoomEntry(origin, destination, true);
    }

    /** Silent replay rebuilds the streak when restoring an offline save. */
    public void recordCaffeineRoomEntry(String origin, String destination, boolean announce) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> recordCaffeineRoomEntry(origin, destination, announce));
            return;
        }
        if (caffeineRoomTracker.recordEntry(origin, destination) && announce) {
            showNotification(NoirToastManager.Type.SUCCESS, "CAFFEINE PROTOCOL",
                    "5/5 coffee breaks. Maximum caffeine reached. The compiler is now a suspect.");
        }
    }



    /** Offline exit stored as <code>Runnable</code>. */
    private Runnable offlineExit;
    /** Loading profile stored as <code>boolean</code>. */
    private boolean loadingProfile;
    /** Network ping timer stored as <code>Timer</code>. */
    private Timer networkPingTimer;
    /** Root panel stored as <code>JPanel</code>. */
    private JPanel rootPanel;
    /** Game row panel stored as <code>JPanel</code>. */
    private JPanel gameRowPanel;
    /** Players column panel stored as <code>JPanel</code>. */
    private JPanel playersColumnPanel;
    /** Logo panel stored as <code>JPanel</code>. */
    private JPanel logoPanel;
    /** Players panel stored as <code>JPanel</code>. */
    private JPanel playersPanel;
    /** Right column panel stored as <code>JPanel</code>. */
    private JPanel rightColumnPanel;
    /** Controls panel stored as <code>JPanel</code>. */
    private JPanel controlsPanel;
    /** History chat panel stored as <code>NoirSplitPane</code>. */
    private NoirSplitPane historyChatPanel;
    /** Footer panel stored as <code>JPanel</code>. */
    private JPanel footerPanel;
    /** Hand panel stored as <code>JPanel</code>. */
    private JPanel handPanel;
    /** Panel jugadores stored as <code>JPanel</code>. */
    private JPanel panelJugadores;
    /** Evidence scroll pane stored as <code>JScrollPane</code>. */
    private JScrollPane evidenceScrollPane;
    /** Sidebar scroll pane stored as <code>JScrollPane</code>. */
    private JScrollPane sidebarScrollPane;
    /** Responsive timer stored as <code>Timer</code>. */
    private final Timer responsiveTimer = new Timer(90, e -> applyResponsiveLayout());
    /** Music manager stored as <code>MusicManager</code>. */
    private final MusicManager musicManager = MusicManager.getInstance();
    /** Brightness overlay stored as <code>NoirBrightnessOverlay</code>. */
    private final NoirBrightnessOverlay brightnessOverlay =
            new NoirBrightnessOverlay();

    // Visible content of the named regions.
    /** Board stored as <code>BoardLayout</code>. */
    private final BoardLayout board;
    /** Actors stored as <code>List&lt;Actor&gt;</code>. */
    private final List<Actor> actors;
    /** Chat renderer stored as <code>ChatRenderer</code>. */
    private final ChatRenderer chatRenderer;
    /** History panel stored as <code>GameHistoryPanel</code>. */
    private final GameHistoryPanel historyPanel;
    /** Actions panel stored as <code>GameActionsPanel</code>. */
    private final GameActionsPanel actionsPanel;
    /** Board scroll pane stored as <code>JScrollPane</code>. */
    private JScrollPane boardScrollPane;
    /** Board layer stored as <code>JLayeredPane</code>. */
    private JLayeredPane boardLayer;
    /** Evidence flight stored as <code>EvidenceFlightOverlay</code>. */
    private EvidenceFlightOverlay evidenceFlight;
    private final TableEnvelope solutionEnvelope = new TableEnvelope();
    private OpeningDealOverlay openingDeal;
    private boolean openingDealPlayed;
    private boolean openingDealPending;
    private boolean publicCluesReady;
    private Runnable openingDealFinished;
    private Component concealedOpeningHand;
    /** Curtain panel stored as <code>NoirCurtainPanel</code>. */
    private final NoirCurtainPanel curtainPanel = new NoirCurtainPanel();
    /** Toast manager stored as <code>NoirToastManager</code>. */
    private NoirToastManager toastManager;
    /** Turn transition overlay stored as <code>TurnTransitionOverlay</code>. */
    private final TurnTransitionOverlay turnTransitionOverlay = new TurnTransitionOverlay();
    /** Dice roll panel stored as <code>DiceRollPanel</code>. */
    private final DiceRollPanel diceRollPanel;
    /** Board canvas stored as <code>JPanel</code>. */
    private JPanel boardCanvas;
    /** Title bar stored as <code>NoirTitleBar</code>. */
    private NoirTitleBar titleBar;
    /** Window resizer stored as <code>NoirWindowResizer</code>. */
    private NoirWindowResizer windowResizer;
    /** Fullscreen manager stored as <code>NoirFullscreenManager</code>. */
    private NoirFullscreenManager fullscreenManager;

    /** Gap stored as <code>int</code>. */
    private static final int GAP = 8;
    /** Left column width stored as <code>int</code>. */
    private static final int LEFT_COLUMN_WIDTH = 240;
    /** Right column width stored as <code>int</code>. */
    private static final int RIGHT_COLUMN_WIDTH = 360;
    /** Header height stored as <code>int</code>. */
    private static final int HEADER_HEIGHT = 125;
    /** Control height stored as <code>int</code>. */
    private static final int CONTROL_HEIGHT = 72;
    /** Hand height stored as <code>int</code>. */
    private static final int HAND_HEIGHT = 270;

    /** Connection panel stored as <code>NoirConnectionPanel</code>. */
    private final NoirConnectionPanel connectionPanel = new NoirConnectionPanel();

    /** Zoom stored as <code>double</code>. */
    private double zoom = 1.0;
    /** Zoom label stored as <code>JLabel</code>. */
    private final JLabel zoomLabel = new JLabel("100%");
    /** Base tile size stored as <code>int</code>. */
    private int baseTileSize = 25;
    /** Settings manager stored as <code>SettingsManager</code>. */
    private final SettingsManager settingsManager = SettingsManager.getInstance();
    /** Game settings stored as <code>GameSettings</code>. */
    private final GameSettings gameSettings = settingsManager.getSettings();
    /** Settings listener stored as <code>Consumer&lt;GameSettings&gt;</code>. */
    private final Consumer<GameSettings> settingsListener = this::applyManagedSettings;
    /** Settings registered stored as <code>boolean</code>. */
    private boolean settingsRegistered;

    /** Roster stored as <code>LobbyRoster</code>. */
    private LobbyRoster roster;
    /** Player count label stored as <code>JLabel</code>. */
    private JLabel playerCountLabel;
    /** Players title label stored as <code>JLabel</code>. */
    private JLabel playersTitleLabel;
    /** Connected players stored as <code>int</code>. */
    private int connectedPlayers;
    /** Active player name stored as <code>String</code>. */
    private String activePlayerName;

    /** Player list panel stored as <code>JPanel</code>. */
    private JPanel playerListPanel;
    /** Turn hud stored as <code>TurnHUD</code>. */
    private final TurnHUD turnHUD = new TurnHUD();

    /** Evidence count label stored as <code>JLabel</code>. */
    private final JLabel evidenceCountLabel =
            new JLabel("0 cards");

    /** Red terminal command stored as <code>String</code>. */
    private static final String RED_TERMINAL_COMMAND = "/RedTerminalStartCodeEris";

    /** Red terminal user stored as <code>String</code>. */
    private static final String RED_TERMINAL_USER = "Eris";

    /** Red terminal open stored as <code>boolean</code>. */
    private boolean redTerminalOpen;

// PUBLIC CLUES

    /** Public clues stored as <code>List&lt;Card&gt;</code>. */
    private List<Card> publicClues = List.of();

    /** In-window animation of the public evidence stack. */
    private EvidenceStackOverlay evidenceStackOverlay;

    /** Animated face-down deck containing only the public evidence count. */
    private final EvidenceDeckButton cluesButton = new EvidenceDeckButton();

    /**
     * Creates a new <code>InGameScreen</code>.
     *
     * @param board board (<code>BoardLayout</code>)
     * @param actors actors (<code>List&lt;Actor&gt;</code>)
     * @param hand hand (<code>JComponent</code>)
     * @param roster roster (<code>LobbyRoster</code>)
     */
    public InGameScreen(BoardLayout board, List<Actor> actors,
                        JComponent hand, LobbyRoster roster) {
        this(board, actors, hand, createDefaultChat(actors),
                new GameHistory(), roster);
    }

    /**
     * Creates a new <code>InGameScreen</code>.
     *
     * @param board board (<code>BoardLayout</code>)
     * @param actors actors (<code>List&lt;Actor&gt;</code>)
     * @param hand hand (<code>JComponent</code>)
     */
    public InGameScreen(BoardLayout board, List<Actor> actors,
                        JComponent hand) {
        this(board, actors, hand, new LobbyRoster());
    }

    /**
     * Creates a new <code>InGameScreen</code>.
     *
     * @param board board (<code>BoardLayout</code>)
     * @param actors actors (<code>List&lt;Actor&gt;</code>)
     * @param hand hand (<code>JComponent</code>)
     * @param chat chat (<code>Chat</code>)
     * @param roster roster (<code>LobbyRoster</code>)
     */
    public InGameScreen(BoardLayout board, List<Actor> actors,
                        JComponent hand, Chat chat, LobbyRoster roster) {
        this(board, actors, hand, chat, new GameHistory(), roster);
    }

    /** Vincula la pantalla al historial real de una partida cuando está disponible. */
    public InGameScreen(BoardLayout board, List<Actor> actors,
                        JComponent hand, Chat chat,
                        GameHistory history, LobbyRoster roster) {

        this.board = Objects.requireNonNull(board);
        this.actors = Objects.requireNonNull(actors);
        this.roster = Objects.requireNonNull(roster);

        Map<String, Color> playerColors = actors.stream()
                .collect(Collectors.toMap(
                        Actor::getName,
                        Actor::getColor,
                        (left, right) -> left
                ));

        this.chatRenderer = new ChatRenderer(chat, playerColors);
        this.chatRenderer.setLocalCommandHandler(this::handleLocalChatCommand);
        this.historyPanel = new GameHistoryPanel(history, actors);
        this.historyPanel.bindTurnHUD(turnHUD, 60);
        this.actionsPanel = new GameActionsPanel();

        this.diceRollPanel = actionsPanel.getDiceRollPanel();
        diceRollPanel.setVisible(false);
        actionsPanel.setOnDiceRequested(() -> diceRollPanel.prepareRoll());

        configureWindow();

        defineScreenPanels(hand);

        assembleScreenPanels();

        installTitleBar();

        windowResizer = new NoirWindowResizer(this);

        getRootPane().putClientProperty(
                NoirFullscreenManager.BORDERLESS_PROPERTY,
                Boolean.TRUE
        );

        installFullscreenManager();
        installResponsiveLayout();
        installBrightnessOverlay();
        applyGameplaySettings();

        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowOpened(java.awt.event.WindowEvent event) {
                if (!settingsRegistered) {
                    settingsRegistered = true;
                    settingsManager.addSettingsListener(settingsListener);
                    settingsManager.applyCurrentSettings();
                    musicManager.playInvestigationMusic();
                }
                if (offlineExit == null) SwingUtilities.invokeLater(() ->
                        historyChatPanel.setDividerLocation(0.30));
            }
        });

        SwingUtilities.invokeLater(
                this::fitBoardToViewport
        );
    }

    /**
     * Applies the display settings.
     */
    private void applyDisplaySettings() {

        // BRIGHTNESS

        brightnessOverlay.setBrightness(
                gameSettings.getBrightness()
        );

        // FULLSCREEN

        if (fullscreenManager != null
                && fullscreenManager.isFullscreen() != gameSettings.isFullscreen()) {

            fullscreenManager.setFullscreen(
                    gameSettings.isFullscreen()
            );
        }

        revalidate();
        repaint();
    }

    /**
     * Applies the gameplay settings.
     */
    private void applyGameplaySettings() {

        // HIGHLIGHT POSSIBLE MOVES

        board.setHighlightMovesEnabled(
                gameSettings.isHighlightMoves()
        );

        // MOVEMENT ANIMATIONS

        board.setMovementAnimationsEnabled(
                gameSettings.isMovementAnimations()
        );
        if (!gameSettings.isMovementAnimations() && openingDealPending) skipOpeningDeal();

        board.repaint();
    }

    /**
     * Creates the default chat.
     *
     * @param actors actors (<code>List&lt;Actor&gt;</code>)
     * @return the resulting <code>Chat</code> value
     */
    private static Chat createDefaultChat(List<Actor> actors) {
        List<String> names = actors.stream()
                .map(Actor::getName)
                .collect(Collectors.toList());

        String currentPlayer = actors.isEmpty()
                ? "Jugador"
                : actors.get(0).getName();

        return new Chat(names, currentPlayer);
    }

    /**
     * Performs the install fullscreen manager operation.
     */
    private void installFullscreenManager() {

        fullscreenManager = new NoirFullscreenManager(
                this,
                titleBar,
                windowResizer
        );

        fullscreenManager.setOnFullscreenChanged(enabled -> {

            gameSettings.setFullscreen(enabled);
            GameSettings current = settingsManager.getSettings();
            if (current.isFullscreen() != enabled) {
                current.setFullscreen(enabled);
                settingsManager.applySettings(current);
            }

            SwingUtilities.invokeLater(
                    this::fitBoardToViewport
            );

            if (enabled) {

                showNotification(
                        NoirToastManager.Type.INFO,
                        "FULLSCREEN ENABLED",
                        "Press F11 or Escape to exit."
                );
            }
        });

    }

    /**
     * Performs the install brightness overlay operation.
     */
    private void installBrightnessOverlay() {

        JLayeredPane layeredPane =
                getRootPane().getLayeredPane();

        layeredPane.add(
                brightnessOverlay,
                Integer.valueOf(500)
        );

        brightnessOverlay.setBounds(
                0,
                0,
                layeredPane.getWidth(),
                layeredPane.getHeight()
        );

        layeredPane.addComponentListener(
                new ComponentAdapter() {

                    @Override
                    public void componentResized(
                            ComponentEvent event
                    ) {

                        brightnessOverlay.setBounds(
                                0,
                                0,
                                layeredPane.getWidth(),
                                layeredPane.getHeight()
                        );
                    }
                }
        );

        brightnessOverlay.setBrightness(
                gameSettings.getBrightness()
        );
    }

    /** Window settings, independent of the screen's panel hierarchy. */
    private void configureWindow() {

        setUndecorated(true);

        setDefaultCloseOperation(
                JFrame.DO_NOTHING_ON_CLOSE
        );

        addWindowListener(
                new java.awt.event.WindowAdapter() {

                    @Override
                    public void windowClosing(
                            java.awt.event.WindowEvent event
                    ) {

                        exitGame();
                    }
                }
        );

        UIManager.put(
                "ToolTip.background",
                NoirTheme.PANEL
        );

        UIManager.put(
                "ToolTip.foreground",
                NoirTheme.TEXT
        );

        UIManager.put(
                "ToolTip.font",
                new Font("Arial", Font.PLAIN, 12)
        );

        UIManager.put(
                "ToolTip.border",
                BorderFactory.createCompoundBorder(

                        BorderFactory.createLineBorder(
                                NoirTheme.GOLD
                        ),

                        BorderFactory.createEmptyBorder(
                                6, 10, 6, 10
                        )
                )
        );

        setTitle("DeustoMurder");
        setSize(1500, 900);
        setMinimumSize(new Dimension(1000, 650));
        setLocationRelativeTo(null);
    }

    /**
     * Performs the install title bar operation.
     */
    private void installTitleBar() {

        Container originalContent = getContentPane();

        // NEW WINDOW CONTAINER

        JPanel windowContainer = new JPanel(
                new BorderLayout()
        );

        windowContainer.setBackground(
                NoirTheme.BACKGROUND
        );

        windowContainer.setBorder(
                BorderFactory.createLineBorder(
                        NoirTheme.BORDER,
                        1
                )
        );

        // CUSTOM TITLE BAR

        titleBar = new NoirTitleBar(
                this,
                "DeustoMurder | The Investigation",
                this::exitGame
        );

        setContentPane(windowContainer);

        windowContainer.add(
                titleBar,
                BorderLayout.NORTH
        );

        // EXISTING GAME INTERFACE

        windowContainer.add(
                originalContent,
                BorderLayout.CENTER
        );

        revalidate();

        repaint();
    }

    /**
     * STEP 1 - DEFINE AREAS.
     * Each field represents one specific section of the screen.
     * Nothing is positioned in the parent layout here.
     */
    private void defineScreenPanels(JComponent hand) {
        // Entire window.
        rootPanel = new WoodTablePanel(new BorderLayout(GAP, GAP), false);
        rootPanel.setName("area.root");
        rootPanel.setBackground(InvestigationSkin.INK);
        rootPanel.setBorder(BorderFactory.createEmptyBorder(GAP, GAP, GAP, GAP));

        // Main horizontal row (players | board | sidebar).
        gameRowPanel = new JPanel(new BorderLayout(GAP, 0));
        gameRowPanel.setName("area.mainRow");
        gameRowPanel.setOpaque(false);

        defineLeftColumn();
        defineBoardLayer();
        defineRightColumn();
        defineFooter(hand);

        styleSectionPanel(logoPanel);
        styleSectionPanel(playersPanel);
        styleSectionPanel(controlsPanel);
        styleSectionPanel(historyPanel);
        styleSectionPanel(chatRenderer);
        styleSectionPanel(actionsPanel);
        boardScrollPane.setBorder(InvestigationSkin.frame(5));
    }

    /** Builds the left column: logo above the player list. */
    private void defineLeftColumn() {
        // LEFT: logo above the player list.
        playersColumnPanel = new JPanel(new BorderLayout(0, GAP));
        playersColumnPanel.setName("area.leftColumn");
        playersColumnPanel.setOpaque(false);
        playersColumnPanel.setPreferredSize(new Dimension(LEFT_COLUMN_WIDTH, 0));

        logoPanel = createDeustoLogoPanel();
        logoPanel.setName("area.logo");
        logoPanel.setBackground(AllThemes.AzulOscuroDM);
        logoPanel.setPreferredSize(new Dimension(0, HEADER_HEIGHT));

        playersPanel = createPlayersPanel();
        playersPanel.setName("area.players");
    }

    /** Builds the board layer with its overlays and the toast manager. */
    private void defineBoardLayer() {
        // CENTER: the board and its own scrollable viewport.
        boardScrollPane = createBoardScrollPane();
        WoodTablePanel tableSurface = new WoodTablePanel(new BorderLayout(), true);
        tableSurface.add(boardScrollPane, BorderLayout.CENTER);
        JPanel envelopeArea = new JPanel(new GridBagLayout());
        envelopeArea.setOpaque(false);
        envelopeArea.setPreferredSize(new Dimension(112, 0));
        envelopeArea.add(solutionEnvelope);
        tableSurface.add(envelopeArea, BorderLayout.EAST);
        boardLayer = new JLayeredPane() {

            @Override
            public void doLayout() {

                tableSurface.setBounds(0, 0, getWidth(), getHeight());

                curtainPanel.setBounds(
                        0, 0, getWidth(), getHeight()
                );

                diceRollPanel.setBounds(
                        0, 0, getWidth(), getHeight()
                );

                turnTransitionOverlay.setBounds(
                        0, 0, getWidth(), getHeight()
                );
            }
        };

        boardLayer.setOpaque(false);

        boardLayer.setName("area.boardAndDice");

        boardLayer.add(
                tableSurface,
                JLayeredPane.DEFAULT_LAYER
        );

        boardLayer.add(
                curtainPanel,
                Integer.valueOf(50)
        );

        boardLayer.add(
                diceRollPanel,
                JLayeredPane.PALETTE_LAYER
        );

        boardLayer.add(
                turnTransitionOverlay,
                JLayeredPane.MODAL_LAYER
        );

        toastManager = new NoirToastManager(boardLayer);
        toastManager.setBlockedBy(diceRollPanel, turnTransitionOverlay);
    }

    /** Builds the right column: header controls, history and chat. */
    private void defineRightColumn() {
        // RIGHT: top controls, with the history and chat below.
        rightColumnPanel = new ResponsiveSidebar();
        rightColumnPanel.setName("area.rightColumn");
        rightColumnPanel.setOpaque(false);
        rightColumnPanel.setPreferredSize(new Dimension(RIGHT_COLUMN_WIDTH, 650));

        controlsPanel = createHeaderControlsPanel();
        controlsPanel.setName("area.headerControls");
        controlsPanel.setBackground(InvestigationSkin.PANEL);
        controlsPanel.setPreferredSize(new Dimension(RIGHT_COLUMN_WIDTH, CONTROL_HEIGHT));

        historyPanel.setName("area.history");

        chatRenderer.setName("area.chat");

// MINIMUM PANEL DIMENSIONS

        historyPanel.setMinimumSize(
                new Dimension(0, 170)
        );

        chatRenderer.setMinimumSize(
                new Dimension(0, 200)
        );

        // ADJUSTABLE HISTORY AND CHAT

        historyChatPanel = new NoirSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                historyPanel,
                chatRenderer
        );

        historyChatPanel.setName(
                "area.historyAndChat"
        );

        historyChatPanel.setMinimumSize(
                new Dimension(0, 380)
        );

        historyChatPanel.setResizeWeight(0.30);
    }

    /** Builds the footer: the player's cards and the game actions. */
    private void defineFooter(JComponent hand) {
        // BOTTOM: the player's cards on the left and game actions on the right.
        footerPanel = new JPanel(new BorderLayout(GAP, 0));
        footerPanel.setName("area.footer");
        footerPanel.setOpaque(false);

        handPanel = new JPanel(new BorderLayout());
        handPanel.setName("area.hand");
        handPanel.setOpaque(true);
        handPanel.setBackground(InvestigationSkin.PANEL);
        handPanel.setPreferredSize(new Dimension(0, HAND_HEIGHT));
        evidenceScrollPane = new JScrollPane(hand,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        styleResponsiveScroll(evidenceScrollPane);
        handPanel.add(evidenceScrollPane, BorderLayout.CENTER);
        handPanel.add(
                createEvidenceHeader(),
                BorderLayout.NORTH
        );
        handPanel.setBorder(
                InvestigationSkin.frame(8)
        );

        actionsPanel.setName("area.actions");
        actionsPanel.setPreferredSize(
                new Dimension(RIGHT_COLUMN_WIDTH, 254)
        );

        actionsPanel.setMinimumSize(
                new Dimension(260, 246)
        );
    }

    /**
     * Represents the responsive sidebar.
     * Extends <code>JPanel</code>.
     * Implements <code>Scrollable</code>.
     */
    private static final class ResponsiveSidebar extends JPanel implements Scrollable {
        /**
         * Creates a new <code>ResponsiveSidebar</code>.
         */
        ResponsiveSidebar() { super(new BorderLayout(0, GAP)); }
        /**
         * Returns the preferred scrollable viewport size.
         * Delegates to <code>getPreferredSize</code>.
         *
         * @return the preferred scrollable viewport size
         */
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        /**
         * Returns the scrollable unit increment.
         *
         * @param r r (<code>Rectangle</code>)
         * @param orientation orientation (<code>int</code>)
         * @param direction direction (<code>int</code>)
         * @return the scrollable unit increment
         */
        public int getScrollableUnitIncrement(Rectangle r, int orientation, int direction) { return 20; }
        /**
         * Returns the scrollable block increment.
         * Delegates to <code>Math.max</code>.
         *
         * @param r r (<code>Rectangle</code>)
         * @param orientation orientation (<code>int</code>)
         * @param direction direction (<code>int</code>)
         * @return the scrollable block increment
         */
        public int getScrollableBlockIncrement(Rectangle r, int orientation, int direction) {
            return Math.max(20, (orientation == SwingConstants.VERTICAL ? r.height : r.width) - 20);
        }
        /**
         * Returns the scrollable tracks viewport width.
         *
         * @return the scrollable tracks viewport width
         */
        public boolean getScrollableTracksViewportWidth() { return true; }
        /**
         * Returns the scrollable tracks viewport height.
         *
         * @return the scrollable tracks viewport height
         */
        public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof JViewport viewport
                    && viewport.getHeight() >= getPreferredSize().height;
        }
    }

    /**
     * Performs the style responsive scroll operation.
     *
     * @param scroll scroll (<code>JScrollPane</code>)
     */
    private void styleResponsiveScroll(JScrollPane scroll) {
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUI(new NoirScrollBarUI());
        scroll.getHorizontalScrollBar().setUI(new NoirScrollBarUI());
        scroll.getVerticalScrollBar().setPreferredSize(new Dimension(10, 10));
        scroll.getHorizontalScrollBar().setPreferredSize(new Dimension(10, 10));
        scroll.getVerticalScrollBar().setUnitIncrement(20);
        scroll.getHorizontalScrollBar().setUnitIncrement(20);
    }

    /**
     * Performs the install responsive layout operation.
     */
    private void installResponsiveLayout() {
        responsiveTimer.setRepeats(false);
        rootPanel.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent event) {
                responsiveTimer.restart();
            }
        });
        SwingUtilities.invokeLater(this::applyResponsiveLayout);
    }

    /**
     * Applies the responsive layout.
     */
    private void applyResponsiveLayout() {
        int width = rootPanel.getWidth();
        int height = rootPanel.getHeight();
        if (width <= 0 || height <= 0) return;

        int left = Math.max(195, Math.min(252, width * 15 / 100));
        int right = Math.max(290, Math.min(405, width * 23 / 100));
        int handHeight = height >= 780 ? 270 : Math.max(190, height * 30 / 100);
        int logoHeight = height < 750 ? 85 : 125;
        int controlsHeight = offlineExit != null ? 118 : height < 750 ? 62 : 72;

        playersColumnPanel.setPreferredSize(new Dimension(left, 0));
        logoPanel.setPreferredSize(new Dimension(left, logoHeight));
        handPanel.setPreferredSize(new Dimension(0, handHeight));
        controlsPanel.setPreferredSize(new Dimension(right - 10, controlsHeight));
        actionsPanel.setPreferredSize(new Dimension(right - 10, 254));
        sidebarScrollPane.setPreferredSize(new Dimension(right, 0));
        rightColumnPanel.setPreferredSize(new Dimension(right - 10,
                Math.max(710, height - GAP * 2)));
        rootPanel.revalidate();
        rootPanel.repaint();
        SwingUtilities.invokeLater(this::fitBoardToViewport);
    }

    /**
     * Creates the evidence header.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createEvidenceHeader() {

        JPanel header = new JPanel(new BorderLayout(8, 0));

        header.setOpaque(false);

        JLabel title = InvestigationSkin.sectionLabel("YOUR EVIDENCE");

        title.setFont(InvestigationSkin.HEADING);
        title.setForeground(InvestigationSkin.IVORY);

        JLabel subtitle = new JLabel("Private evidence"
        );

        subtitle.setFont(NoirTheme.SUBTITLE_FONT);
        subtitle.setForeground(NoirTheme.SECONDARY_TEXT);

        header.add(title, BorderLayout.WEST);

        evidenceCountLabel.setFont(new Font("Arial", Font.BOLD, 12)
        );

        evidenceCountLabel.setForeground(NoirTheme.GOLD);

        JPanel information = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));

        information.setOpaque(false);

        // PUBLIC CLUES BUTTON

        cluesButton.setPreferredSize(new Dimension(155, 44)
        );

        cluesButton.setToolTipText(
                "Desplegar las cartas públicas de la investigación"
        );

        cluesButton.setEnabled(false);

        cluesButton.addActionListener(event -> toggleEvidenceStack());

        // HEADER COMPONENTS

        information.add(subtitle);

        information.add(evidenceCountLabel);

        information.add(cluesButton);

        header.add(information, BorderLayout.EAST);

        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, InvestigationSkin.EDGE),
                BorderFactory.createEmptyBorder(0, 4, 4, 4)));
        return header;
    }

    /**
     * Sets the public clues.
     *
     * @param cards cards (<code>List&lt;Card&gt;</code>)
     */
    public void setPublicClues(List<Card> cards) {
        if (!SwingUtilities.isEventDispatchThread()) {
            List<Card> snapshot = List.copyOf(cards);
            SwingUtilities.invokeLater(() -> setPublicClues(snapshot));
            return;
        }

        publicClues = List.copyOf(cards);
        cluesButton.setClueCount(publicClues.size());
        cluesButton.setSelected(false);
        publicCluesReady = true;
        cluesButton.setEnabled(!openingDealPending);

        cluesButton.setToolTipText("Desplegar " + publicClues.size() + " pistas públicas");

        closeEvidenceStack();
    }

    /** Unfolds the cards from the actual deck, inside the existing game window. */
    private void toggleEvidenceStack() {
        if (openingDealPending) return;
        if (evidenceStackOverlay != null) {
            evidenceStackOverlay.toggle();
            return;
        }
        if (!cluesButton.isEnabled() || !cluesButton.isShowing()) return;
        evidenceStackOverlay = new EvidenceStackOverlay(
                getLayeredPane(), cluesButton, publicClues,
                settingsManager.isMovementAnimations(),
                () -> evidenceStackOverlay = null);
        evidenceStackOverlay.open();
    }

    /** Stops any running deck animation and removes its layer. */
    private void closeEvidenceStack() {
        if (evidenceStackOverlay != null) {
            evidenceStackOverlay.close();
            evidenceStackOverlay = null;
        }
    }

    /**
     * Shows the turn transition.
     *
     * @param playerName player name (<code>String</code>)
     */
    public void showTurnTransition(String playerName) {
        closeEvidenceStack();

        String localPlayer = chatRenderer
                .getChat()
                .getLocalPlayer();

        boolean localTurn = Objects.equals(
                playerName,
                localPlayer
        );

        turnTransitionOverlay.showTurn(
                playerName,
                localTurn
        );
    }

    /**
     * Stops the turn transition.
     * Delegates to <code>turnTransitionOverlay.stop</code>.
     */
    public void stopTurnTransition() {
        turnTransitionOverlay.stop();
    }

    /**
     * Reports whether turn transition active applies.
     * Delegates to <code>turnTransitionOverlay.isVisible</code>.
     *
     * @return whether turn transition active applies
     */
    public boolean isTurnTransitionActive() {

        return turnTransitionOverlay.isVisible();
    }

    /**
     * STEP 2 - POSITION AREAS.
     */
    private void assembleScreenPanels() {
        // LEFT COLUMN

        playersColumnPanel.add(playersPanel, BorderLayout.CENTER);

        rightColumnPanel.add(controlsPanel, BorderLayout.NORTH);
        rightColumnPanel.add(historyChatPanel, BorderLayout.CENTER);
        rightColumnPanel.add(actionsPanel, BorderLayout.SOUTH);

        // MAIN ROW
        gameRowPanel.add(playersColumnPanel, BorderLayout.WEST);
        JPanel boardSection = new JPanel(
                new BorderLayout(0, 4)
        );

        boardSection.setOpaque(false);

        boardSection.add(boardLayer, BorderLayout.CENTER);
        JPanel boardToolbar = new JPanel(new BorderLayout());

        boardToolbar.setOpaque(false);

        boardToolbar.add(createBoardControls(), BorderLayout.NORTH);
        boardToolbar.add(createBoardLegend(), BorderLayout.SOUTH);

        boardSection.add(boardToolbar, BorderLayout.SOUTH);

        gameRowPanel.add(boardSection, BorderLayout.CENTER);

        // BOTTOM ROW
        footerPanel.add(handPanel, BorderLayout.CENTER);

        // WHOLE SCREEN
        JPanel mainContent = new JPanel(
                new BorderLayout(0, GAP)
        );

        mainContent.setOpaque(false);

        mainContent.add(gameRowPanel, BorderLayout.CENTER);
        mainContent.add(footerPanel, BorderLayout.SOUTH);

        rootPanel.add(mainContent, BorderLayout.CENTER);
        sidebarScrollPane = new JScrollPane(rightColumnPanel,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        styleResponsiveScroll(sidebarScrollPane);
        rootPanel.add(sidebarScrollPane, BorderLayout.EAST);

        setContentPane(rootPanel);

    }

    /** Reuse the complete investigation UI for a local session, before showing it. */
    public JButton configureOffline(Runnable save, Runnable quit) {
        if (!SwingUtilities.isEventDispatchThread() || isVisible() || offlineExit != null) {
            throw new IllegalStateException("Configure offline mode once, before showing the window, on the EDT.");
        }
        Objects.requireNonNull(save);
        offlineExit = Objects.requireNonNull(quit);
        gameRowPanel.remove(playersColumnPanel);
        historyChatPanel.setTopComponent(null);
        historyChatPanel.setBottomComponent(null);
        rightColumnPanel.remove(historyChatPanel);
        rightColumnPanel.add(historyPanel, BorderLayout.CENTER);
        rightColumnPanel.remove(controlsPanel);
        Container oldHudParent = turnHUD.getParent();
        if (oldHudParent != null) oldHudParent.remove(turnHUD);
        JPanel localHeader = new JPanel(new BorderLayout(0, GAP));
        localHeader.setOpaque(false);
        controlsPanel.setLayout(new GridLayout(2, 2, 6, 6));
        controlsPanel.setPreferredSize(new Dimension(RIGHT_COLUMN_WIDTH, 118));
        JButton saveButton = InvestigationSkin.command("SAVE", "Archive case", "clues", null, save);
        controlsPanel.add(saveButton, 1);
        localHeader.add(controlsPanel, BorderLayout.NORTH);
        localHeader.add(turnHUD, BorderLayout.CENTER);
        rightColumnPanel.add(localHeader, BorderLayout.NORTH);
        connectionPanel.setVisible(false);
        setTitle("DeustoMurder | Solo Investigation");
        rootPanel.revalidate();
        rootPanel.repaint();
        return saveButton;
    }

    /**
     * Updates the evidence count.
     *
     * @param count count (<code>int</code>)
     */
    public void updateEvidenceCount(int count) {

        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(
                    () -> updateEvidenceCount(count)
            );
            return;
        }

        evidenceCountLabel.setText(
                count + (count == 1 ? " card" : " cards")
        );
    }

    /**
     * Creates the image button.
     *
     * @param path path (<code>String</code>)
     * @param buttonWidth button width (<code>int</code>)
     * @param buttonHeight button height (<code>int</code>)
     * @param imageWidth image width (<code>int</code>)
     * @param imageHeight image height (<code>int</code>)
     * @return the resulting <code>JButton</code> value
     */
    private JButton createImageButton(
            String path,
            int buttonWidth,
            int buttonHeight,
            int imageWidth,
            int imageHeight
    ) {

        JButton button = new JButton();

        try {

            BufferedImage original = ImageIO.read(
                    utils.AppPaths.resolve(path).toFile()
            );

            if (original == null) {
                throw new IOException("Invalid image: " + path);
            }

            double scale = Math.min(
                    (double) imageWidth / original.getWidth(),
                    (double) imageHeight / original.getHeight()
            );

            int width = Math.max(1,
                    (int) Math.round(original.getWidth() * scale));

            int height = Math.max(1,
                    (int) Math.round(original.getHeight() * scale));

            BufferedImage resized = new BufferedImage(
                    width,
                    height,
                    BufferedImage.TYPE_INT_ARGB
            );

            Graphics2D g2 = resized.createGraphics();

            g2.setRenderingHint(
                    RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BICUBIC
            );

            g2.setRenderingHint(
                    RenderingHints.KEY_RENDERING,
                    RenderingHints.VALUE_RENDER_QUALITY
            );

            g2.drawImage(original, 0, 0, width, height, null);
            g2.dispose();

            button.setIcon(new ImageIcon(resized));

        } catch (IOException e) {
            utils.AppLog.error(InGameScreen.class, "Could not load a button icon.", e);
            button.setText("?");
        }

        button.setPreferredSize(
                new Dimension(buttonWidth, buttonHeight)
        );

        button.setMargin(new Insets(0, 0, 0, 0));
        button.setBorder(BorderFactory.createEmptyBorder());

        button.setHorizontalAlignment(SwingConstants.CENTER);
        button.setVerticalAlignment(SwingConstants.CENTER);

        button.setOpaque(false);
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);

        button.setCursor(
                Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        );

        return button;
    }

    /** The top-right control area: profile, settings and quit. */
    private JPanel createHeaderControlsPanel() {

        JPanel header = new JPanel(
                new GridLayout(1, 3, 6, 0)
        );

        header.setOpaque(false);

        BufferedImage portrait =
                ui.profile.ProfileStatistics.loadPortrait();

        if (portrait != null) {
            portrait = resizeIfNecessary(portrait, 160);
        }

        header.add(InvestigationSkin.command(
                "PROFILE",
                "Case file",
                "profile",
                portrait,
                this::openProfileStats
        ));

        header.add(InvestigationSkin.command(
                "SETTINGS",
                "Preferences",
                "settings",
                null,
                this::openSettings
        ));

        header.add(InvestigationSkin.command(
                "QUIT",
                "Leave game",
                "quit",
                null,
                this::exitGame
        ));

        return header;
    }

    /**
     * Shows the notification.
     *
     * @param type type (<code>NoirToastManager.Type</code>)
     * @param title title (<code>String</code>)
     * @param message message (<code>String</code>)
     */
    public void showNotification(
            NoirToastManager.Type type,
            String title,
            String message
    ) {

        if (toastManager != null) {

            toastManager.show(
                    type,
                    title,
                    message
            );
        }
    }

    /** Prepare before showing the window. Only the hand renderer is concealed. */
    public boolean prepareOpeningDeal(Runnable finished) {
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("Opening deal preparation must run on the EDT");
        }
        if (openingDealPlayed || openingDealPending || !gameSettings.isMovementAnimations()) return false;
        openingDealPending = true;
        openingDealFinished = Objects.requireNonNull(finished);
        Component view = evidenceScrollPane.getViewport().getView();
        if (view != null && view.isVisible()) {
            concealedOpeningHand = view;
            view.setVisible(false);
        }
        cluesButton.setEnabled(false);
        closeEvidenceStack();
        return true;
    }

    public boolean isOpeningDealPending() { return openingDealPending; }

    /** Present the already-dealt cards; only counts and player IDs reach this overlay. */
    public void playOpeningDeal(List<Integer> playerIds, int localId, int cardsPerPlayer, int publicCount) {
        if (!SwingUtilities.isEventDispatchThread()) {
            List<Integer> snapshot = List.copyOf(playerIds);
            SwingUtilities.invokeLater(() -> playOpeningDeal(snapshot, localId, cardsPerPlayer, publicCount));
            return;
        }
        if (!openingDealPending || openingDeal != null) return;
        if (!isShowing() || !gameSettings.isMovementAnimations() || cardsPerPlayer <= 0
                || playerIds.isEmpty() || publicCount < 0) {
            finishOpeningDeal();
            return;
        }
        validate();
        // Use the entire window, not the board viewport: hand/deck are outside the board.
        JLayeredPane layer = getLayeredPane();
        if (layer.getWidth() < 100 || layer.getHeight() < 100) {
            finishOpeningDeal();
            return;
        }
        try {
            openingDeal = new OpeningDealOverlay(layer, List.copyOf(playerIds), cardsPerPlayer, publicCount,
                    () -> { Point p = openingPoint(solutionEnvelope); return new Point(p.x, p.y - 78); },
                    () -> openingPoint(solutionEnvelope),
                    this::openingCluePoint,
                    id -> id == localId ? openingPoint(handPanel) : openingPlayerPoint(id),
                    solutionEnvelope, this::finishOpeningDeal);
            openingDeal.start();
        } catch (RuntimeException failure) {
            // Fail open: presentation must never strand a live match with disabled controls.
            java.util.logging.Logger.getLogger(InGameScreen.class.getName()).log(
                    java.util.logging.Level.WARNING, "Opening deal animation skipped", failure);
            skipOpeningDeal();
        }
    }

    private Point openingPoint(Component component) {
        return SwingUtilities.convertPoint(component,
                new Point(component.getWidth() / 2, component.getHeight() / 2), getLayeredPane());
    }

    private Point openingCluePoint() {
        double scale = Math.min(cluesButton.getWidth() / 155.0, cluesButton.getHeight() / 44.0);
        int x = (int) Math.round((cluesButton.getWidth() - 155 * scale) / 2 + 65 * scale);
        return SwingUtilities.convertPoint(cluesButton, x, cluesButton.getHeight() / 2, getLayeredPane());
    }

    private Point openingPlayerPoint(int playerId) {
        Point point = board.findPlayerFocusPointById(playerId);
        return point == null ? null : SwingUtilities.convertPoint(board, point, getLayeredPane());
    }

    /** Skip when animation is disabled or a time-sensitive server interaction takes priority. */
    public void skipOpeningDeal() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::skipOpeningDeal);
            return;
        }
        if (openingDeal != null) openingDeal.cancel();
        else if (openingDealPending) finishOpeningDeal();
    }

    private void finishOpeningDeal() {
        openingDeal = null;
        if (!openingDealPending) return;
        openingDealPending = false;
        openingDealPlayed = true;
        solutionEnvelope.setOpening(0);
        if (concealedOpeningHand != null) {
            concealedOpeningHand.setVisible(true);
            concealedOpeningHand = null;
        }
        cluesButton.setEnabled(publicCluesReady);
        evidenceScrollPane.revalidate();
        evidenceScrollPane.repaint();
        Runnable finished = openingDealFinished;
        openingDealFinished = null;
        if (finished != null) finished.run();
    }

    private void cancelOpeningDeal() {
        // Disposal restores the renderer but must not restart a clock or enable actions.
        openingDealFinished = null;
        skipOpeningDeal();
    }

    /** Public transfers pass null; only the investigator receives an actual card. */
    public boolean animateRefutation(int refuterId, int investigatorId, Card privateCard,
                                     Runnable completed) {
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("Evidence animation must run on the EDT");
        }
        if (openingDealPending) skipOpeningDeal();
        if (!isShowing() || boardLayer == null || boardLayer.getWidth() < 80
                || boardLayer.getHeight() < 80 || !gameSettings.isMovementAnimations()) return false;
        cancelEvidenceFlight();
        evidenceFlight = new EvidenceFlightOverlay(boardLayer,
                () -> evidencePoint(refuterId), () -> evidencePoint(investigatorId), privateCard, () -> {
            evidenceFlight = null;
            if (completed != null) completed.run();
        });
        evidenceFlight.start();
        return true;
    }

    /**
     * Returns the result of the evidence point operation.
     *
     * @param playerId player ID (<code>int</code>)
     * @return the resulting <code>Point</code> value
     */
    private Point evidencePoint(int playerId) {
        Point point = board.findPlayerFocusPointById(playerId);
        return point == null ? null : SwingUtilities.convertPoint(board, point, boardLayer);
    }

    /**
     * Cancels the evidence flight.
     */
    private void cancelEvidenceFlight() {
        if (evidenceFlight != null) {
            evidenceFlight.cancel();
            evidenceFlight = null;
        }
    }

    /**
     * Clears the notifications.
     */
    public void clearNotifications() {

        if (toastManager != null) {

            toastManager.clear();
        }
    }

    /** Logo de Deusto en la esquina superior izquierda, adaptado al tamaño del panel. */
    private JPanel createDeustoLogoPanel() {

        Image logo = loadDeustoLogo();

        return new JPanel() {

            @Override
            protected void paintComponent(Graphics g) {

                super.paintComponent(g);

                if (logo == null) {
                    return;
                }

                Graphics2D g2 = (Graphics2D) g.create();

                // Rendering quality
                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                g2.setRenderingHint(
                        RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BICUBIC
                );

                g2.setRenderingHint(
                        RenderingHints.KEY_RENDERING,
                        RenderingHints.VALUE_RENDER_QUALITY
                );

                // Original image dimensions
                int imageWidth = logo.getWidth(null);
                int imageHeight = logo.getHeight(null);

                if (imageWidth <= 0 || imageHeight <= 0) {
                    g2.dispose();
                    return;
                }

                // Available space
                Insets insets = getInsets();

                int availableWidth = Math.max(1,
                        getWidth() - insets.left - insets.right - 8);

                int availableHeight = Math.max(1,
                        getHeight() - insets.top - insets.bottom - 8);

                // Preserve aspect ratio
                double scale = Math.min(
                        (double) availableWidth / imageWidth,
                        (double) availableHeight / imageHeight
                );

                int width = Math.max(1,
                        (int) Math.round(imageWidth * scale));

                int height = Math.max(1,
                        (int) Math.round(imageHeight * scale));

                // Center image
                int x = (getWidth() - width) / 2;
                int y = (getHeight() - height) / 2;

                // Draw logo
                g2.drawImage(logo, x, y, width, height, this);

                g2.dispose();
            }
        };
    }

    /**
     * Loads the deusto logo.
     *
     * @return the resulting <code>Image</code> value
     */
    private static Image loadDeustoLogo() {

        try {
            return ImageIO.read(
                    utils.AppPaths.resolve("innerProy/ressources/deustomurder_logo.png").toFile()
            );

        } catch (IOException e) {
            utils.AppLog.error(InGameScreen.class, "Could not load the DeustoMurder logo.", e);
            return null;
        }
    }
    /** Botones de cabecera: esquinas redondeadas y contorno contrastado. */
    private static final class HeaderButton extends JButton {

        /** Exit stored as <code>boolean</code>. */
        private final boolean exit;
        /** Hovered stored as <code>boolean</code>. */
        private boolean hovered;

        /**
         * Creates a new <code>HeaderButton</code>.
         *
         * @param label label (<code>String</code>)
         * @param width width (<code>int</code>)
         * @param exit exit (<code>boolean</code>)
         */
        private HeaderButton(String label, int width, boolean exit) {
            super(label);
            this.exit = exit;
            setPreferredSize(new Dimension(width, 50));
            setFont(AllFonts.GEORGIA_BOLD_18);
            setForeground(new Color(243, 246, 247));
            setHorizontalAlignment(SwingConstants.CENTER);
            setVerticalAlignment(SwingConstants.CENTER);
            setFocusPainted(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent event) { hovered = true; repaint(); }
                @Override public void mouseExited(MouseEvent event) { hovered = false; repaint(); }
            });
        }

        /**
         * Paints the component.
         *
         * @param graphics graphics (<code>Graphics</code>)
         */
        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setColor(hovered ? AllThemes.AzulVerdosoDM : AllThemes.AzulOscuro2DM);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g.fillRoundRect(2, 2, getWidth() - 5, getHeight() - 5, 16, 16);
            g.setColor(AllThemes.AzulClaroDM);
            g.setStroke(new BasicStroke(2f));
            g.drawRoundRect(2, 2, getWidth() - 5, getHeight() - 5, 16, 16);
            g.dispose();

            super.paintComponent(graphics);
            if (exit) {
                Graphics2D icon = (Graphics2D) graphics.create();
                icon.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                        RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                icon.setColor(getForeground());
                icon.setFont(AllFonts.SANS_SERIF_BOLD_23);
                FontMetrics metrics = icon.getFontMetrics();
                int baseline = (getHeight() - metrics.getHeight()) / 2 + metrics.getAscent();
                icon.drawString("X", 13, baseline);
                icon.dispose();
            }
        }
    }

    /**
     * Creates the board control.
     * Delegates to <code>InvestigationSkin.compact</code>.
     *
     * @param text text (<code>String</code>)
     * @return the resulting <code>JButton</code> value
     */
    private JButton createBoardControl(String text) {
        return InvestigationSkin.compact(text);
    }

    /**
     * Creates the board controls.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createBoardControls() {

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.CENTER, 7, 3));

        controls.setOpaque(false);

        JButton zoomOut = createBoardControl("-");
        JButton zoomIn = createBoardControl("+");
        JButton resetZoom = createBoardControl("Fit Board");
        JLabel boardTitle = new JLabel("THE INVESTIGATION");
        boardTitle.setFont(new Font("Georgia", Font.BOLD, 12));
        boardTitle.setForeground(InvestigationSkin.GOLD);
        controls.add(boardTitle);

        zoomLabel.setForeground(NoirTheme.GOLD);
        zoomLabel.setFont(new Font("Georgia", Font.BOLD, 12));
        zoomLabel.setHorizontalAlignment(SwingConstants.CENTER);
        zoomLabel.setPreferredSize(new Dimension(55, 28));

        zoomOut.addActionListener(e -> changeBoardZoom(zoom / 1.15));

        zoomIn.addActionListener(e -> changeBoardZoom(zoom * 1.15));

        resetZoom.addActionListener(e -> changeBoardZoom(1.0));

        controls.add(zoomOut);
        controls.add(zoomLabel);
        controls.add(zoomIn);
        controls.add(resetZoom);

        return controls;
    }

    /**
     * Creates the legend item.
     *
     * @param text text (<code>String</code>)
     * @param color color (<code>Color</code>)
     * @return the resulting <code>JComponent</code> value
     */
    private JComponent createLegendItem(String text, Color color) {

        JPanel item = new JPanel(new FlowLayout(
                FlowLayout.LEFT, 5, 0
        ));

        item.setOpaque(false);

        JComponent indicator = new JComponent() {

            @Override
            protected void paintComponent(Graphics g) {

                Graphics2D g2 = (Graphics2D) g.create();

                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                g2.setColor(new Color(
                        color.getRed(),
                        color.getGreen(),
                        color.getBlue(),
                        75
                ));

                g2.fillRoundRect(1, 1, 12, 12, 4, 4);

                g2.setColor(color);
                g2.drawRoundRect(1, 1, 12, 12, 4, 4);

                g2.dispose();
            }
        };

        indicator.setPreferredSize(new Dimension(15, 15));

        JLabel label = new JLabel(text);

        label.setFont(new Font("Arial", Font.PLAIN, 11));
        label.setForeground(new Color(232, 214, 181));

        item.add(indicator);
        item.add(label);

        return item;
    }

    /**
     * Creates the board legend.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createBoardLegend() {

        JPanel legend = new JPanel(
                new FlowLayout(FlowLayout.CENTER, 15, 3)
        );

        legend.setOpaque(false);

        legend.add(createLegendItem(
                "Room entrance",
                new Color(150, 65, 60)
        ));

        legend.add(createLegendItem(
                "Room position",
                new Color(55, 105, 125)
        ));

        legend.add(createLegendItem(
                "Available move",
                new Color(101, 187, 135)
        ));

        return legend;
    }

    /**
     * Notifies the accusation made.
     * Delegates to <code>showNotification</code>.
     *
     * @param playerName player name (<code>String</code>)
     */
    public void notifyAccusationMade(String playerName) {

        showNotification(
                NoirToastManager.Type.WARNING,
                "ACCUSATION MADE",
                playerName + " has made a final accusation."
        );
    }

    /**
     * Notifies the accusation correct.
     *
     * @param playerName player name (<code>String</code>)
     */
    public void notifyAccusationCorrect(String playerName) {
        showVictory(playerName);

        showNotification(
                NoirToastManager.Type.SUCCESS,
                "CASE SOLVED",
                playerName + " has solved the murder."
        );
    }

    /**
     * Shows the victory.
     *
     * @param playerName player name (<code>String</code>)
     */
    private void showVictory(String playerName) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> showVictory(playerName));
            return;
        }
        board.cancelMovementAnimation();
        board.setHoveredTile(null);
        stopTurnTransition();
        JDialog dialog = new JDialog(this, "Case solved", false);
        JPanel content = new JPanel(new BorderLayout(12, 18));
        content.setBackground(NoirTheme.PANEL);
        content.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(NoirTheme.GOLD, 2),
                BorderFactory.createEmptyBorder(30, 30, 30, 30)));
        JLabel title = new JLabel("CASE CLOSED", SwingConstants.CENTER);
        title.setFont(new Font("Georgia", Font.BOLD, 32));
        title.setForeground(NoirTheme.GOLD);
        JLabel winner = new JLabel(playerName + " has solved the murder.", SwingConstants.CENTER);
        winner.setForeground(NoirTheme.TEXT);
        winner.setFont(NoirTheme.BODY_FONT);
        JButton close = createBoardControl("Review the investigation");
        close.addActionListener(e -> dialog.dispose());
        content.add(title, BorderLayout.NORTH);
        content.add(winner, BorderLayout.CENTER);
        content.add(close, BorderLayout.SOUTH);
        dialog.setContentPane(content);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    /**
     * Notifies the accusation incorrect.
     * Delegates to <code>showNotification</code>.
     *
     * @param playerName player name (<code>String</code>)
     */
    public void notifyAccusationIncorrect(String playerName) {

        showNotification(
                NoirToastManager.Type.ERROR,
                "INCORRECT ACCUSATION",
                playerName + " made an incorrect accusation."
        );
    }

    /**
     * Notifies the player joined.
     * Delegates to <code>showNotification</code>.
     *
     * @param playerName player name (<code>String</code>)
     */
    public void notifyPlayerJoined(String playerName) {

        showNotification(
                NoirToastManager.Type.SUCCESS,
                "INVESTIGATOR JOINED",
                playerName + " has joined the investigation."
        );
    }

    /**
     * Notifies the player disconnected.
     * Delegates to <code>showNotification</code>.
     *
     * @param playerName player name (<code>String</code>)
     */
    public void notifyPlayerDisconnected(String playerName) {

        showNotification(
                NoirToastManager.Type.ERROR,
                "CONNECTION LOST",
                playerName + " has disconnected."
        );
    }

    /**
     * Notifies the player reconnected.
     * Delegates to <code>showNotification</code>.
     *
     * @param playerName player name (<code>String</code>)
     */
    public void notifyPlayerReconnected(String playerName) {

        showNotification(
                NoirToastManager.Type.SUCCESS,
                "CONNECTION RESTORED",
                playerName + " has rejoined the investigation."
        );
    }

    /**
     * Notifies the investigation ready.
     * Delegates to <code>showNotification</code>.
     *
     * @param playerCount player count (<code>int</code>)
     */
    public void notifyInvestigationReady(int playerCount) {

        showNotification(
                NoirToastManager.Type.INFO,
                "INVESTIGATION READY",
                "All " + playerCount + " investigators are ready."
        );
    }

    /**
     * Performs the change board zoom operation.
     *
     * @param newZoom new zoom (<code>double</code>)
     */
    private void changeBoardZoom(double newZoom) {
        stopPlayerFocus();

        zoom = Math.max(0.50, Math.min(3.00, newZoom));

        zoomLabel.setText(
                Math.round(zoom * 100) + "%"
        );

        fitBoardToViewport();

        boardScrollPane.revalidate();

        SwingUtilities.invokeLater(() -> {

            boardScrollPane.doLayout();

            JViewport viewport = boardScrollPane.getViewport();

            viewport.doLayout();
            boardCanvas.doLayout();

            Dimension view = viewport.getViewSize();
            Dimension extent = viewport.getExtentSize();

            moveViewport(
                    (view.width - extent.width) / 2,
                    (view.height - extent.height) / 2
            );
        });
    }

    /**
     * Creates the board scroll pane.
     *
     * @return the resulting <code>JScrollPane</code> value
     */
    private JScrollPane createBoardScrollPane() {
        boardCanvas = new WoodTablePanel(new GridBagLayout(), true);
        boardCanvas.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        boardCanvas.add(board);

        boardScrollPane = new JScrollPane(
                boardCanvas,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED
        );
        boardScrollPane.setBorder(
                BorderFactory.createEmptyBorder(6, 6, 6, 6)
        );

        boardScrollPane.setViewportBorder(null);
        boardScrollPane.setOpaque(false);
        boardScrollPane.getViewport().setOpaque(false);
        boardScrollPane.getViewport().setBackground(AllThemes.Granate2DM);
        boardScrollPane.setWheelScrollingEnabled(false);
        boardScrollPane.getVerticalScrollBar().setUnitIncrement(30);
        boardScrollPane.getHorizontalScrollBar().setUnitIncrement(30);

        // NOIR SCROLLBARS

        boardScrollPane.getVerticalScrollBar().setUI(
                new NoirScrollBarUI()
        );

        boardScrollPane.getVerticalScrollBar().setPreferredSize(
                new Dimension(12, 12)
        );

        boardScrollPane.getHorizontalScrollBar().setUI(
                new NoirScrollBarUI()
        );

        boardScrollPane.getHorizontalScrollBar().setPreferredSize(
                new Dimension(12, 12)
        );

        boardScrollPane.setViewportBorder(null);

        MouseAdapter wheelAdapter = new MouseAdapter() {
            @Override
            public void mouseWheelMoved(MouseWheelEvent event) {
                if (event.isShiftDown()) {
                    scrollWithWheel(boardScrollPane.getHorizontalScrollBar(), event);
                } else if (event.isAltDown()) {
                    scrollWithWheel(boardScrollPane.getVerticalScrollBar(), event);
                } else {
                    zoomAt(event);
                }
            }
        };

        MouseAdapter panAdapter = new MouseAdapter() {
            private Point lastScreenPoint;

            @Override
            public void mouseMoved(MouseEvent event) {
                Point point = SwingUtilities.convertPoint(event.getComponent(), event.getPoint(), board);
                board.setHoveredTile(board.pixelToTile(point));
            }

            @Override
            public void mouseExited(MouseEvent event) {
                Point point = SwingUtilities.convertPoint(event.getComponent(), event.getPoint(), board);
                if (!board.contains(point)) board.setHoveredTile(null);
            }

            @Override
            public void mousePressed(MouseEvent event) {
                boolean middleOrRight = SwingUtilities.isMiddleMouseButton(event)
                        || SwingUtilities.isRightMouseButton(event);
                boolean shiftLeft = SwingUtilities.isLeftMouseButton(event) && event.isShiftDown();
                if (!middleOrRight && !shiftLeft) return;
                stopPlayerFocus();

                board.setHoveredTile(null);
                board.clearPreviewPath();
                lastScreenPoint = event.getLocationOnScreen();
                boardCanvas.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                event.consume();
            }

            @Override
            public void mouseDragged(MouseEvent event) {
                if (lastScreenPoint == null) return;

                boolean held = (event.getModifiersEx() & (InputEvent.BUTTON1_DOWN_MASK
                        | InputEvent.BUTTON2_DOWN_MASK | InputEvent.BUTTON3_DOWN_MASK)) != 0;
                if (!held) return;

                Point point = event.getLocationOnScreen();
                int dx = point.x - lastScreenPoint.x;
                int dy = point.y - lastScreenPoint.y;
                JViewport viewport = boardScrollPane.getViewport();
                Point position = viewport.getViewPosition();
                moveViewport(position.x - dx, position.y - dy);
                lastScreenPoint = point;
                event.consume();
            }

            @Override
            public void mouseReleased(MouseEvent event) {
                if (lastScreenPoint == null) return;
                lastScreenPoint = null;
                boardCanvas.setCursor(Cursor.getDefaultCursor());
                event.consume();
            }
        };

        installBoardMouseControls(boardCanvas, wheelAdapter, panAdapter);
        boardScrollPane.addMouseWheelListener(wheelAdapter);
        boardScrollPane.getViewport().addMouseWheelListener(wheelAdapter);
        MouseAdapter cancelFocusOnScroll = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { stopPlayerFocus(); }
        };
        boardScrollPane.getHorizontalScrollBar().addMouseListener(cancelFocusOnScroll);
        boardScrollPane.getVerticalScrollBar().addMouseListener(cancelFocusOnScroll);

        boardScrollPane.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent event) {
                fitBoardToViewport();
            }
        });

        return boardScrollPane;
    }

    /**
     * Performs the install board mouse controls operation.
     *
     * @param component component (<code>Component</code>)
     * @param wheel wheel (<code>MouseAdapter</code>)
     * @param pan pan (<code>MouseAdapter</code>)
     */
    private void installBoardMouseControls(Component component, MouseAdapter wheel, MouseAdapter pan) {
        component.addMouseWheelListener(wheel);
        component.addMouseListener(pan);
        component.addMouseMotionListener(pan);
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                installBoardMouseControls(child, wheel, pan);
            }
        }
    }

    /**
     * Performs the fit board to viewport operation.
     */
    private void fitBoardToViewport() {
        if (boardScrollPane.getWidth() <= 0 || boardScrollPane.getHeight() <= 0) return;

        Insets border = boardScrollPane.getInsets();
        Insets padding = boardCanvas.getInsets();
        int width = boardScrollPane.getWidth() - border.left - border.right
                - padding.left - padding.right - BoardLayout.FRAME_MARGIN * 2;
        int height = boardScrollPane.getHeight() - border.top - border.bottom
                - padding.top - padding.bottom - BoardLayout.FRAME_MARGIN * 2;
        if (width <= 0 || height <= 0) return;

        baseTileSize = Math.max(3, Math.min(
                width / BoardLayout.GRID_COLUMNS,
                height / BoardLayout.GRID_ROWS
        ));
        board.setTileSize(Math.max(3, (int) Math.round(baseTileSize * zoom)));
        boardCanvas.revalidate();
    }

    /**
     * Performs the scroll with wheel operation.
     *
     * @param scrollBar scroll bar (<code>JScrollBar</code>)
     * @param event event (<code>MouseWheelEvent</code>)
     */
    private void scrollWithWheel(JScrollBar scrollBar, MouseWheelEvent event) {
        stopPlayerFocus();
        event.consume();
        int offset = (int) Math.round(event.getPreciseWheelRotation() * scrollBar.getUnitIncrement() * 3);
        scrollBar.setValue(scrollBar.getValue() + offset);
    }

    /**
     * Moves the viewport.
     *
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     */
    private void moveViewport(int x, int y) {
        JViewport viewport = boardScrollPane.getViewport();
        Dimension view = viewport.getViewSize();
        Dimension extent = viewport.getExtentSize();
        viewport.setViewPosition(new Point(
                Math.max(0, Math.min(x, Math.max(0, view.width - extent.width))),
                Math.max(0, Math.min(y, Math.max(0, view.height - extent.height)))
        ));
    }

    /**
     * Performs the zoom at operation.
     *
     * @param event event (<code>MouseWheelEvent</code>)
     */
    private void zoomAt(MouseWheelEvent event) {
        stopPlayerFocus();
        event.consume();
        double nextZoom = Math.max(0.50, Math.min(3.00,
                zoom * Math.pow(1.12, -event.getPreciseWheelRotation())));
        if (Math.abs(nextZoom - zoom) < 0.001) return;

        JViewport viewport = boardScrollPane.getViewport();
        Point mouseInViewport = SwingUtilities.convertPoint(event.getComponent(), event.getPoint(), viewport);
        Point mouseInBoard = SwingUtilities.convertPoint(viewport, mouseInViewport, board);

        double fractionX = Math.max(0, Math.min(1, mouseInBoard.x / (double) Math.max(1, board.getWidth())));
        double fractionY = Math.max(0, Math.min(1, mouseInBoard.y / (double) Math.max(1, board.getHeight())));

        zoom = nextZoom;
        zoomLabel.setText(
                Math.round(zoom * 100) + "%"
        );
        board.setTileSize(Math.max(3, (int) Math.round(baseTileSize * zoom)));
        boardCanvas.revalidate();
        boardScrollPane.revalidate();

        SwingUtilities.invokeLater(() -> {
            boardScrollPane.doLayout();
            viewport.doLayout();
            boardCanvas.doLayout();

            int anchorX = board.getX() + (int) Math.round(board.getWidth() * fractionX);
            int anchorY = board.getY() + (int) Math.round(board.getHeight() * fractionY);
            moveViewport(anchorX - mouseInViewport.x, anchorY - mouseInViewport.y);
        });
    }

    /**
     * Creates the players panel.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createPlayersPanel() {

        panelJugadores = new JPanel(new BorderLayout(0, 10));

        panelJugadores.setBackground(InvestigationSkin.PANEL);

        // HEADER
        JPanel header = new JPanel();

        header.setLayout(
                new BoxLayout(header, BoxLayout.Y_AXIS)
        );

        header.setOpaque(false);
        header.setBorder(
                BorderFactory.createEmptyBorder(12, 8, 8, 8)
        );

        // TITLE
        playersTitleLabel = new JLabel("INVESTIGATORS");

        playersTitleLabel.setFont(InvestigationSkin.HEADING);
        playersTitleLabel.setForeground(NoirTheme.TEXT);
        playersTitleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        // CONNECTED PLAYERS
        playerCountLabel = new JLabel("\u25CF  0 Investigators");

        playerCountLabel.setFont(AllFonts.ARIAL_BOLD_12);
        playerCountLabel.setForeground(new Color(101, 187, 135));
        playerCountLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        header.add(playersTitleLabel);
        header.add(Box.createVerticalStrut(8));
        header.add(playerCountLabel);
        header.add(Box.createVerticalStrut(12));

        JSeparator separator = new JSeparator();
        separator.setForeground(InvestigationSkin.EDGE);
        separator.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 2)
        );

        header.add(separator);

        // PLAYER LIST
        playerListPanel = new JPanel();

        playerListPanel.setLayout(
                new BoxLayout(playerListPanel, BoxLayout.Y_AXIS)
        );

        playerListPanel.setOpaque(false);

        playerListPanel.setBorder(
                BorderFactory.createEmptyBorder(0, 8, 0, 8)
        );

        // SCROLL
        JScrollPane scrollPane = new JScrollPane(playerListPanel);

        scrollPane.setBorder(null);
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);

        scrollPane.setHorizontalScrollBarPolicy(
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER
        );

        scrollPane.setVerticalScrollBarPolicy(
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED
        );

        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        scrollPane.getVerticalScrollBar().setUI(
                new NoirScrollBarUI()
        );

        scrollPane.getVerticalScrollBar().setPreferredSize(
                new Dimension(10, 10)
        );

        // ADD COMPONENTS
        panelJugadores.add(header, BorderLayout.NORTH);
        panelJugadores.add(scrollPane, BorderLayout.CENTER);
        JPanel bottomPanel = new JPanel(new BorderLayout(0, 8));

        bottomPanel.setOpaque(false);

        bottomPanel.add(
                turnHUD,
                BorderLayout.CENTER
        );

        bottomPanel.add(
                connectionPanel,
                BorderLayout.SOUTH
        );

        panelJugadores.add(bottomPanel, BorderLayout.SOUTH);

        roster.setOnChanged(this::refreshPlayers);

        refreshPlayers();

        return panelJugadores;
    }

    // NETWORK CONNECTION

    /** Bind only online sessions; the panel never invents latency measurements. */
    public void bindNetworkConnection(Networking.Client client) {
        Objects.requireNonNull(client);
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> bindNetworkConnection(client));
            return;
        }
        if (offlineExit != null) return;
        if (networkPingTimer != null) networkPingTimer.stop();
        Runnable refresh = () -> {
            if (!client.isConnected()) showDisconnected();
            else {
                long ping = client.getPingMillis();
                if (ping >= 0) {
                    if (!connectionPanel.isConnected() || connectionPanel.getPing() != ping) updatePing(ping);
                } else connectionPanel.setAwaitingPing(client.supportsPing());
            }
        };
        refresh.run();
        networkPingTimer = new Timer(500, e -> refresh.run());
        networkPingTimer.start();
    }

    /**
     * Updates the ping.
     * Delegates to <code>connectionPanel.setPing</code>.
     *
     * @param ping ping (<code>long</code>)
     */
    public void updatePing(long ping) {

        connectionPanel.setPing(ping);
    }

    /**
     * Shows the connecting.
     * Delegates to <code>connectionPanel.setConnecting</code>.
     */
    public void showConnecting() {

        connectionPanel.setConnecting();
    }

    /**
     * Shows the disconnected.
     * Delegates to <code>connectionPanel.setDisconnected</code>.
     */
    public void showDisconnected() {

        connectionPanel.setDisconnected();
    }

    /**
     * Returns the connection panel.
     * Reads <code>connectionPanel</code>.
     *
     * @return the connection panel
     */
    public NoirConnectionPanel getConnectionPanel() {

        return connectionPanel;
    }

    /**
     * Returns the turn hud.
     * Reads <code>turnHUD</code>.
     *
     * @return the turn hud
     */
    public TurnHUD getTurnHUD() {
        return turnHUD;
    }

    /**
     * Creates the player avatar.
     *
     * @param name name (<code>String</code>)
     * @param playerColor player color (<code>Color</code>)
     * @return the resulting <code>JComponent</code> value
     */
    private JComponent createPlayerAvatar(
            String name,
            Color playerColor
    ) {

        Image portrait = roster.snapshot()
                .stream()
                .filter(entry ->
                        Objects.equals(entry.name(), name))
                .map(LobbyRoster.Entry::picture)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);

        if (portrait == null) {

            if (Objects.equals(
                    name,
                    getChat().getLocalPlayer()
            )) {
                portrait =
                        ui.profile.ProfileStatistics.loadPortrait();
            }
        }

        if (portrait == null) {

            for (ActorsData data : ActorsData.values()) {

                if (data.getName().equalsIgnoreCase(name)) {

                    portrait = data.getMainBackgroundImage();

                    if (portrait == null) {
                        portrait = data.getFrontCircleImage();
                    }

                    break;
                }
            }
        }

        final Image image = portrait;

        JComponent avatar = new JComponent() {

            @Override
            protected void paintComponent(Graphics g) {

                int size = Math.min(
                        getWidth(),
                        getHeight()
                ) - 6;

                if (size <= 0) {
                    return;
                }

                PlayerTokenRenderer.paint(
                        g,
                        (getWidth() - size) / 2,
                        (getHeight() - size) / 2,
                        size,
                        playerColor,
                        image,
                        Objects.equals(name, activePlayerName)
                );
            }
        };

        avatar.setPreferredSize(new Dimension(36, 36));

        return avatar;
    }

    /**
     * Creates the active turn icon.
     *
     * @return the resulting <code>Icon</code> value
     */
    private Icon createActiveTurnIcon() {

        return new Icon() {

            @Override
            public int getIconWidth() {
                return 16;
            }

            @Override
            public int getIconHeight() {
                return 16;
            }

            @Override
            public void paintIcon(
                    Component c, Graphics g, int x, int y
            ) {

                Graphics2D g2 = (Graphics2D) g.create();

                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                g2.translate(x, y);

                g2.setColor(new Color(214, 179, 113));

                Polygon triangle = new Polygon();

                triangle.addPoint(4, 2);
                triangle.addPoint(13, 8);
                triangle.addPoint(4, 14);

                g2.fillPolygon(triangle);

                g2.dispose();
            }
        };
    }

    /**
     * Creates the player card.
     *
     * @param name name (<code>String</code>)
     * @param playerColor player color (<code>Color</code>)
     * @param active active (<code>boolean</code>)
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createPlayerCard(
            String name,
            Color playerColor,
            boolean active
    ) {

        JPanel card = new JPanel(new BorderLayout(10, 0)) {

            @Override
            protected void paintComponent(Graphics g) {

                Graphics2D g2 = (Graphics2D) g.create();

                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                InvestigationSkin.paintPlate(g2, 1, 1, getWidth() - 3, getHeight() - 3,
                        active, false, false);

                // PLAYER COLOR INDICATOR
                g2.setColor(playerColor);

                g2.fillRoundRect(
                        5, 10,
                        4, getHeight() - 20,
                        4, 4
                );

                g2.dispose();
            }
        };

        card.setOpaque(false);

        card.setPreferredSize(new Dimension(200, 48));

        card.setMinimumSize(new Dimension(150, 48));

        card.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 48)
        );

        card.setAlignmentX(Component.LEFT_ALIGNMENT);

        card.setBorder(
                BorderFactory.createEmptyBorder(
                        5, 12, 5, 10
                )
        );

        // AVATAR
        JComponent avatar = createPlayerAvatar(
                name, playerColor
        );

        // PLAYER INFORMATION
        JPanel information = new JPanel();

        information.setLayout(
                new BoxLayout(information, BoxLayout.Y_AXIS)
        );

        information.setOpaque(false);

        JLabel nameLabel = new JLabel(name);

        nameLabel.setFont(AllFonts.GEORGIA_BOLD_15);
        nameLabel.setForeground(NoirTheme.TEXT);

        JLabel statusLabel = new JLabel(
                active ? "Current turn" : "Connected"
        );

        statusLabel.setFont(new Font("Arial", Font.PLAIN, 11));

        statusLabel.setForeground(active
                ? NoirTheme.GOLD
                : NoirTheme.SECONDARY_TEXT
        );

        information.add(Box.createVerticalGlue());
        information.add(nameLabel);
        information.add(Box.createVerticalStrut(4));
        information.add(statusLabel);
        information.add(Box.createVerticalGlue());

        // STATUS INDICATOR
        JLabel statusIndicator = new JLabel();

        statusIndicator.setFont(new Font("Arial", Font.BOLD, 14));

        if (active) {

            statusIndicator.setIcon(createActiveTurnIcon());

        } else {

            statusIndicator.setText("\u25CF");
            statusIndicator.setForeground(new Color(101, 187, 135));
        }

        // ADD COMPONENTS
        card.add(avatar, BorderLayout.WEST);
        card.add(information, BorderLayout.CENTER);
        card.add(statusIndicator, BorderLayout.EAST);

        card.setToolTipText(name);

        installPlayerFocusClick(card, name);
        return card;
    }

    /**
     * Performs the style section panel operation.
     *
     * @param component component (<code>JComponent</code>)
     */
    private void styleSectionPanel(JComponent component) {
        component.setOpaque(true);
        component.setBackground(InvestigationSkin.PANEL);
        component.setBorder(InvestigationSkin.frame(7));
    }

    /**
     * Returns the history panel.
     * Reads <code>historyPanel</code>.
     *
     * @return the history panel
     */
    public GameHistoryPanel getHistoryPanel() {
        return historyPanel;
    }

    /**
     * Returns the actions panel.
     * Reads <code>actionsPanel</code>.
     *
     * @return the actions panel
     */
    public GameActionsPanel getActionsPanel() {
        return actionsPanel;
    }

    /**
     * Returns the chat.
     * Delegates to <code>chatRenderer.getChat</code>.
     *
     * @return the chat
     */
    public Chat getChat() {
        return chatRenderer.getChat();
    }

    /**
     * Returns the chat renderer.
     * Reads <code>chatRenderer</code>.
     *
     * @return the chat renderer
     */
    public ChatRenderer getChatRenderer() {
        return chatRenderer;
    }

    /**
     * Returns the board.
     * Reads <code>board</code>.
     *
     * @return the board
     */
    public BoardLayout getBoard() {
        return board;
    }

    /**
     * Returns the board scroll pane.
     * Reads <code>boardScrollPane</code>.
     *
     * @return the board scroll pane
     */
    public JScrollPane getBoardScrollPane() {
        return boardScrollPane;
    }

    /**
     * Returns the dice roll panel.
     * Reads <code>diceRollPanel</code>.
     *
     * @return the dice roll panel
     */
    public DiceRollPanel getDiceRollPanel() {
        return diceRollPanel;
    }

    /**
     * Returns the game settings.
     * Reads <code>gameSettings</code>.
     *
     * @return the game settings
     */
    public GameSettings getGameSettings() {

        return gameSettings;
    }

    /**
     * Applies the managed settings.
     *
     * @param current current (<code>GameSettings</code>)
     */
    private void applyManagedSettings(GameSettings current) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> applyManagedSettings(current));
            return;
        }
        if (!settingsRegistered) return;
        gameSettings.copyFrom(current);
        applyDisplaySettings();
        applyGameplaySettings();
    }

    /**
     * Opens the settings.
     */
    public void openSettings() {
        SettingsDialog dialog = new SettingsDialog(
                this,
                settingsManager.getSettings(),
                () -> showNotification(
                        NoirToastManager.Type.SUCCESS,
                        "SETTINGS APPLIED",
                        "Your investigation preferences have been saved."
                )
        );
        dialog.setVisible(true);
    }

    /**
     * Performs the dispose operation.
     */
    @Override
    public void dispose() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::dispose);
            return;
        }
        if (settingsRegistered) {
            settingsRegistered = false;
            settingsManager.removeSettingsListener(settingsListener);
            musicManager.stop();
        }
        if (offlineExit != null) {
            board.cancelMovementAnimation();
            stopTurnTransition();
            if (fullscreenManager != null && fullscreenManager.isFullscreen()) {
                fullscreenManager.setOnFullscreenChanged(enabled -> {});
                fullscreenManager.setFullscreen(false);
            }
        }
        cancelOpeningDeal();
        cancelEvidenceFlight();
        closeEvidenceStack();
        responsiveTimer.stop();
        if (networkPingTimer != null) { networkPingTimer.stop(); networkPingTimer = null; }
        stopPlayerFocus();
        clearNotifications();
        super.dispose();
    }

    /**
     * Opens the profile stats.
     */
    public void openProfileStats() {

        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::openProfileStats);
            return;
        }

        if (loadingProfile || !isShowing()) {
            return;
        }

        loadingProfile = true;

        String fallback = getChat().getLocalPlayer();

        record LoadedProfile(
                ProfileData data,
                BufferedImage portrait
        ) {}

        new SwingWorker<LoadedProfile, Void>() {

            @Override
            protected LoadedProfile doInBackground()
                    throws Exception {

                return new LoadedProfile(
                        ui.profile.ProfileStatistics.load(fallback),
                        ui.profile.ProfileStatistics.loadPortrait()
                );
            }

            @Override
            protected void done() {

                try {

                    if (!isShowing()) {
                        return;
                    }

                    LoadedProfile profile = get();

                    ProfileDialog dialog = new ProfileDialog(
                            InGameScreen.this,
                            profile.data(),
                            profile.portrait()
                    );

                    dialog.setLocationRelativeTo(
                            InGameScreen.this
                    );

                    dialog.open();

                } catch (Exception ex) {

                    utils.AppLog.error(InGameScreen.class, "Could not open the profile dialog.", ex);

                    showNotification(
                            NoirToastManager.Type.ERROR,
                            "PROFILE UNAVAILABLE",
                            "Could not load your investigation profile."
                    );

                } finally {

                    loadingProfile = false;
                }
            }

        }.execute();
    }

    /**
     * Performs the exit game operation.
     */
    private void exitGame() {
        if (offlineExit != null) {
            offlineExit.run();
            return;
        }

        boolean confirmed = NoirConfirmDialog.showConfirm(
                this,
                "LEAVE THE INVESTIGATION?",
                "Are you sure you want to leave the current game?",
                "Resume game",
                "Leave game"
        );

        if (confirmed) {
            responsiveTimer.stop();
            board.cancelMovementAnimation();
            stopTurnTransition();
            clearNotifications();
            if (fullscreenManager != null && fullscreenManager.isFullscreen()) {
                fullscreenManager.setOnFullscreenChanged(enabled -> {});
                fullscreenManager.setFullscreen(false);
            }
            dispose();
        }

    }

    /**
     * Returns the result of the resize if necessary operation.
     *
     * @param source source (<code>BufferedImage</code>)
     * @param maxSide max side (<code>int</code>)
     * @return the resulting <code>BufferedImage</code> value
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
     * Opens the accusation card.
     * Delegates to <code>AccusationCard.showCard</code>.
     *
     * @param weapons weapons (<code>List&lt;Weapon&gt;</code>)
     * @param rooms rooms (<code>List&lt;Room&gt;</code>)
     */
    public void openAccusationCard(List<Weapon> weapons, List<Room> rooms) {

        AccusationCard.showCard(
                actors,
                weapons,
                rooms,
                selection -> {

                    Actor accused = selection.actor();
                    Weapon weapon = selection.weapon();
                    Room room = selection.room();

                    System.out.println("ACUSACIÓN CONFIRMADA");
                    System.out.println("Sospechoso: " + accused.getName());
                    System.out.println("Arma: " + weapon.getName());
                    System.out.println("Ubicación: " + room.getName());

                }
        );
    }

    /** Vista del roster local para mocks: 4 jugadores, resaltando el turno activo. */
    public void updateMockPlayers(
            List<Player> joined,
            Player active
    ) {

        if (!SwingUtilities.isEventDispatchThread()) {

            SwingUtilities.invokeLater(
                    () -> updateMockPlayers(joined, active)
            );

            return;
        }

        String previousPlayer = activePlayerName;

        activePlayerName = active != null
                ? active.getName()
                : null;

        board.setActivePlayer(activePlayerName);

        if (activePlayerName != null
                && !Objects.equals(
                previousPlayer,
                activePlayerName
        )) {

            notifyTurnChange(activePlayerName);
        }

        playerListPanel.removeAll();

        connectedPlayers = joined.size();

        playerCountLabel.setText(
                connectedPlayers + " Connected Players"
        );

        for (Player player : joined) {

            boolean current = player == active;

            JPanel card = createPlayerCard(
                    player.getName(),
                    player.getPiece().getColor(),
                    current
            );

            playerListPanel.add(card);
            playerListPanel.add(Box.createVerticalStrut(5));
        }

        playerListPanel.revalidate();
        playerListPanel.repaint();
    }

    /**
     * Sets the active player.
     *
     * @param playerName player name (<code>String</code>)
     */
    public void setActivePlayer(String playerName) {

        if (!SwingUtilities.isEventDispatchThread()) {

            SwingUtilities.invokeLater(
                    () -> setActivePlayer(playerName)
            );

            return;
        }

        String previousPlayer = activePlayerName;

        activePlayerName = playerName;
        board.setActivePlayer(playerName);

        refreshPlayers();

        // NOTIFY ONLY WHEN THE ACTIVE PLAYER CHANGES

        if (playerName != null
                && !Objects.equals(previousPlayer, playerName)) {

            notifyTurnChange(playerName);
        }
    }

    /**
     * Notifies the turn change.
     *
     * @param playerName player name (<code>String</code>)
     */
    private void notifyTurnChange(String playerName) {

        String localPlayer = chatRenderer
                .getChat()
                .getLocalPlayer();

        boolean myTurn = Objects.equals(
                playerName,
                localPlayer
        );

        // CINEMATIC TRANSITION

        showTurnTransition(playerName);

        // TOAST NOTIFICATION

        if (myTurn) {

            showNotification(
                    NoirToastManager.Type.TURN,
                    "YOUR TURN",
                    "It is your turn to investigate."
            );

        } else {

            showNotification(
                    NoirToastManager.Type.INFO,
                    "TURN CHANGED",
                    playerName + " is now investigating."
            );
        }
    }

    /**
     * Performs the bind round manager operation.
     *
     * @param roundManager round manager (<code>RoundManager</code>)
     */
    public void bindRoundManager(RoundManager roundManager) {

        Objects.requireNonNull(roundManager);

        roundManager.setOnTurnChanged(player -> {

            setActivePlayer(
                    player != null ? player.getName() : null
            );
        });
    }

    /**
     * Refreshes the players.
     */
    private void refreshPlayers() {

        if (!SwingUtilities.isEventDispatchThread()) {

            SwingUtilities.invokeLater(this::refreshPlayers);
            return;
        }

        playerListPanel.removeAll();

        List<LobbyRoster.Entry> players = roster.snapshot();

        connectedPlayers = players.size();

        playerCountLabel.setText(
                "\u25CF  " + connectedPlayers + " Investigators"
        );

        for (LobbyRoster.Entry player : players) {

            JPanel card = createPlayerCard(
                    player.name(),
                    AllThemes.DoradorDM,
                    Objects.equals(player.name(), activePlayerName)
            );

            playerListPanel.add(card);
            playerListPanel.add(Box.createVerticalStrut(5));
        }

        playerListPanel.revalidate();
        playerListPanel.repaint();
    }

    // PLAYER CAMERA FOCUS
    /** Player focus ms stored as <code>int</code>. */
    private static final int PLAYER_FOCUS_MS = 650;
    /** Player pulse ms stored as <code>int</code>. */
    private static final int PLAYER_PULSE_MS = 1800;
    /** Player focus zoom stored as <code>double</code>. */
    private static final double PLAYER_FOCUS_ZOOM = 1.85;
    /** Player focus timer stored as <code>javax.swing.Timer</code>. */
    private final javax.swing.Timer playerFocusTimer =
            new javax.swing.Timer(16, e -> updatePlayerFocus());
    /** Focused player stored as <code>String</code>. */
    private String focusedPlayer;
    /** Player focus started stored as <code>long</code>. */
    private long playerFocusStarted;
    /** Focus start zoom stored as <code>double</code>. */
    private double focusStartZoom, focusEndZoom;
    /** Focus start x stored as <code>double</code>. */
    private double focusStartX, focusStartY;
    /** Focus camera arrived stored as <code>boolean</code>. */
    private boolean focusCameraArrived;
    /** Focus arrived at stored as <code>long</code>. */
    private long focusArrivedAt;

    /**
     * Performs the install player focus click operation.
     *
     * @param component component (<code>Component</code>)
     * @param name name (<code>String</code>)
     */
    private void installPlayerFocusClick(Component component, String name) {
        component.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        if (component instanceof JComponent jc) {
            jc.setToolTipText("Click to locate " + name);
        }
        component.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 1) {
                    focusOnPlayer(name);
                }
            }
        });
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                installPlayerFocusClick(child, name);
            }
        }
    }

    /**
     * Performs the focus on player operation.
     *
     * @param name name (<code>String</code>)
     */
    public void focusOnPlayer(String name) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> focusOnPlayer(name));
            return;
        }
        if (boardScrollPane == null || !isShowing()
                || board.getWidth() <= 0 || board.getHeight() <= 0
                || board.findPlayerFocusPoint(name) == null) {
            return;
        }
        stopPlayerFocus();

        JViewport viewport = boardScrollPane.getViewport();
        if (viewport.getWidth() <= 0 || viewport.getHeight() <= 0) return;
        Point center = SwingUtilities.convertPoint(viewport,
                new Point(viewport.getWidth() / 2, viewport.getHeight() / 2), board);
        focusStartX = center.x / (double) board.getWidth();
        focusStartY = center.y / (double) board.getHeight();
        focusStartZoom = zoom;
        focusEndZoom = Math.min(3.0, Math.max(zoom, PLAYER_FOCUS_ZOOM));
        focusedPlayer = name;
        focusCameraArrived = false;
        playerFocusStarted = System.nanoTime();
        playerFocusTimer.restart();
    }

    /**
     * Updates the player focus.
     */
    private void updatePlayerFocus() {
        if (!isShowing() || focusedPlayer == null || boardScrollPane == null
                || board.findPlayerFocusPoint(focusedPlayer) == null) {
            stopPlayerFocus();
            return;
        }
        double elapsed = (System.nanoTime() - playerFocusStarted) / 1_000_000.0;
        if (!focusCameraArrived || (System.nanoTime() - focusArrivedAt) / 1_000_000.0 < PLAYER_PULSE_MS) {
            double t = Math.min(1.0, elapsed / PLAYER_FOCUS_MS);
            double eased = t * t * (3.0 - 2.0 * t);
            // Animate the actual grid, so normal hit detection remains correct.
            if (!focusCameraArrived) {
                zoom = focusStartZoom + (focusEndZoom - focusStartZoom) * eased;
                zoomLabel.setText(Math.round(zoom * 100) + "%");
                Dimension before = board.getPreferredSize();
                board.setTileSize(Math.max(3, (int) Math.round(baseTileSize * zoom)));
                if (!before.equals(board.getPreferredSize())) {
                    boardCanvas.revalidate();
                    boardScrollPane.revalidate();
                    boardScrollPane.doLayout();
                    boardScrollPane.getViewport().doLayout();
                    boardCanvas.doLayout();
                    board.doLayout();
                }
            }
            Point target = board.findPlayerFocusPoint(focusedPlayer);
            if (target == null) { stopPlayerFocus(); return; }
            // Follow the moving token only during the camera transition.
            if (!focusCameraArrived) {
                int x = (int) Math.round((1 - eased) * focusStartX * board.getWidth()
                        + eased * target.x);
                int y = (int) Math.round((1 - eased) * focusStartY * board.getHeight()
                        + eased * target.y);
                Point inCanvas = SwingUtilities.convertPoint(board, new Point(x, y), boardCanvas);
                JViewport viewport = boardScrollPane.getViewport();
                moveViewport(inCanvas.x - viewport.getWidth() / 2,
                        inCanvas.y - viewport.getHeight() / 2);
                if (t >= 1.0) {
                    focusCameraArrived = true;
                    focusArrivedAt = System.nanoTime();
                }
            }
            double pulse = focusCameraArrived
                    ? (System.nanoTime() - focusArrivedAt) / 1_000_000.0 / PLAYER_PULSE_MS
                    : 0.0;
            board.setPlayerFocusEffect(focusedPlayer, pulse);
        } else {
            stopPlayerFocus();
        }
    }

    /**
     * Stops the player focus.
     */
    private void stopPlayerFocus() {
        playerFocusTimer.stop();
        focusedPlayer = null;
        focusCameraArrived = false;
        if (board != null) {
            board.clearPlayerFocusEffect();
        }
    }
    /**
     * Handles the local chat command.
     *
     * @param message message (<code>String</code>)
     * @return the result of the check
     */
    private boolean handleLocalChatCommand(String message) {

        if (!RED_TERMINAL_COMMAND.equals(message)) {
            return false;
        }

        // Verify the local player's username.
        String username = getChat().getLocalPlayer();

        if (!RED_TERMINAL_USER.equalsIgnoreCase(username)) {

            notifyTerminalAccessDenied();

            return true;
        }

        ApplicationContext context =
                ApplicationContext.getInstance();

        Optional<AdminService> adminService =
                context.isInitialized()
                        ? context.getAdminService()
                        : Optional.empty();

        // Administrative service must be enabled.
        if (adminService.isEmpty()) {

            notifyTerminalAccessDenied();

            return true;
        }

        if (redTerminalOpen) {
            return true;
        }

        redTerminalOpen = true;

        SwingUtilities.invokeLater(() -> {

            try {

                RootTerminalDialog terminal =
                        new RootTerminalDialog(
                                InGameScreen.this,
                                adminService.get()
                        );

                terminal.open();

            } finally {

                redTerminalOpen = false;
            }
        });

        return true;
    }

    /**
     * Notifies the terminal access denied.
     * Delegates to <code>showNotification</code>.
     */
    private void notifyTerminalAccessDenied() {

        showNotification(
                NoirToastManager.Type.ERROR,
                "ACCESS DENIED",
                "Administrative authorization required."
        );
    }

}

