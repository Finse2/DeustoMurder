package ui.match.inGameScreen;

import ui.audio.MusicManager;
import activation.Screen.Lobby.LobbyRoster;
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
import ui.match.cardDisplayer.PlayersCardsRenderer;
import ui.match.cardDisplayer.PlayersHandsRendererHeader;

/**
 * Contenedor principal de la partida. El tablero se muestra dentro de un
 * JScrollPane y permite zoom y desplazamiento horizontal y vertical.
 */
public final class InGameScreen extends JFrame {


    private Runnable offlineExit;
    private boolean loadingProfile;
    private Timer networkPingTimer;
    private JPanel rootPanel;
    private JPanel gameRowPanel;
    private JPanel playersColumnPanel;
    private JPanel logoPanel;
    private JPanel playersPanel;
    private JPanel rightColumnPanel;
    private JPanel controlsPanel;
    private NoirSplitPane historyChatPanel;
    private JPanel footerPanel;
    private JPanel handPanel;
    private JPanel panelJugadores;
    private JScrollPane evidenceScrollPane;
    private JScrollPane sidebarScrollPane;
    private final Timer responsiveTimer = new Timer(90, e -> applyResponsiveLayout());
    private final MusicManager musicManager = MusicManager.getInstance();
    private final NoirBrightnessOverlay brightnessOverlay =
            new NoirBrightnessOverlay();

    // Visible content of the named regions.
    private final BoardLayout board;
    private final List<Actor> actors;
    private final ChatRenderer chatRenderer;
    private final GameHistoryPanel historyPanel;
    private final GameActionsPanel actionsPanel;
    private JScrollPane boardScrollPane;
    private JLayeredPane boardLayer;
    private EvidenceFlightOverlay evidenceFlight;
    private final NoirCurtainPanel curtainPanel = new NoirCurtainPanel();
    private NoirToastManager toastManager;
    private final TurnTransitionOverlay turnTransitionOverlay = new TurnTransitionOverlay();
    private final DiceRollPanel diceRollPanel;
    private JPanel boardCanvas;
    private NoirTitleBar titleBar;
    private NoirWindowResizer windowResizer;
    private NoirFullscreenManager fullscreenManager;

    private static final int GAP = 8;
    private static final int LEFT_COLUMN_WIDTH = 240;
    private static final int RIGHT_COLUMN_WIDTH = 360;
    private static final int HEADER_HEIGHT = 125;
    private static final int CONTROL_HEIGHT = 72;
    private static final int HAND_HEIGHT = 270;

    private final NoirConnectionPanel connectionPanel = new NoirConnectionPanel();

    private double zoom = 1.0;
    private final JLabel zoomLabel = new JLabel("100%");
    private int baseTileSize = 25;
    private final SettingsManager settingsManager = SettingsManager.getInstance();
    private final GameSettings gameSettings = settingsManager.getSettings();
    private final Consumer<GameSettings> settingsListener = this::applyManagedSettings;
    private boolean settingsRegistered;

    private LobbyRoster roster;
    private JLabel playerCountLabel;
    private JLabel playersTitleLabel;
    private int connectedPlayers;
    private String activePlayerName;

    private JPanel playerListPanel;
    private final TurnHUD turnHUD = new TurnHUD();

    private final JLabel evidenceCountLabel =
            new JLabel("0 cards");

    private static final String RED_TERMINAL_COMMAND = "/RedTerminalStartCodeEris";

    private static final String RED_TERMINAL_USER = "Eris";

    private boolean redTerminalOpen;

// PUBLIC CLUES

    private List<Card> publicClues = List.of();

    private NoirDialog cluesDialog;

    private final JButton cluesButton = InvestigationSkin.action("PISTAS", "Evidencias públicas", "clues", false, false);

    public InGameScreen(BoardLayout board, List<Actor> actors,
                        JComponent hand, LobbyRoster roster) {
        this(board, actors, hand, createDefaultChat(actors),
                new GameHistory(), roster);
    }

    public InGameScreen(BoardLayout board, List<Actor> actors,
                        JComponent hand) {
        this(board, actors, hand, new LobbyRoster());
    }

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

    private void applyGameplaySettings() {

        // HIGHLIGHT POSSIBLE MOVES

        board.setHighlightMovesEnabled(
                gameSettings.isHighlightMoves()
        );

        // MOVEMENT ANIMATIONS

        board.setMovementAnimationsEnabled(
                gameSettings.isMovementAnimations()
        );

        board.repaint();
    }

    private static Chat createDefaultChat(List<Actor> actors) {
        List<String> names = actors.stream()
                .map(Actor::getName)
                .collect(Collectors.toList());

        String currentPlayer = actors.isEmpty()
                ? "Jugador"
                : actors.get(0).getName();

        return new Chat(names, currentPlayer);
    }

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

        // CENTER: the board and its own scrollable viewport.
        boardScrollPane = createBoardScrollPane();
        boardLayer = new JLayeredPane() {

            @Override
            public void doLayout() {

                boardScrollPane.setBounds(
                        0, 0, getWidth(), getHeight()
                );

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
                boardScrollPane,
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

        styleSectionPanel(logoPanel);
        styleSectionPanel(playersPanel);
        styleSectionPanel(controlsPanel);
        styleSectionPanel(historyPanel);
        styleSectionPanel(chatRenderer);
        styleSectionPanel(actionsPanel);
        boardScrollPane.setBorder(InvestigationSkin.frame(5));
    }

    private static final class ResponsiveSidebar extends JPanel implements Scrollable {
        ResponsiveSidebar() { super(new BorderLayout(0, GAP)); }
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int orientation, int direction) { return 20; }
        public int getScrollableBlockIncrement(Rectangle r, int orientation, int direction) {
            return Math.max(20, (orientation == SwingConstants.VERTICAL ? r.height : r.width) - 20);
        }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof JViewport viewport
                    && viewport.getHeight() >= getPreferredSize().height;
        }
    }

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
                "Consultar las cartas públicas de la investigación"
        );

        cluesButton.setEnabled(false);

        cluesButton.addActionListener(event -> toggleCluesDialog());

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

    public void setPublicClues(List<Card> cards) {
        if (!SwingUtilities.isEventDispatchThread()) {
            List<Card> snapshot = List.copyOf(cards);
            SwingUtilities.invokeLater(() -> setPublicClues(snapshot));
            return;
        }

        publicClues = List.copyOf(cards);

        cluesButton.setEnabled(true);

        cluesButton.setToolTipText("Consultar " + publicClues.size() + " pistas públicas");

        if (cluesDialog != null) {
            cluesDialog.dispose();
            cluesDialog = null;
        }
    }

    private void toggleCluesDialog() {
        if (cluesDialog == null || !cluesDialog.isDisplayable()) {
            createCluesDialog();}
        if (cluesDialog.isVisible()) {
            cluesDialog.setVisible(false);
            cluesButton.setSelected(false);
        } else {
            cluesButton.setSelected(true);
            cluesDialog.open();
            cluesDialog.toFront();
        }
    }

    private void createCluesDialog() {
        cluesDialog = new NoirDialog(this, "PISTAS", "Cartas públicas de la investigación", Dialog.ModalityType.MODELESS);

        cluesDialog.setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);

        cluesDialog.setBody(createCluesPanel());

        cluesDialog.addComponentListener(
                new ComponentAdapter() {
                    @Override
                    public void componentHidden(ComponentEvent event) {
                        cluesButton.setSelected(false);
                    }
                }
        );

        cluesDialog.pack();
    }

    private JPanel createCluesPanel() {

        JPanel panel = new JPanel(new BorderLayout(0, 15));

        panel.setOpaque(false);

        panel.setBorder(
                BorderFactory.createEmptyBorder(8, 5, 5, 5));

        // HEADER

        JPanel header = new JPanel(new BorderLayout());

        header.setOpaque(false);

        JLabel title = new JLabel("EVIDENCIAS COMUNES");

        title.setFont(NoirTheme.TITLE_FONT);

        title.setForeground(NoirTheme.GOLD);

        JLabel count = new JLabel(publicClues.size() + (publicClues.size() == 1 ? " pista" : " pistas"));

        count.setFont(NoirTheme.SUBTITLE_FONT);

        count.setForeground(
                NoirTheme.SECONDARY_TEXT
        );

        header.add(title, BorderLayout.WEST);

        header.add(count, BorderLayout.EAST);

        panel.add(header, BorderLayout.NORTH);

        // EMPTY CLUES STATE

        if (publicClues.isEmpty()) {

            JLabel emptyLabel = new JLabel("No hay cartas sobrantes en esta partida.", SwingConstants.CENTER);

            emptyLabel.setFont(NoirTheme.BODY_FONT);

            emptyLabel.setForeground(NoirTheme.SECONDARY_TEXT);

            emptyLabel.setPreferredSize(new Dimension(460, 180));

            panel.add(emptyLabel, BorderLayout.CENTER);

        } else {

            // CARD CATEGORIES

            PlayersHandsRendererHeader[] headers = {

                    new PlayersHandsRendererHeader(Actor.class, 0),

                    new PlayersHandsRendererHeader(Weapon.class, 0),

                    new PlayersHandsRendererHeader(Room.class, 0)
            };

            // REUSE THE EXISTING CARD RENDERER

            PlayersCardsRenderer cluesRenderer = new PlayersCardsRenderer(
                    headers,
                    publicClues.toArray()
            );

            cluesRenderer.setMinStep(NoirTheme.CARD_WIDTH);

            cluesRenderer.setMaxHandWidth(Integer.MAX_VALUE);

            // NOIR SCROLL PANE

            JScrollPane scrollPane = new JScrollPane(cluesRenderer, JScrollPane.VERTICAL_SCROLLBAR_NEVER, JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);

            styleResponsiveScroll(scrollPane);

            Dimension rendererSize = cluesRenderer.getPreferredSize();

            int maxWidth = Math.max(320, getWidth() - 120);

            int width = Math.min(Math.min(850, maxWidth), Math.max(460, rendererSize.width + 20));

            scrollPane.setPreferredSize(new Dimension(width, rendererSize.height + 24));

            panel.add(scrollPane, BorderLayout.CENTER);
        }

        // FOOTER

        JPanel footer = new JPanel(new BorderLayout(0, 10));

        footer.setOpaque(false);

        footer.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, NoirTheme.BORDER));

        JLabel description = new JLabel("Estas cartas son conocidas por todos los detectives.", SwingConstants.CENTER
        );

        description.setFont(NoirTheme.SUBTITLE_FONT);

        description.setForeground(NoirTheme.SECONDARY_TEXT);

        description.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        JButton closeButton = new NoirActionButton("CERRAR", "Volver a la investigación", NoirActionButton.Style.SECONDARY);

        closeButton.setPreferredSize(new Dimension(240, 44));

        closeButton.addActionListener(event -> cluesDialog.closeDialog());

        JPanel buttonContainer = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));

        buttonContainer.setOpaque(false);

        buttonContainer.add(closeButton);

        footer.add(description, BorderLayout.NORTH);

        footer.add(buttonContainer, BorderLayout.SOUTH);

        panel.add(footer, BorderLayout.SOUTH);

        return panel;
    }

    public void showTurnTransition(String playerName) {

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

    public void stopTurnTransition() {
        turnTransitionOverlay.stop();
    }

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
            e.printStackTrace();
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

    /** Public transfers pass null; only the investigator receives an actual card. */
    public boolean animateRefutation(int refuterId, int investigatorId, Card privateCard,
                                      Runnable completed) {
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("Evidence animation must run on the EDT");
        }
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

    private Point evidencePoint(int playerId) {
        Point point = board.findPlayerFocusPointById(playerId);
        return point == null ? null : SwingUtilities.convertPoint(board, point, boardLayer);
    }

    private void cancelEvidenceFlight() {
        if (evidenceFlight != null) {
            evidenceFlight.cancel();
            evidenceFlight = null;
        }
    }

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

    private static Image loadDeustoLogo() {

        try {
            return ImageIO.read(
                    utils.AppPaths.resolve("innerProy/ressources/deustomurder_logo.png").toFile()
            );

        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }
    /** Botones de cabecera: esquinas redondeadas y contorno contrastado. */
    private static final class HeaderButton extends JButton {

        private final boolean exit;
        private boolean hovered;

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

    private JButton createBoardControl(String text) {
        return InvestigationSkin.compact(text);
    }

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

    public void notifyAccusationMade(String playerName) {

        showNotification(
                NoirToastManager.Type.WARNING,
                "ACCUSATION MADE",
                playerName + " has made a final accusation."
        );
    }

    public void notifyAccusationCorrect(String playerName) {
        showVictory(playerName);

        showNotification(
                NoirToastManager.Type.SUCCESS,
                "CASE SOLVED",
                playerName + " has solved the murder."
        );
    }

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

    public void notifyAccusationIncorrect(String playerName) {

        showNotification(
                NoirToastManager.Type.ERROR,
                "INCORRECT ACCUSATION",
                playerName + " made an incorrect accusation."
        );
    }

    public void notifyPlayerJoined(String playerName) {

        showNotification(
                NoirToastManager.Type.SUCCESS,
                "INVESTIGATOR JOINED",
                playerName + " has joined the investigation."
        );
    }

    public void notifyPlayerDisconnected(String playerName) {

        showNotification(
                NoirToastManager.Type.ERROR,
                "CONNECTION LOST",
                playerName + " has disconnected."
        );
    }

    public void notifyPlayerReconnected(String playerName) {

        showNotification(
                NoirToastManager.Type.SUCCESS,
                "CONNECTION RESTORED",
                playerName + " has rejoined the investigation."
        );
    }

    public void notifyInvestigationReady(int playerCount) {

        showNotification(
                NoirToastManager.Type.INFO,
                "INVESTIGATION READY",
                "All " + playerCount + " investigators are ready."
        );
    }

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

    private void scrollWithWheel(JScrollBar scrollBar, MouseWheelEvent event) {
        stopPlayerFocus();
        event.consume();
        int offset = (int) Math.round(event.getPreciseWheelRotation() * scrollBar.getUnitIncrement() * 3);
        scrollBar.setValue(scrollBar.getValue() + offset);
    }

    private void moveViewport(int x, int y) {
        JViewport viewport = boardScrollPane.getViewport();
        Dimension view = viewport.getViewSize();
        Dimension extent = viewport.getExtentSize();
        viewport.setViewPosition(new Point(
                Math.max(0, Math.min(x, Math.max(0, view.width - extent.width))),
                Math.max(0, Math.min(y, Math.max(0, view.height - extent.height)))
        ));
    }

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

    public void updatePing(long ping) {

        connectionPanel.setPing(ping);
    }

    public void showConnecting() {

        connectionPanel.setConnecting();
    }

    public void showDisconnected() {

        connectionPanel.setDisconnected();
    }

    public NoirConnectionPanel getConnectionPanel() {

        return connectionPanel;
    }

    public TurnHUD getTurnHUD() {
        return turnHUD;
    }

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

    private void styleSectionPanel(JComponent component) {
        component.setOpaque(true);
        component.setBackground(InvestigationSkin.PANEL);
        component.setBorder(InvestigationSkin.frame(7));
    }

    public GameHistoryPanel getHistoryPanel() {
        return historyPanel;
    }

    public GameActionsPanel getActionsPanel() {
        return actionsPanel;
    }

    public Chat getChat() {
        return chatRenderer.getChat();
    }

    public ChatRenderer getChatRenderer() {
        return chatRenderer;
    }

    public BoardLayout getBoard() {
        return board;
    }

    public JScrollPane getBoardScrollPane() {
        return boardScrollPane;
    }

    public DiceRollPanel getDiceRollPanel() {
        return diceRollPanel;
    }

    public GameSettings getGameSettings() {

        return gameSettings;
    }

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
        cancelEvidenceFlight();
        responsiveTimer.stop();
        if (networkPingTimer != null) { networkPingTimer.stop(); networkPingTimer = null; }
        stopPlayerFocus();
        clearNotifications();
        super.dispose();
    }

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

                    ex.printStackTrace();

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

    public void bindRoundManager(RoundManager roundManager) {

        Objects.requireNonNull(roundManager);

        roundManager.setOnTurnChanged(player -> {

            setActivePlayer(
                    player != null ? player.getName() : null
            );
        });
    }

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
    private static final int PLAYER_FOCUS_MS = 650;
    private static final int PLAYER_PULSE_MS = 1800;
    private static final double PLAYER_FOCUS_ZOOM = 1.85;
    private final javax.swing.Timer playerFocusTimer =
            new javax.swing.Timer(16, e -> updatePlayerFocus());
    private String focusedPlayer;
    private long playerFocusStarted;
    private double focusStartZoom, focusEndZoom;
    private double focusStartX, focusStartY;
    private boolean focusCameraArrived;
    private long focusArrivedAt;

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

    private void stopPlayerFocus() {
        playerFocusTimer.stop();
        focusedPlayer = null;
        focusCameraArrived = false;
        if (board != null) {
            board.clearPlayerFocusEffect();
        }
    }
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

    private void notifyTerminalAccessDenied() {

        showNotification(
                NoirToastManager.Type.ERROR,
                "ACCESS DENIED",
                "Administrative authorization required."
        );
    }

}

