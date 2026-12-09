package activation.Screen.Lobby;

import game.ai.core.BotDifficulty;

import ui.noir.NoirInvestigatorTools;
import activation.Screen.AnimatedBackGround.AnimatedBackGround;
import activation.Screen.ServerCode;
import activation.Screen.connectionValues;
import app.ApplicationContext;
import game.settings.SettingKey;
import ui.noir.*;
import ui.profile.ProfileData;
import ui.profile.ProfileDialog;
import ui.settings.GameSettings;
import ui.settings.SettingsManager;
import EasterEgg.Effects.RootTerminalDialog;
import EasterEgg.Lore.LoreDiscovery;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.geom.Path2D;
import java.awt.geom.Line2D;
import java.awt.event.HierarchyEvent;
import ui.SoundEffect;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/**
 * Represents the lobby screen.
 * Extends <code>JFrame</code>.
 */
public final class LobbyScreen extends JFrame {
    /** Ink stored as <code>Color</code>. */
    private static final Color INK = NoirTheme.BACKGROUND;
    /** Cream stored as <code>Color</code>. */
    private static final Color CREAM = NoirTheme.TEXT;
    /** Gold stored as <code>Color</code>. */
    private static final Color GOLD = NoirTheme.GOLD;
    /** Muted stored as <code>Color</code>. */
    private static final Color MUTED = NoirTheme.SECONDARY_TEXT;
    /** Profile stored as <code>Path</code>. */
    private static final Path PROFILE = Path.of(System.getProperty("user.home"), ".deustoCluedo", "profile.png");
    /** Roster stored as <code>LobbyRoster</code>. */
    private final LobbyRoster roster;
    /** Scene stored as <code>LobbyScene</code>. */
    private final LobbyScene scene = new LobbyScene();
    /** Count stored as <code>JLabel</code>. */
    private final JLabel count = new JLabel();
    /** Match status stored as <code>JLabel</code>. */
    private final JLabel matchStatus = new JLabel();
    /** Roster marks stored as <code>RosterMarks</code>. */
    private final RosterMarks rosterMarks = new RosterMarks();
    /** Session role stored as <code>JLabel</code>. */
    private final JLabel sessionRole = new JLabel();
    /** Investigator tools stored as <code>NoirInvestigatorTools</code>. */
    private final NoirInvestigatorTools investigatorTools = new NoirInvestigatorTools(null);
    /** Profile stored as <code>NoirInvestigatorTools.Tool</code>. */
    private final NoirInvestigatorTools.Tool profile = investigatorTools.profileButton();
    /** Start stored as <code>JButton</code>. */
    private final JButton start = button("Start match", "Begin the investigation", NoirActionButton.Style.PRIMARY);
    /** Copy stored as <code>JButton</code>. */
    private final JButton copy = button("Copy invite code", "Share the invitation", NoirActionButton.Style.SECONDARY);
    /** Host stored as <code>boolean</code>. */
    private final boolean host;
    /** IP stored as <code>String</code>. */
    private final String ip = connectionValues.getIpAddress();
    /** Hostname stored as <code>String</code>. */
    private final String hostname = connectionValues.getHostName();
    /** Port stored as <code>int</code>. */
    private final int port = connectionValues.getPort();
    private final Networking.bluetooth.BluetoothBridge.Endpoint bluetoothEndpoint = connectionValues.getBluetooth();
    /** Preferences stored as <code>SettingsManager</code>. */
    private final SettingsManager preferences = SettingsManager.getInstance();
    /** Brightness stored as <code>NoirBrightnessOverlay</code>. */
    private final NoirBrightnessOverlay brightness = new NoirBrightnessOverlay();
    /** Toasts stored as <code>NoirToastManager</code>. */
    private NoirToastManager toasts;
    /** Fullscreen stored as <code>NoirFullscreenManager</code>. */
    private NoirFullscreenManager fullscreen;
    /** Changing fullscreen stored as <code>boolean</code>. */
    private boolean changingFullscreen;
    /** Code stored as <code>String</code>. */
    private String code;
    /** Shadows stored as <code>boolean</code>. */
    private boolean shadows = !Boolean.getBoolean("deusto.lobby.lowQuality");
    /** Reflections stored as <code>boolean</code>. */
    private boolean reflections = shadows;
    /** Disposed stored as <code>boolean</code>. */
    private boolean disposed;
    /** Saving picture stored as <code>boolean</code>. */
    private boolean savingPicture;
    /** Loading profile stored as <code>boolean</code>. */
    private boolean loadingProfile;
    /** Saving settings stored as <code>boolean</code>. */
    private boolean savingSettings;

    /**
     * Creates a new <code>LobbyScreen</code>.
     *
     * @param roster roster (<code>LobbyRoster</code>)
     */
    public LobbyScreen(LobbyRoster roster) { this(roster, false, null); }
    /**
     * Creates a new <code>LobbyScreen</code>.
     *
     * @param roster roster (<code>LobbyRoster</code>)
     * @param host host (<code>boolean</code>)
     * @param onStartGame on start game (<code>Runnable</code>)
     */
    public LobbyScreen(LobbyRoster roster, boolean host, Runnable onStartGame) {
        this(roster, host, onStartGame, null);
    }
    /**
     * Creates a new <code>LobbyScreen</code>.
     *
     * @param roster roster (<code>LobbyRoster</code>)
     * @param host host (<code>boolean</code>)
     * @param onStartGame on start game (<code>Runnable</code>)
     * @param initialBounds initial bounds (<code>Rectangle</code>)
     */
    public LobbyScreen(LobbyRoster roster, boolean host, Runnable onStartGame, Rectangle initialBounds) {
        this(roster, host, onStartGame, initialBounds, null, null);
    }

    /**
     * Creates a new <code>LobbyScreen</code>.
     *
     * @param roster roster (<code>LobbyRoster</code>)
     * @param host host (<code>boolean</code>)
     * @param onStartGame on start game (<code>Runnable</code>)
     * @param initialBounds initial bounds (<code>Rectangle</code>)
     * @param entranceFrame entrance frame (<code>BufferedImage</code>)
     * @param onRevealed on revealed (<code>Consumer&lt;LobbyScreen&gt;</code>)
     */
    public LobbyScreen(LobbyRoster roster, boolean host, Runnable onStartGame, Rectangle initialBounds,
                       BufferedImage entranceFrame, Consumer<LobbyScreen> onRevealed) {
        super("Deusto Murder · The Courtyard");
        this.roster = Objects.requireNonNull(roster);
        this.host = host;
        setUndecorated(true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(680, 500));
        setSize(1160, 800);
        setLocationRelativeTo(null);
        if (initialBounds != null) setBounds(initialBounds);
        scene.setLayout(new BorderLayout());
        JPanel header = new CinematicPanel(true);
        header.setLayout(new BorderLayout(12, 0));
        header.setBorder(BorderFactory.createEmptyBorder(22, 28, 22, 28));
        JPanel identity = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        identity.setOpaque(false);
        identity.add(new JLabel(new Emblem()));
        JPanel titles = new JPanel();
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.setOpaque(false);
        titles.add(label("D E U S T O   M U R D E R   /   0 2", new Font("SansSerif", Font.PLAIN, 10), GOLD));
        titles.add(Box.createVerticalStrut(3));
        titles.add(label("The Courtyard", new Font("Georgia", Font.PLAIN, 32), CREAM));
        titles.add(label("The investigation begins here.", new Font("Georgia", Font.ITALIC, 12), new Color(200, 180, 158)));
        identity.add(titles);
        header.add(identity, BorderLayout.WEST);
        JButton settings = investigatorTools.settingsButton();
        settings.addActionListener(e -> settings(settings));
        profile.addActionListener(e -> openProfile());
        NoirPopupMenu profileMenu = new NoirPopupMenu("INVESTIGATOR PROFILE");
        profileMenu.addAction("Open profile", NoirPopupMenu.MenuIcon.SUMMARY, this::openProfile);
        profileMenu.addAction("Change profile picture", NoirPopupMenu.MenuIcon.IMPORT, this::changePicture);
        profile.setComponentPopupMenu(profileMenu);
        header.add(investigatorTools, BorderLayout.EAST);
        scene.add(header, BorderLayout.NORTH);

        JPanel footer = new CinematicPanel(false);
        footer.setLayout(new BorderLayout(0, 10));
        footer.setBorder(BorderFactory.createEmptyBorder(13, 28, 16, 28));
        JPanel session = new JPanel(new BorderLayout(12, 0));
        session.setOpaque(false);
        JPanel status = new JPanel(new BorderLayout(0, 3));
        status.setOpaque(false);
        JPanel statusTitle = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        statusTitle.setOpaque(false);
        count.setFont(new Font("Georgia", Font.PLAIN, 19));
        count.setForeground(CREAM);
        statusTitle.add(count);
        statusTitle.add(Box.createHorizontalStrut(14));
        statusTitle.add(rosterMarks);
        status.add(statusTitle, BorderLayout.NORTH);
        matchStatus.setForeground(new Color(184, 164, 151));
        matchStatus.setFont(new Font("SansSerif", Font.PLAIN, 12));
        status.add(matchStatus, BorderLayout.CENTER);
        session.add(status, BorderLayout.CENTER);
        sessionRole.setFont(new Font("SansSerif", Font.BOLD, 10));
        sessionRole.setForeground(GOLD);
        sessionRole.setHorizontalAlignment(SwingConstants.RIGHT);
        sessionRole.setText(host ? "HOST  /  INVESTIGATION LEAD" : "GUEST  /  INVESTIGATOR");
        session.add(sessionRole, BorderLayout.EAST);
        footer.add(session, BorderLayout.NORTH);
        JPanel controls = new JPanel(new GridLayout(0, host && onStartGame != null ? 4 : 3, 10, 7));
        controls.setOpaque(false);
        JButton leave = button("Leave", "Return to the main menu", NoirActionButton.Style.DANGER);
        leave.addActionListener(e -> dispose());
        JButton serverInfo = button("Server", "Connection details", NoirActionButton.Style.SECONDARY);
        serverInfo.addActionListener(e -> NoirMessageDialog.showMessage(this, "SERVER INFORMATION",
                hostname + "\n" + (bluetoothEndpoint == null ? ip + "  ·  Port " + port : "Bluetooth"), NoirMessageDialog.Type.INFO));
        copy.setEnabled(false);
        copy.addActionListener(e -> copyCode());
        controls.add(leave);
        controls.add(serverInfo);
        controls.add(copy);
        if (host && onStartGame != null) {
            start.addActionListener(e -> {
                int humans = roster.snapshot().size();
                int maxBots = Math.max(0, 4 - humans);
                JComboBox<Integer> bots = new JComboBox<>(java.util.stream.IntStream.rangeClosed(0, maxBots).boxed().toArray(Integer[]::new));
                bots.setSelectedItem(Math.max(humans < 2 ? 1 : 0, Math.min(maxBots, roster.requestedBots())));
                JComboBox<BotDifficulty> difficulty = new JComboBox<>(BotDifficulty.values());
                difficulty.setSelectedItem(BotDifficulty.valueOf(roster.botDifficulty()));
                JCheckBox spectators = new JCheckBox("Allow remote spectators (public board only)", roster.allowsSpectators());
                JPanel config = new JPanel(new GridLayout(0, 1, 6, 6));
                config.add(new JLabel("Number of AI detectives")); config.add(bots);
                config.add(new JLabel("AI difficulty")); config.add(difficulty); config.add(spectators);
                config.add(new JLabel("Matches with AI are unranked practice games."));
                if (JOptionPane.showConfirmDialog(this, config, "Configure investigation", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
                int count = (Integer) bots.getSelectedItem();
                if (humans + count < 2) { JOptionPane.showMessageDialog(this, "Choose at least two detectives including AI."); return; }
                roster.setAllowSpectators(spectators.isSelected());
                roster.configureBots(count, ((BotDifficulty) difficulty.getSelectedItem()).name());
                onStartGame.run();
            });
            controls.add(start);
        }
        footer.add(controls, BorderLayout.CENTER);
        addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) {
                int columns = getWidth() < (controls.getComponentCount() == 4 ? 1040 : 820) ? 2 : controls.getComponentCount();
                GridLayout grid = (GridLayout) controls.getLayout();
                if (grid.getColumns() != columns) {
                    controls.setLayout(new GridLayout(0, columns, 10, 7));
                    footer.revalidate();
                    footer.repaint();
                }
            }
        });
        int initialColumns = getWidth() < (controls.getComponentCount() == 4 ? 1040 : 820) ? 2 : controls.getComponentCount();
        controls.setLayout(new GridLayout(0, initialColumns, 10, 7));
        JPanel body = new JPanel(new BorderLayout());
        body.setBackground(INK);
        NoirTitleBar titleBar = new NoirTitleBar(this, "DeustoMurder · The Courtyard", this::dispose);
        body.add(titleBar, BorderLayout.NORTH);
        body.add(scene, BorderLayout.CENTER);
        body.add(footer, BorderLayout.SOUTH);
        setContentPane(body);
        NoirWindowResizer resizer = new NoirWindowResizer(this);
        installPreferences(titleBar, resizer);
        installAdministrativeShortcut();
        roster.setOnChanged(this::refresh);
        refresh();
        if (entranceFrame != null) {
            scene.setPaused(true);
            AnimatedBackGround.revealWindow(this, entranceFrame, scene::assetsReady, () -> {
                if (disposed) return;
                scene.setPaused(false);
                if (onRevealed != null) onRevealed.accept(this);
            });
        } else if (initialBounds != null) {
            AnimatedBackGround.revealWindow(this);
        }
        setVisible(true);
        applyPreferences();
        async(() -> bluetoothEndpoint == null ? ServerCode.Encode(ip, port, hostname)
                : ServerCode.encodeBluetooth(bluetoothEndpoint, hostname), result -> {
            code = result;
            copy.setEnabled(true);
        }, true);
        async(this::loadPortrait, profile::setPicture, false);
    }

    /**
     * Refreshes the value or state handled by this method.
     */
    private void refresh() {
        if (disposed) return;
        List<LobbyRoster.Entry> players = roster.snapshot();
        scene.setLiveRoster(players);
        count.setText(players.size() + " / " + CourtyardPath.SLOTS.length + " investigators");
        rosterMarks.setOccupancy(players.size(), CourtyardPath.SLOTS.length);
        String names = String.join(", ", players.stream().map(LobbyRoster.Entry::name).toList());
        count.getAccessibleContext().setAccessibleDescription(names);
        count.setToolTipText(names);
        boolean started = roster.isMatchStarted();
        boolean waitingForReturns = roster.isWaitingForReturns();
        matchStatus.setText(roster.isDisconnected() ? "Connection lost"
                : started ? "Match in progress"
                : waitingForReturns ? "Returning detectives: " + roster.getReturnedPlayers()
                        + " / " + roster.getExpectedReturnPlayers()
                : host && players.size() < 2 ? "Ready — add AI or invite another detective"
                : host ? "Ready to start" : "Waiting for the host");
        start.setEnabled(host && !started && !waitingForReturns
                && !players.isEmpty() && !roster.isDisconnected());
    }

    /**
     * Copies the code.
     */
    private void copyCode() {
        if (code == null || disposed) return;
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(code), null);
            toasts.show(NoirToastManager.Type.SUCCESS, "INVITATION COPIED", "Share this code with your investigators.");
        } catch (IllegalStateException ex) {
            NoirDialog dialog = new NoirDialog(this, "INVITATION CODE", "Select and copy the code manually", Dialog.ModalityType.APPLICATION_MODAL);
            dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
            NoirTextField field = new NoirTextField(code);
            field.setEditable(false);
            field.setPreferredSize(new Dimension(460, 40));
            NoirActionButton close = new NoirActionButton("Close", "Return to the Courtyard", NoirActionButton.Style.SECONDARY);
            close.addActionListener(e -> dialog.closeDialog());
            JPanel panel = new JPanel(new BorderLayout(0, 12));
            panel.setOpaque(false);
            panel.add(field, BorderLayout.CENTER);
            panel.add(close, BorderLayout.SOUTH);
            dialog.setBody(panel);
            dialog.pack();
            field.selectAll();
            dialog.open();
        }
    }

    /**
     * Performs the settings operation.
     *
     * @param anchor anchor (<code>Component</code>)
     */
    private void settings(Component anchor) {
        NoirPopupMenu menu = new NoirPopupMenu("COURTYARD SETTINGS");
        menu.addAction("Character shadows: " + (shadows ? "ON" : "OFF"), NoirPopupMenu.MenuIcon.SETTINGS, () -> {
            shadows = !shadows;
            scene.setEffects(shadows, reflections);
            toasts.show(NoirToastManager.Type.INFO, "CHARACTER SHADOWS", shadows ? "Enabled" : "Disabled");
        });
        menu.addAction("Floor reflections: " + (reflections ? "ON" : "OFF"), NoirPopupMenu.MenuIcon.SETTINGS, () -> {
            reflections = !reflections;
            scene.setEffects(shadows, reflections);
            toasts.show(NoirToastManager.Type.INFO, "FLOOR REFLECTIONS", reflections ? "Enabled" : "Disabled");
        });
        menu.addDivider();
        menu.addAction("Game settings", NoirPopupMenu.MenuIcon.SETTINGS, () -> {
            if (savingSettings) return;
            new ui.settings.SettingsDialog(this, preferences.getSettings(), this::savePreferences).setVisible(true);
        });
        menu.show(anchor, 0, anchor.getHeight());
    }

    /**
     * Performs the install preferences operation.
     *
     * @param titleBar title bar (<code>NoirTitleBar</code>)
     * @param resizer resizer (<code>NoirWindowResizer</code>)
     */
    private void installPreferences(NoirTitleBar titleBar, NoirWindowResizer resizer) {
        JLayeredPane layer = getLayeredPane();
        toasts = new NoirToastManager(layer);
        layer.add(brightness, Integer.valueOf(500));
        Runnable resize = () -> brightness.setBounds(0, 0, layer.getWidth(), layer.getHeight());
        layer.addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) { resize.run(); }
        });
        resize.run();
        fullscreen = new NoirFullscreenManager(this, titleBar, resizer);
        fullscreen.setOnFullscreenChanged(enabled -> {
            if (changingFullscreen || disposed) return;
            GameSettings settings = preferences.getSettings();
            if (settings.isFullscreen() != enabled) {
                settings.setFullscreen(enabled);
                preferences.applySettings(settings);
            }
        });
    }

    /**
     * Applies the preferences.
     */
    private void applyPreferences() {
        GameSettings settings = preferences.getSettings();
        brightness.setBrightness(settings.getBrightness());
        scene.setReducedMotion(!settings.isMovementAnimations());
        investigatorTools.setAnimationsEnabled(settings.isMovementAnimations());
        preferences.applyCurrentSettings();
        changingFullscreen = true;
        try { fullscreen.setFullscreen(settings.isFullscreen()); }
        finally { changingFullscreen = false; }
    }

    /**
     * Saves the preferences.
     */
    private void savePreferences() {
        applyPreferences();
        GameSettings settings = preferences.getSettings();
        savingSettings = true;
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws Exception {
                ApplicationContext context = ApplicationContext.getInstance();
                var service = context.getSettingsService();
                var id = context.getLocalPlayerId();
                service.setInt(id, SettingKey.MUSIC_VOLUME, settings.getMusicVolume());
                service.setInt(id, SettingKey.SOUND_EFFECTS_VOLUME, settings.getSoundVolume());
                service.setBoolean(id, SettingKey.MUTE_AUDIO, settings.isMuted());
                service.setInt(id, SettingKey.BRIGHTNESS, settings.getBrightness());
                service.setBoolean(id, SettingKey.FULLSCREEN, settings.isFullscreen());
                service.setBoolean(id, SettingKey.ANIMATIONS_ENABLED, settings.isMovementAnimations());
                service.setBoolean(id, SettingKey.HIGHLIGHT_POSSIBLE_MOVES, settings.isHighlightMoves());
                service.setString(id, SettingKey.DEFAULT_SERVER_ADDRESS, settings.getServerAddress());
                service.setInt(id, SettingKey.DEFAULT_SERVER_PORT, settings.getServerPort());
                if (!settings.getPlayerName().isBlank()) context.getProfileService().updateName(settings.getPlayerName());
                return null;
            }
            @Override protected void done() {
                savingSettings = false;
                if (disposed) return;
                try {
                    get();
                    toasts.show(NoirToastManager.Type.SUCCESS, "SETTINGS APPLIED", "Your investigation preferences have been saved.");
                } catch (Exception ex) {
                    ex.printStackTrace();
                    toasts.show(NoirToastManager.Type.WARNING, "SETTINGS APPLIED LOCALLY", "Database synchronization may be incomplete.");
                }
            }
        }.execute();
    }

    /**
     * Loads the portrait.
     *
     * @return the resulting <code>BufferedImage</code> value
     * @throws IOException if an input or output operation fails
     */
    private BufferedImage loadPortrait() throws IOException {
        BufferedImage local = Files.isRegularFile(PROFILE) ? ImageIO.read(PROFILE.toFile()) : null;
        return local != null ? local : new LobbyAssets(null).readImage("DefaultProfile.jpg");
    }

    /**
     * Opens the profile.
     */
    private void openProfile() {
        if (loadingProfile || disposed) return;
        loadingProfile = true;
        profile.setEnabled(false);
        new SwingWorker<ProfileData, Void>() {
            private BufferedImage portrait;
            @Override protected ProfileData doInBackground() throws Exception {
                ApplicationContext context = ApplicationContext.getInstance();
                var stats = context.getStatisticsService().getStatistics(context.getLocalPlayerId());
                portrait = loadPortrait();
                return new ProfileData(context.getProfileService().getDisplayName(), Math.toIntExact(stats.gamesPlayed()),
                        Math.toIntExact(stats.wins()), Math.toIntExact(stats.losses()), Math.toIntExact(stats.totalPoints()));
            }
            @Override protected void done() {
                loadingProfile = false;
                if (disposed) return;
                profile.setEnabled(true);
                try { new ProfileDialog(LobbyScreen.this, get(), portrait).setVisible(true); }
                catch (Exception ex) { error("Could not load profile statistics: " + ex.getMessage()); }
            }
        }.execute();
    }
    /**
     * Performs the change picture operation.
     */
    private void changePicture() {
        if (savingPicture || disposed) return;
        NoirFileChooser chooser = new NoirFileChooser(true);
        chooser.setDialogTitle("SELECT PROFILE PICTURE");
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path selected = chooser.getSelectedFile().toPath();
        savingPicture = true;
        new SwingWorker<BufferedImage, Void>() {
            private Exception databaseError;
            @Override protected BufferedImage doInBackground() throws Exception {
                BufferedImage src = ImageIO.read(selected.toFile());
                if (src == null) throw new IOException("Unsupported image format");
                double k = Math.min(1, 512.0 / Math.max(src.getWidth(), src.getHeight()));
                BufferedImage out = new BufferedImage(Math.max(1, (int) (src.getWidth() * k)),
                        Math.max(1, (int) (src.getHeight() * k)), BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = out.createGraphics();
                try {
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    g.drawImage(src, 0, 0, out.getWidth(), out.getHeight(), null);
                } finally { g.dispose(); }
                Files.createDirectories(PROFILE.getParent());
                Path temporary = Files.createTempFile(PROFILE.getParent(), "lobby-profile-", ".png");
                try {
                    if (!ImageIO.write(out, "png", temporary.toFile())) throw new IOException("PNG writer unavailable");
                    Files.move(temporary, PROFILE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                } finally { Files.deleteIfExists(temporary); }
                roster.updateLocalPicture(out);
                try { ApplicationContext.getInstance().getProfileService().updateProfileImage(PROFILE); }
                catch (Exception ex) { databaseError = ex; }
                return out;
            }
            @Override protected void done() {
                savingPicture = false;
                if (disposed) return;
                try {
                    profile.setPicture(get());
                    if (databaseError != null) error("Picture saved locally. Database update failed: " + databaseError.getMessage());
                    else toasts.show(NoirToastManager.Type.SUCCESS, "PORTRAIT UPDATED", "Your investigator profile has been updated.");
                } catch (Exception ex) { error("Could not save picture: " + ex.getMessage()); }
            }
        }.execute();
    }

    /**
     * Performs the async operation.
     *
     * @param <T> type parameter used by this method
     * @param task task (<code>Callable&lt;T&gt;</code>)
     * @param success success (<code>Consumer&lt;T&gt;</code>)
     * @param showError show error (<code>boolean</code>)
     */
    private <T> void async(Callable<T> task, Consumer<T> success, boolean showError) {
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception { return task.call(); }
            @Override protected void done() {
                if (disposed) return;
                try { success.accept(get()); }
                catch (Exception ex) { if (showError) error(ex.getMessage()); }
            }
        }.execute();
    }

    /**
     * Performs the error operation.
     * Delegates to <code>NoirMessageDialog.showMessage</code>.
     *
     * @param message message (<code>String</code>)
     */
    private void error(String message) {
        NoirMessageDialog.showMessage(this, "INVESTIGATION ERROR", message, NoirMessageDialog.Type.ERROR);
    }
    /**
     * Returns the result of the label operation.
     *
     * @param text text (<code>String</code>)
     * @param font font (<code>Font</code>)
     * @param color color (<code>Color</code>)
     * @return the resulting <code>JLabel</code> value
     */
    private static JLabel label(String text, Font font, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(font);
        label.setForeground(color);
        return label;
    }
    /**
     * Returns the result of the button operation.
     *
     * @param text text (<code>String</code>)
     * @param subtitle subtitle (<code>String</code>)
     * @param style style (<code>NoirActionButton.Style</code>)
     * @return the resulting <code>JButton</code> value
     */
    private static JButton button(String text, String subtitle, NoirActionButton.Style style) {
        return new CourtyardCommand(text, subtitle, style);
    }
    /**
     * Represents the cinematic panel.
     * Extends <code>JPanel</code>.
     */
    private static final class CinematicPanel extends JPanel {
        /** Header stored as <code>boolean</code>. */
        private final boolean header;

        /**
         * Creates a new <code>CinematicPanel</code>.
         *
         * @param header header (<code>boolean</code>)
         */
        CinematicPanel(boolean header) {
            this.header = header;
            setOpaque(false);
        }
        /**
         * Paints the component.
         *
         * @param graphics graphics (<code>Graphics</code>)
         */
        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setPaint(new GradientPaint(0, 0, header ? new Color(15, 11, 15, 218) : new Color(36, 20, 26),
                        0, h, header ? new Color(15, 11, 15, 0) : new Color(14, 11, 15)));
                g.fillRect(0, 0, w, h);
                if (!header) {
                    g.setPaint(new GradientPaint(0, 0, new Color(191, 157, 111, 35), w / 2f, 0,
                            new Color(191, 157, 111, 165), true));
                    g.drawLine(0, 0, w, 0);
                    g.setColor(new Color(191, 157, 111, 35));
                    g.drawLine(28, h - 5, w - 28, h - 5);
                }
            } finally { g.dispose(); }
        }
    }

    /**
     * Represents the roster marks.
     * Extends <code>JComponent</code>.
     */
    private static final class RosterMarks extends JComponent {
        /** Occupied stored as <code>int</code>. */
        private int occupied, capacity = 4;
        /**
         * Creates a new <code>RosterMarks</code>.
         */
        RosterMarks() {
            setPreferredSize(new Dimension(76, 19));
            setToolTipText("Investigator slots");
        }

        /**
         * Sets the occupancy.
         *
         * @param occupied occupied (<code>int</code>)
         * @param capacity capacity (<code>int</code>)
         */
        void setOccupancy(int occupied, int capacity) {
            this.occupied = occupied;
            if (this.capacity != capacity) {
                this.capacity = capacity;
                setPreferredSize(new Dimension(Math.max(19, capacity * 19), 19));
                revalidate();
            }
            repaint();
        }

        /**
         * Paints the component.
         *
         * @param graphics graphics (<code>Graphics</code>)
         */
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                for (int i = 0; i < capacity; i++) {
                    int x = 9 + i * 19, y = getHeight() / 2;
                    Path2D shape = diamond(x, y, 5);
                    g.setColor(i < occupied ? new Color(212, 178, 126) : new Color(112, 91, 77));
                    if (i < occupied) g.fill(shape); else g.draw(shape);
                }
            } finally { g.dispose(); }
        }
    }

    /**
     * Returns the result of the diamond operation.
     *
     * @param x x (<code>double</code>)
     * @param y y (<code>double</code>)
     * @param r r (<code>double</code>)
     * @return the resulting <code>Path2D</code> value
     */
    private static Path2D diamond(double x, double y, double r) {
        Path2D path = new Path2D.Double();
        path.moveTo(x, y - r); path.lineTo(x + r, y); path.lineTo(x, y + r);
        path.lineTo(x - r, y); path.closePath();
        return path;
    }

    /**
     * Represents the courtyard command.
     * Extends <code>JButton</code>.
     */
    private static final class CourtyardCommand extends JButton {
        /** Brass stored as <code>Color</code>. */
        private static final Color BRASS = new Color(191, 157, 111);
        /** Title stored as <code>Font</code>. */
        private static final Font TITLE = new Font("Georgia", Font.PLAIN, 15);
        /** Detail stored as <code>Font</code>. */
        private static final Font DETAIL = new Font("SansSerif", Font.PLAIN, 10);
        /** Detail stored as <code>String</code>. */
        private final String detail;
        /** Style stored as <code>NoirActionButton.Style</code>. */
        private final NoirActionButton.Style style;
        /** Emphasis stored as <code>double</code>. */
        private double emphasis;
        /** Last update stored as <code>long</code>. */
        private long lastUpdate;
        /** Animation stored as <code>MenuAnimationClock.Subscription</code>. */
        private final MenuAnimationClock.Subscription animation = MenuAnimationClock.subscribe(this::tick);

        /**
         * Creates a new <code>CourtyardCommand</code>.
         *
         * @param text text (<code>String</code>)
         * @param detail detail (<code>String</code>)
         * @param style style (<code>NoirActionButton.Style</code>)
         */
        CourtyardCommand(String text, String detail, NoirActionButton.Style style) {
            super(text);
            this.detail = detail;
            this.style = style;
            setOpaque(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setRolloverEnabled(true);
            setPreferredSize(new Dimension(220, 49));
            setMinimumSize(new Dimension(120, 45));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText(detail);
            getModel().addChangeListener(e -> animate());
            addFocusListener(new java.awt.event.FocusAdapter() {
                @Override public void focusGained(java.awt.event.FocusEvent e) { animate(); }
                @Override public void focusLost(java.awt.event.FocusEvent e) { animate(); }
            });
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseEntered(java.awt.event.MouseEvent e) {
                    if (isEnabled()) SoundEffect.playHover();
                }
            });
            addActionListener(e -> SoundEffect.playClick());
            addHierarchyListener(e -> {
                if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) == 0) return;
                if (isShowing()) animate(); else stopAnimation();
            });
        }

        /**
         * Returns the result of the target operation.
         *
         * @return the resulting <code>double</code> value
         */
        private double target() {
            return isEnabled() && (getModel().isRollover() || hasFocus() || getModel().isPressed()) ? 1 : 0;
        }

        /**
         * Performs the animate operation.
         */
        private void animate() {
            if (!SwingUtilities.isEventDispatchThread()) {
                SwingUtilities.invokeLater(this::animate);
                return;
            }
            if (!isShowing()) return;
            repaint();
            if (Math.abs(emphasis - target()) < .005) return;
            if (!animation.isRunning()) {
                lastUpdate = System.nanoTime();
                animation.start();
            }
        }

        /**
         * Performs the tick operation.
         */
        private void tick() {
            if (!isShowing()) { stopAnimation(); return; }
            long now = System.nanoTime();
            double dt = Math.min(.05, Math.max(0, (now - lastUpdate) / 1e9));
            lastUpdate = now;
            double target = target();
            emphasis += (target - emphasis) * (1 - Math.exp(-19 * dt));
            if (Math.abs(emphasis - target) < .008) {
                emphasis = target;
                animation.stop();
            }
            repaint();
        }

        /**
         * Stops the animation.
         */
        private void stopAnimation() {
            if (!SwingUtilities.isEventDispatchThread()) {
                SwingUtilities.invokeLater(() -> { if (!isShowing()) stopAnimation(); });
                return;
            }
            animation.stop();
            emphasis = 0;
        }

        /**
         * Removes the notify.
         */
        @Override public void removeNotify() {
            super.removeNotify();
            stopAnimation();
        }

        /**
         * Paints the component.
         *
         * @param graphics graphics (<code>Graphics</code>)
         */
        @Override protected void paintComponent(Graphics graphics) {
            int w = getWidth(), h = getHeight();
            if (w < 8 || h < 8) return;
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                int cy = h / 2;
                boolean enabled = isEnabled();
                boolean primary = style == NoirActionButton.Style.PRIMARY;
                boolean danger = style == NoirActionButton.Style.DANGER;
                double active = enabled ? Math.max(emphasis, primary ? .48 : 0) : 0;
                Path2D plate = new Path2D.Double();
                plate.moveTo(6, 2); plate.lineTo(w - 12, 2); plate.lineTo(w - 2, cy);
                plate.lineTo(w - 12, h - 3); plate.lineTo(6, h - 3); plate.lineTo(1, cy); plate.closePath();
                g.setColor(new Color(18, 12, 17, enabled ? 155 : 90));
                g.fill(plate);
                if (active > .001) {
                    int alpha = (int) (220 * active);
                    g.setPaint(new GradientPaint(0, 0, new Color(112, 32, 49, alpha), w, h,
                            new Color(49, 17, 26, alpha)));
                    g.fill(plate);
                }
                if (getModel().isPressed() && enabled) {
                    g.setColor(new Color(244, 205, 154, 30));
                    g.fill(plate);
                }
                g.setColor(new Color(191, 157, 111, enabled ? (int) (48 + active * 145) : 35));
                g.draw(plate);
                g.setColor(enabled ? BRASS : new Color(93, 79, 74));
                g.draw(diamond(17, cy, 5));
                if (active > .35) g.fill(diamond(17, cy, 2));
                g.setFont(TITLE);
                g.setColor(!enabled ? new Color(116, 102, 99) : danger ? new Color(220, 151, 160) : new Color(242, 229, 208));
                drawFitted(g, getText().toUpperCase(java.util.Locale.ROOT), 30, cy - 1, w - 52);
                g.setFont(DETAIL);
                g.setColor(enabled ? new Color(184, 164, 151) : new Color(108, 94, 90));
                drawFitted(g, detail, 30, cy + 14, w - 52);
                g.setColor(new Color(191, 157, 111, enabled ? (int) (90 + active * 150) : 40));
                int x = w - 19;
                g.draw(new Line2D.Double(x, cy - 4, x + 4, cy));
                g.draw(new Line2D.Double(x + 4, cy, x, cy + 4));
                if (hasFocus() && enabled) {
                    g.setColor(new Color(239, 205, 157, 200));
                    g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{2, 4}, 0));
                    g.drawRoundRect(7, 6, w - 16, h - 13, 4, 4);
                }
            } finally { g.dispose(); }
        }

        /**
         * Draws the fitted.
         *
         * @param g graphics context used for rendering
         * @param text text (<code>String</code>)
         * @param x x (<code>int</code>)
         * @param y y (<code>int</code>)
         * @param width width (<code>int</code>)
         */
        private static void drawFitted(Graphics2D g, String text, int x, int y, int width) {
            if (width <= 0) return;
            FontMetrics fm = g.getFontMetrics();
            if (fm.stringWidth(text) <= width) { g.drawString(text, x, y); return; }
            String suffix = "…";
            if (fm.stringWidth(suffix) > width) return;
            int end = text.length();
            while (end > 0 && fm.stringWidth(text.substring(0, end) + suffix) > width) end--;
            g.drawString(text.substring(0, end) + suffix, x, y);
        }
    }

    /**
     * Represents the emblem.
     * Implements <code>Icon</code>.
     */
    private static final class Emblem implements Icon {
        /**
         * Returns the icon width.
         *
         * @return the icon width
         */
        @Override public int getIconWidth() { return 36; }
        /**
         * Returns the icon height.
         *
         * @return the icon height
         */
        @Override public int getIconHeight() { return 49; }
        /**
         * Paints the icon.
         *
         * @param c c (<code>Component</code>)
         * @param graphics graphics (<code>Graphics</code>)
         * @param x x (<code>int</code>)
         * @param y y (<code>int</code>)
         */
        @Override public void paintIcon(Component c, Graphics graphics, int x, int y) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.translate(x, y);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Path2D diamond = new Path2D.Double();
            diamond.moveTo(18, 2); diamond.lineTo(35, 24); diamond.lineTo(18, 46); diamond.lineTo(1, 24); diamond.closePath();
            g.setColor(new Color(18, 22, 23, 180)); g.fill(diamond);
            g.setColor(GOLD); g.draw(diamond);
            g.fillOval(14, 17, 8, 8);
            g.fillPolygon(new int[]{17, 19, 21, 15}, new int[]{22, 22, 32, 32}, 4);
            g.dispose();
        }
    }

    /**
     * Performs the dispose operation.
     */
    @Override public void dispose() {
        if (disposed) return;
        disposed = true;
        changingFullscreen = true;
        if (fullscreen != null && fullscreen.isFullscreen()) fullscreen.setFullscreen(false);
        if (toasts != null) toasts.clear();
        roster.setOnChanged(null);
        scene.close();
        super.dispose();
    }

    /**
     * Performs the install administrative shortcut operation.
     */
    private void installAdministrativeShortcut() {
        if (!host) return;
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ctrl shift F12"), "openAdministrativeTerminal");
        getRootPane().getActionMap().put("openAdministrativeTerminal", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) {
                ApplicationContext context = ApplicationContext.getInstance();
                if (!context.isInitialized()) return;
                boolean developerAccess = Boolean.getBoolean("deustomurder.localAdmin") && Boolean.getBoolean("deustomurder.debug.skipRootDiscovery");
                boolean discovered = context.getLoreManager().hasDiscovered(LoreDiscovery.PERSONNEL_000);
                if (!developerAccess && !discovered) return;
                context.getAdminService().ifPresent(service -> new RootTerminalDialog(LobbyScreen.this, service).open());
            }
        });
    }
}
