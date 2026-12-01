package activation.Screen.Lobby;

import activation.Screen.CustomOptionPane;
import activation.Screen.ProfileButton;
import activation.Screen.ProfileStatisticsDialog;
import activation.Screen.ServerCode;
import activation.Screen.SettingsDialog;
import activation.Screen.connectionValues;
import app.ApplicationContext;
import game.settings.SettingKey;
import ui.noir.NoirActionButton;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;
import EasterEgg.Effects.RootTerminalDialog;
import EasterEgg.Lore.LoreDiscovery;

import java.awt.event.ActionEvent;

/** Live waiting room. Membership, profile pictures and start acknowledgement come from the same roster. */
public final class LobbyScreen extends JFrame {
    private static final Color INK = new Color(22, 25, 26);
    private static final Color CREAM = new Color(244, 233, 209);
    private static final Color GOLD = new Color(208, 176, 120);
    private static final Color MUTED = new Color(188, 187, 177);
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
    private String code;
    private boolean shadows = !Boolean.getBoolean("deusto.lobby.lowQuality");
    private boolean reflections = shadows;
    private boolean disposed;
    private boolean savingPicture;
    private final JLabel copyFeedback =
            new JLabel(" ", SwingConstants.CENTER);

    private Timer copyFeedbackTimer;

    public LobbyScreen(LobbyRoster roster) { this(roster, false, null); }

    public LobbyScreen(LobbyRoster roster, boolean host, Runnable onStartGame) {
        super("Deusto Murder · The Courtyard");
        this.roster = java.util.Objects.requireNonNull(roster);
        this.host = host;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(680, 500));
        setSize(1160, 800);
        setLocationRelativeTo(null);

        scene.setLayout(new BorderLayout());
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(21, 25, 0, 21));
        JPanel identity = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        identity.setOpaque(false);
        identity.add(new JLabel(new Emblem()));
        JPanel titles = new JPanel(new GridLayout(2, 1));
        titles.setOpaque(false);
        titles.add(label("D E U S T O   M U R D E R", new Font("SansSerif", Font.BOLD, 10), GOLD));
        titles.add(label("The Courtyard", new Font("Georgia", Font.PLAIN, 28), CREAM));
        identity.add(titles);
        header.add(identity, BorderLayout.WEST);
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));
        tools.setOpaque(false);
        JButton settings = button("Settings", "Display and preferences", NoirActionButton.Style.SECONDARY);
        settings.setPreferredSize(new Dimension(185, 44));
        settings.addActionListener(e -> settings(settings));
        tools.add(settings);
        profile.addActionListener(e -> ProfileStatisticsDialog.open(this, this::changePicture));
        profile.getAccessibleContext().setAccessibleName("My profile and statistics");
        profile.setPreferredSize(new Dimension(39, 39));
        tools.add(profile);
        header.add(tools, BorderLayout.EAST);
        scene.add(header, BorderLayout.NORTH);

        JPanel footer = new JPanel(new BorderLayout(8, 8));
        footer.setBackground(INK);
        footer.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(107,88,60)),
                BorderFactory.createEmptyBorder(12, 21, 12, 21)));
        JPanel session = new JPanel(new GridLayout(2,1));
        session.setOpaque(false);
        count.setFont(new Font("Georgia", Font.BOLD, 17));
        count.setForeground(CREAM);
        matchStatus.setForeground(MUTED);
        matchStatus.setFont(new Font("SansSerif", Font.PLAIN, 12));
        session.add(count);
        session.add(matchStatus);
        footer.add(session, BorderLayout.NORTH);
        JPanel controls = new JPanel(new GridLayout(0, host && onStartGame != null ? 4 : 3, 8, 8));
        controls.setOpaque(false);
        JButton leave = button("Leave", "Return to the main menu", NoirActionButton.Style.DANGER);
        leave.addActionListener(e -> dispose());
        JButton serverInfo = button("Server", "Connection details", NoirActionButton.Style.SECONDARY);
        serverInfo.addActionListener(e -> JOptionPane.showMessageDialog(this,
                new String[]{hostname, ip + "  ·  Port " + port}, "Server information", JOptionPane.INFORMATION_MESSAGE));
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
        copyFeedback.setFont(new Font("Georgia", Font.BOLD, 12));
        copyFeedback.setPreferredSize(new Dimension(0, 20));
        footer.add(copyFeedback, BorderLayout.SOUTH);
        // Keep the full two-line Noir buttons readable at smaller window sizes.
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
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
        body.add(scene);
        body.add(footer, BorderLayout.SOUTH);
        setContentPane(body);
        installAdministrativeShortcut();
        roster.setOnChanged(this::refresh);
        refresh();
        setVisible(true);
        async(() -> ServerCode.Encode(ip, port, hostname), result -> {
            code = result;
            copy.setEnabled(true);
        }, true);
        async(() -> {
            BufferedImage local = Files.isRegularFile(PROFILE) ? ImageIO.read(PROFILE.toFile()) : null;
            return local != null ? local : new LobbyAssets(null).readImage("DefaultProfile.jpg");
        }, profile::setPicture, false);
        loadMotionPreference();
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
        if (copyFeedbackTimer != null) copyFeedbackTimer.stop();
        copyFeedback.setText(" ");
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard()
                    .setContents(new StringSelection(code), null);
            copyFeedback.setText("\u2713 Code copied successfully");
            copyFeedback.setForeground(new Color(130, 195, 150));
            long startedAt = System.nanoTime();
            copyFeedbackTimer = new Timer(16, e -> {
                double elapsed = (System.nanoTime() - startedAt) / 1_000_000.0;
                if (disposed || elapsed >= 1600) {
                    ((Timer) e.getSource()).stop();
                    copyFeedback.setText(" ");
                    return;
                }
                int alpha = (int) (255 * Math.min(1.0, (1600 - elapsed) / 300.0));
                copyFeedback.setForeground(new Color(130, 195, 150, alpha));
            });
            copyFeedbackTimer.start();
        } catch (IllegalStateException ex) {
            JOptionPane.showInputDialog(this, "Copy this invite code", code);
        }
    }

    private void settings(Component anchor) {
        JPopupMenu menu = new JPopupMenu();
        JCheckBoxMenuItem shadow = new JCheckBoxMenuItem("Character shadows", shadows);
        JCheckBoxMenuItem reflection = new JCheckBoxMenuItem("Floor reflections", reflections);
        shadow.addActionListener(e -> { shadows = shadow.isSelected(); scene.setEffects(shadows, reflections); });
        reflection.addActionListener(e -> { reflections = reflection.isSelected(); scene.setEffects(shadows, reflections); });
        menu.add(shadow);
        menu.add(reflection);
        menu.addSeparator();
        JMenuItem settings = new JMenuItem("Game settings…");
        settings.addActionListener(e -> {
            new SettingsDialog(this).setVisible(true);
            loadMotionPreference();
        });
        menu.add(settings);
        menu.show(anchor, 0, anchor.getHeight());
    }

    private void loadMotionPreference() {
        async(() -> {
            ApplicationContext context = ApplicationContext.getInstance();
            return context.isInitialized() && !context.getSettingsService()
                    .getBoolean(context.getLocalPlayerId(), SettingKey.ANIMATIONS_ENABLED);
        }, scene::setReducedMotion, false);
    }

    private void changePicture() {
        if (savingPicture) return;
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Images (*.png, *.jpg, *.jpeg)", "png", "jpg", "jpeg"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path selected = chooser.getSelectedFile().toPath();
        savingPicture = true;
        new SwingWorker<BufferedImage, Void>() {
            private Exception databaseError;
            @Override protected BufferedImage doInBackground() throws Exception {
                BufferedImage src = ImageIO.read(selected.toFile());
                if (src == null) throw new IOException("Unsupported image format");
                double k = Math.min(1, 512.0 / Math.max(src.getWidth(), src.getHeight()));
                BufferedImage out = new BufferedImage(Math.max(1,(int)(src.getWidth()*k)),
                        Math.max(1,(int)(src.getHeight()*k)), BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = out.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.drawImage(src,0,0,out.getWidth(),out.getHeight(),null);
                g.dispose();
                Files.createDirectories(PROFILE.getParent());
                Path temporary = Files.createTempFile(PROFILE.getParent(), "lobby-profile-", ".png");
                try {
                    if (!ImageIO.write(out, "png", temporary.toFile())) throw new IOException("PNG writer unavailable");
                    Files.move(temporary, PROFILE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                } finally {
                    Files.deleteIfExists(temporary);
                }
                roster.updateLocalPicture(out);
                try {
                    ApplicationContext.getInstance().getProfileService().updateProfileImage(PROFILE);
                } catch (Exception ex) { databaseError = ex; }
                return out;
            }
            @Override protected void done() {
                savingPicture = false;
                if (disposed) return;
                try {
                    profile.setPicture(get());
                    if (databaseError != null) error("Picture saved locally. Database update failed: " + databaseError.getMessage());
                } catch (Exception ex) { error("Could not save picture: " + ex.getMessage()); }
            }
        }.execute();
    }

    private <T> void async(Callable<T> task, java.util.function.Consumer<T> success, boolean showError) {
        new SwingWorker<T,Void>() {
            @Override protected T doInBackground() throws Exception { return task.call(); }
            @Override protected void done() {
                if (disposed) return;
                try { success.accept(get()); }
                catch (Exception ex) { if (showError) error(ex.getMessage()); }
            }
        }.execute();
    }
    private void error(String message) {
        CustomOptionPane.showMessageDialog(this, null, message, CustomOptionPane.ERROR);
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

    /** Brass keyhole on the title plate, drawn at device resolution. */
    private static final class Emblem implements Icon {
        @Override public int getIconWidth() { return 36; }
        @Override public int getIconHeight() { return 49; }
        @Override public void paintIcon(Component c, Graphics graphics, int x, int y) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.translate(x,y);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            Path2D diamond = new Path2D.Double();
            diamond.moveTo(18,2); diamond.lineTo(35,24); diamond.lineTo(18,46); diamond.lineTo(1,24); diamond.closePath();
            g.setColor(new Color(18,22,23,180)); g.fill(diamond);
            g.setColor(GOLD); g.draw(diamond);
            g.fillOval(14,17,8,8);
            g.fillPolygon(new int[]{17,19,21,15}, new int[]{22,22,32,32},4);
            g.dispose();
        }
    }

    @Override public void dispose() {
        disposed = true;
        if (copyFeedbackTimer != null) copyFeedbackTimer.stop();
        roster.setOnChanged(null);
        scene.close();
        super.dispose();
    }

    private void installAdministrativeShortcut() {

        if (!host) {

            return;
        }

        getRootPane()

                .getInputMap(
                        JComponent.WHEN_IN_FOCUSED_WINDOW
                )

                .put(

                        KeyStroke.getKeyStroke(
                                "ctrl shift F12"
                        ),

                        "openAdministrativeTerminal"
                );

        getRootPane()

                .getActionMap()

                .put(

                        "openAdministrativeTerminal",

                        new AbstractAction() {

                            @Override
                            public void actionPerformed(
                                    ActionEvent event
                            ) {

                                ApplicationContext context =
                                        ApplicationContext.getInstance();

                                if (!context.isInitialized()) {

                                    return;
                                }

                                boolean developerAccess =

                                        Boolean.getBoolean(
                                                "deustomurder.localAdmin"
                                        )

                                                && Boolean.getBoolean(
                                                "deustomurder.debug.skipRootDiscovery"
                                        );

                                boolean discovered =

                                        context.getLoreManager()
                                                .hasDiscovered(
                                                        LoreDiscovery.PERSONNEL_000
                                                );

                                if (!developerAccess
                                        && !discovered) {

                                    return;
                                }

                                context.getAdminService()

                                        .ifPresent(service ->

                                                new RootTerminalDialog(

                                                        LobbyScreen.this,

                                                        service

                                                ).open()
                                        );
                            }
                        }
                );
    }

}
