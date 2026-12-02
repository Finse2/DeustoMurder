package activation.Screen.Lobby;

import activation.Screen.ProfileButton;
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
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

public final class LobbyScreen extends JFrame {
    private static final Color INK = NoirTheme.BACKGROUND;
    private static final Color CREAM = NoirTheme.TEXT;
    private static final Color GOLD = NoirTheme.GOLD;
    private static final Color MUTED = NoirTheme.SECONDARY_TEXT;
    private static final Path PROFILE = Path.of(System.getProperty("user.home"), ".deustoCluedo", "profile.png");
    private final LobbyRoster roster;
    private final LobbyScene scene = new LobbyScene();
    private final JLabel count = new JLabel();
    private final JLabel matchStatus = new JLabel();
    private final ProfileButton profile = new ProfileButton(null);
    private final JButton start = button("Start match", "Begin the investigation", NoirActionButton.Style.PRIMARY);
    private final JButton copy = button("Copy invite code", "Share the invitation", NoirActionButton.Style.SECONDARY);
    private final boolean host;
    private final String ip = connectionValues.getIpAddress();
    private final String hostname = connectionValues.getHostName();
    private final int port = connectionValues.getPort();
    private final SettingsManager preferences = SettingsManager.getInstance();
    private final NoirBrightnessOverlay brightness = new NoirBrightnessOverlay();
    private NoirToastManager toasts;
    private NoirFullscreenManager fullscreen;
    private boolean changingFullscreen;
    private String code;
    private boolean shadows = !Boolean.getBoolean("deusto.lobby.lowQuality");
    private boolean reflections = shadows;
    private boolean disposed;
    private boolean savingPicture;
    private boolean loadingProfile;
    private boolean savingSettings;

    public LobbyScreen(LobbyRoster roster) { this(roster, false, null); }

    public LobbyScreen(LobbyRoster roster, boolean host, Runnable onStartGame) {
        this(roster, host, onStartGame, null);
    }

    public LobbyScreen(LobbyRoster roster, boolean host, Runnable onStartGame, Rectangle initialBounds) {
        this(roster, host, onStartGame, initialBounds, null, null);
    }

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
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(21, 25, 0, 21));
        JPanel identity = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        identity.setOpaque(false);
        identity.add(new JLabel(new Emblem()));
        JPanel titles = new JPanel(new GridLayout(2, 1));
        titles.setOpaque(false);
        titles.add(label("D E U S T O   M U R D E R", NoirTheme.SUBTITLE_FONT.deriveFont(Font.BOLD), GOLD));
        titles.add(label("The Courtyard", new Font("Georgia", Font.PLAIN, 28), CREAM));
        identity.add(titles);
        header.add(identity, BorderLayout.WEST);
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));
        tools.setOpaque(false);
        JButton settings = button("Settings", "Display and preferences", NoirActionButton.Style.SECONDARY);
        settings.setPreferredSize(new Dimension(185, 44));
        settings.addActionListener(e -> settings(settings));
        tools.add(settings);
        profile.addActionListener(e -> openProfile());
        profile.getAccessibleContext().setAccessibleName("My profile and statistics");
        profile.setToolTipText("My Profile - right click to change picture");
        profile.setPreferredSize(new Dimension(48, 48));
        NoirPopupMenu profileMenu = new NoirPopupMenu("INVESTIGATOR PROFILE");
        profileMenu.addAction("Open profile", NoirPopupMenu.MenuIcon.SUMMARY, this::openProfile);
        profileMenu.addAction("Change profile picture", NoirPopupMenu.MenuIcon.IMPORT, this::changePicture);
        profile.setComponentPopupMenu(profileMenu);
        tools.add(profile);
        header.add(tools, BorderLayout.EAST);
        scene.add(header, BorderLayout.NORTH);

        JPanel footer = new JPanel(new BorderLayout(8, 8));
        footer.setBackground(INK);
        footer.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, NoirTheme.BORDER),
                BorderFactory.createEmptyBorder(12, 21, 16, 21)));
        JPanel session = new JPanel(new GridLayout(2, 1));
        session.setOpaque(false);
        count.setFont(new Font("Georgia", Font.BOLD, 17));
        count.setForeground(CREAM);
        matchStatus.setForeground(MUTED);
        matchStatus.setFont(NoirTheme.BODY_FONT);
        session.add(count);
        session.add(matchStatus);
        footer.add(session, BorderLayout.NORTH);
        JPanel controls = new JPanel(new GridLayout(0, host && onStartGame != null ? 4 : 3, 8, 8));
        controls.setOpaque(false);
        JButton leave = button("Leave", "Return to the main menu", NoirActionButton.Style.DANGER);
        leave.addActionListener(e -> dispose());
        JButton serverInfo = button("Server", "Connection details", NoirActionButton.Style.SECONDARY);
        serverInfo.addActionListener(e -> NoirMessageDialog.showMessage(this, "SERVER INFORMATION",
                hostname + "\n" + ip + "  ·  Port " + port, NoirMessageDialog.Type.INFO));
        copy.setEnabled(false);
        copy.addActionListener(e -> copyCode());
        controls.add(leave);
        controls.add(serverInfo);
        controls.add(copy);
        if (host && onStartGame != null) {
            start.addActionListener(e -> onStartGame.run());
            controls.add(start);
        }
        footer.add(controls, BorderLayout.CENTER);
        addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) {
                int columns = getWidth() < 850 ? 2 : controls.getComponentCount();
                GridLayout grid = (GridLayout) controls.getLayout();
                if (grid.getColumns() != columns) {
                    controls.setLayout(new GridLayout(0, columns, 8, 8));
                    footer.revalidate();
                    footer.repaint();
                }
            }
        });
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
        async(() -> ServerCode.Encode(ip, port, hostname), result -> {
            code = result;
            copy.setEnabled(true);
        }, true);
        async(this::loadPortrait, profile::setPicture, false);
    }

    private void refresh() {
        if (disposed) return;
        List<LobbyRoster.Entry> players = roster.snapshot();
        scene.setLiveRoster(players);
        count.setText(players.size() + " / " + CourtyardPath.SLOTS.length + " players");
        String names = String.join(", ", players.stream().map(LobbyRoster.Entry::name).toList());
        count.getAccessibleContext().setAccessibleDescription(names);
        count.setToolTipText(names);
        boolean started = roster.isMatchStarted();
        matchStatus.setText(started ? "Match in progress" : host && players.size() < 2
                ? "Waiting for a second player" : host ? "Ready to start" : "Waiting for the host");
        start.setEnabled(!started && players.size() >= 2 && !roster.isDisconnected());
    }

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

    private void applyPreferences() {
        GameSettings settings = preferences.getSettings();
        brightness.setBrightness(settings.getBrightness());
        scene.setReducedMotion(!settings.isMovementAnimations());
        preferences.applyCurrentSettings();
        changingFullscreen = true;
        try { fullscreen.setFullscreen(settings.isFullscreen()); }
        finally { changingFullscreen = false; }
    }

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

    private BufferedImage loadPortrait() throws IOException {
        BufferedImage local = Files.isRegularFile(PROFILE) ? ImageIO.read(PROFILE.toFile()) : null;
        return local != null ? local : new LobbyAssets(null).readImage("DefaultProfile.jpg");
    }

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

    private void error(String message) {
        NoirMessageDialog.showMessage(this, "INVESTIGATION ERROR", message, NoirMessageDialog.Type.ERROR);
    }

    private static JLabel label(String text, Font font, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(font);
        label.setForeground(color);
        return label;
    }

    private static JButton button(String text, String subtitle, NoirActionButton.Style style) {
        return new NoirActionButton(text, subtitle, style);
    }

    private static final class Emblem implements Icon {
        @Override public int getIconWidth() { return 36; }
        @Override public int getIconHeight() { return 49; }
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
