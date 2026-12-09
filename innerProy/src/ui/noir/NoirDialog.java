package ui.noir;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
/**
 * Represents the noir dialog.
 * Extends <code>JDialog</code>.
 */
public class NoirDialog extends JDialog {
    /** Body panel stored as <code>JPanel</code>. */
    private final JPanel bodyPanel;
    /** Drag offset stored as <code>Point</code>. */
    private Point dragOffset;
    /** Title reveal stored as <code>double</code>. */
    private double titleReveal = 1.0;
    /** Title reveal started at stored as <code>long</code>. */
    private long titleRevealStartedAt;
    /** Animated header stored as <code>JPanel</code>. */
    private JPanel animatedHeader;
    /** Title reveal timer stored as <code>Timer</code>. */
    private final Timer titleRevealTimer = ui.settings.AnimationFrameRate.timer(e -> updateTitleReveal());
    /** Fade duration stored as <code>int</code>. */
    private static final int FADE_DURATION = 240;
    /** Initial opacity stored as <code>float</code>. */
    private static final float INITIAL_OPACITY = 0.15f;
    /** Fade started at stored as <code>long</code>. */
    private long fadeStartedAt;
    /** Fade timer stored as <code>Timer</code>. */
    private final Timer fadeTimer = ui.settings.AnimationFrameRate.timer(e -> updateFadeAnimation());
    /** Close ms stored as <code>int</code>. */
    private static final int CLOSE_MS = 220;
    /** Close started at stored as <code>long</code>. */
    private long closeStartedAt;
    /** Close progress stored as <code>double</code>. */
    private double closeProgress;
    /** Previous glass stored as <code>Component</code>. */
    private Component previousGlass;
    /** Closing glass stored as <code>JComponent</code>. */
    private JComponent closingGlass;
    /** Native close fade stored as <code>boolean</code>. */
    private boolean nativeCloseFade;
    /** Close timer stored as <code>Timer</code>. */
    private final Timer closeTimer = ui.settings.AnimationFrameRate.timer(e -> updateCloseAnimation());
    /**
     * Creates a new <code>NoirDialog</code>.
     *
     * @param owner owner (<code>Window</code>)
     * @param title title (<code>String</code>)
     * @param subtitle subtitle (<code>String</code>)
     * @param modality modality (<code>Dialog.ModalityType</code>)
     */
    public NoirDialog( Window owner, String title, String subtitle, Dialog.ModalityType modality ) {
        super(owner, title, modality);
        setUndecorated(true);
        setResizable(false);
        setDefaultCloseOperation(HIDE_ON_CLOSE);
        JPanel root = new JPanel( new BorderLayout(0, 10) );
        root.setBackground(NoirTheme.BACKGROUND);
        root.setBorder( BorderFactory.createCompoundBorder( BorderFactory.createLineBorder( NoirTheme.GOLD ),
                BorderFactory.createCompoundBorder( BorderFactory.createEmptyBorder( 4, 4, 4, 4 ),
                        BorderFactory.createCompoundBorder( BorderFactory.createLineBorder(
                                NoirTheme.INNER_BORDER ), BorderFactory.createEmptyBorder(
                                14, 16, 14, 16 ) ) ) ) );
        JPanel header = createHeader( title, subtitle );
        animatedHeader = header;
        root.add( header, BorderLayout.NORTH );
        bodyPanel = new JPanel( new BorderLayout() );
        bodyPanel.setOpaque(false);
        root.add( bodyPanel, BorderLayout.CENTER );
        setContentPane(root);
        getRootPane().getInputMap( JComponent.WHEN_IN_FOCUSED_WINDOW ).put( KeyStroke.getKeyStroke("ESCAPE"),
                "closeDialog" );
        getRootPane().getActionMap().put( "closeDialog", new AbstractAction() {
                    @Override
                    public void actionPerformed( ActionEvent e ) {
                        animateCloseRequest();
                    }
                }
        );
    }

    /**
     * Creates the header.
     *
     * @param title title (<code>String</code>)
     * @param subtitle subtitle (<code>String</code>)
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createHeader( String title, String subtitle ) {
        JPanel header = new JPanel( new BorderLayout(12, 8) );
        header.setOpaque(false);
        JPanel titles = new JPanel() {
            @Override
            protected void paintChildren(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                double eased = 1.0 - Math.pow(1.0 - titleReveal, 3);
                g2.setComposite(AlphaComposite.SrcOver.derive((float) eased));
                g2.translate(-8 * (1.0 - eased), 0);
                super.paintChildren(g2);
                g2.dispose();
            }
        };
        titles.setLayout( new BoxLayout( titles, BoxLayout.Y_AXIS ) );
        titles.setOpaque(false);
        JLabel brandLabel = new JLabel( "DEUSTOMURDER / CONFIDENTIAL" );
        brandLabel.setFont( NoirTheme.SUBTITLE_FONT );
        brandLabel.setForeground( NoirTheme.GOLD );
        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont( new Font( "Georgia", Font.BOLD, 24 ) );
        titleLabel.setForeground( NoirTheme.TEXT );
        JLabel subtitleLabel = new JLabel(subtitle);
        subtitleLabel.setFont( NoirTheme.BODY_FONT );
        subtitleLabel.setForeground( NoirTheme.SECONDARY_TEXT );
        titles.add(brandLabel);
        titles.add( Box.createVerticalStrut(8) );
        titles.add(titleLabel);
        titles.add( Box.createVerticalStrut(5) );
        titles.add(subtitleLabel);
        header.add( titles, BorderLayout.CENTER );
        JPanel closeContainer = new JPanel( new FlowLayout( FlowLayout.RIGHT, 0, 0 ) );
        closeContainer.setOpaque(false);
        closeContainer.add( createCloseButton() );
        header.add( closeContainer, BorderLayout.EAST );
        JPanel separator = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                int width = getWidth();
                double eased = 1.0 - Math.pow(1.0 - titleReveal, 3);
                g.setColor(NoirTheme.BORDER);
                g.fillRect(0, 0, width, getHeight());
                int length = (int) Math.round(width * eased);
                if (titleReveal < 1.0 && length > 0) {
                    g.setColor(blend(NoirTheme.BORDER, NoirTheme.GOLD,
                            Math.sin(Math.PI * titleReveal)));
                    g.fillRect(0, 0, length, getHeight());
                }
            }
        };
        separator.setOpaque(false);
        separator.setPreferredSize( new Dimension(1, 1) );
        header.add( separator, BorderLayout.SOUTH );
        header.addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) == 0) return;
            if (header.isShowing()) {
                titleReveal = 0.0;
                titleRevealStartedAt = System.nanoTime();
                titleRevealTimer.restart();
                header.repaint();
            } else {
                stopTitleReveal();
            }
        });
        installDragging(header);
        installDragging(titles);
        installDragging(brandLabel);
        installDragging(titleLabel);
        installDragging(subtitleLabel);
        return header;
    }

    /**
     * Updates the title reveal.
     */
    private void updateTitleReveal() {
        if (animatedHeader == null || !animatedHeader.isShowing()) {
            stopTitleReveal();
            return;
        }
        titleReveal = Math.min(1.0, (System.nanoTime() - titleRevealStartedAt) / 550_000_000.0);
        if (titleReveal >= 1.0) titleRevealTimer.stop();
        animatedHeader.repaint();
    }

    /**
     * Stops the title reveal.
     */
    private void stopTitleReveal() {
        titleRevealTimer.stop();
        titleReveal = 1.0;
        if (animatedHeader != null) animatedHeader.repaint();
    }

    /**
     * Creates the close button.
     *
     * @return the resulting <code>JButton</code> value
     */
    private JButton createCloseButton() {
        JButton button = new JButton() {
            private double hoverProgress = 0.0;
            private double pressProgress = 0.0;
            private final Timer hoverTimer = new Timer( 16, e -> updateAnimation() );
            {
                getModel().addChangeListener(e -> {
                    if (isShowing() && !hoverTimer.isRunning()) {
                        hoverTimer.start();
                    }
                });
            }
            private void updateAnimation() {
                if (!isShowing()) {
                    hoverTimer.stop();
                    return;
                }
                double targetHover = isEnabled() && getModel().isRollover() ? 1.0 : 0.0;
                double targetPress = isEnabled() && getModel().isPressed() && getModel().isArmed() ? 1.0 : 0.0;
                hoverProgress += (targetHover - hoverProgress) * 0.20;
                pressProgress += (targetPress - pressProgress) * 0.28;
                if (Math.abs( targetHover - hoverProgress ) < 0.005 && Math.abs( targetPress - pressProgress
                ) < 0.005) {
                    hoverProgress = targetHover;
                    pressProgress = targetPress;
                    hoverTimer.stop();
                }
                repaint();
            }
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint( RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON );
                    int width = getWidth();
                    int height = getHeight();
                    double scale = 1.0 - pressProgress * 0.08;
                    g2.translate( width / 2.0, height / 2.0 );
                    g2.scale(scale, scale);
                    g2.translate( -width / 2.0, -height / 2.0 );
                    Color background = blend( NoirTheme.SURFACE, NoirTheme.DARK_CRIMSON, hoverProgress );
                    background = blend( background, NoirTheme.CRIMSON, pressProgress );
                    g2.setColor(background);
                    g2.fillRoundRect( 1, 1, width - 3, height - 3, 8, 8 );
                    g2.setColor( hasFocus() ? NoirTheme.GOLD : blend( NoirTheme.BORDER, NoirTheme.GOLD, hoverProgress
                    ) );
                    g2.drawRoundRect( 1, 1, width - 3, height - 3, 8, 8 );
                    int x = width / 2;
                    int y = height / 2;
                    if (hoverProgress > 0.001) {
                        Color gold = NoirTheme.GOLD;
                        g2.setColor(new Color(gold.getRed(), gold.getGreen(),
                                gold.getBlue(), (int) (150 * hoverProgress)));
                        g2.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        g2.drawArc(x - 11, y - 11, 22, 22, 90, -(int) Math.round(360 * hoverProgress));
                    }
                    g2.setColor(NoirTheme.TEXT);
                    g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.rotate(Math.toRadians(15 * hoverProgress), x, y);
                    g2.drawLine( x - 5, y - 5, x + 5, y + 5 );
                    g2.drawLine( x + 5, y - 5, x - 5, y + 5 );
                } finally {
                    g2.dispose();
                }
            }
            @Override
            public void removeNotify() {
                hoverTimer.stop();
                hoverProgress = 0.0;
                pressProgress = 0.0;
                super.removeNotify();
            }
        };
        button.setPreferredSize( new Dimension(34, 34) );
        button.setOpaque(false);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setRolloverEnabled(true);
        button.setToolTipText("Close");
        button.getAccessibleContext() .setAccessibleName("Close");
        button.setCursor( Cursor.getPredefinedCursor( Cursor.HAND_CURSOR ) );
        button.addActionListener( event -> animateCloseRequest() );
        return button;
    }

    /**
     * Performs the install dragging operation.
     *
     * @param component component (<code>Component</code>)
     */
    private void installDragging( Component component ) {
        MouseAdapter adapter = new MouseAdapter() {
            @Override
            public void mousePressed( MouseEvent event ) {
                if (!SwingUtilities .isLeftMouseButton(event)) {
                    return;
                }
                dragOffset = new Point( event.getXOnScreen() - getX(), event.getYOnScreen() - getY() );
            }
            @Override
            public void mouseDragged( MouseEvent event ) {
                if (dragOffset == null) {
                    return;
                }
                setLocation( event.getXOnScreen() - dragOffset.x, event.getYOnScreen() - dragOffset.y );
            }
            @Override
            public void mouseReleased( MouseEvent event ) {
                dragOffset = null;
            }
        };
        component.addMouseListener(adapter);
        component.addMouseMotionListener(adapter);
    }

    /**
     * Sets the body.
     *
     * @param component component (<code>JComponent</code>)
     */
    public void setBody(JComponent component) {
        bodyPanel.removeAll();
        bodyPanel.add( component, BorderLayout.CENTER );
        bodyPanel.revalidate();
        bodyPanel.repaint();
    }

    /**
     * Returns the result of the supports fade animation operation.
     *
     * @return the result of the check
     */
    private boolean supportsFadeAnimation() {
        GraphicsConfiguration configuration = getGraphicsConfiguration();
        if (configuration == null || !isUndecorated()) {
            return false;
        }
        GraphicsDevice device = configuration.getDevice();
        return device.isWindowTranslucencySupported( GraphicsDevice.WindowTranslucency .TRANSLUCENT )
                && device.getFullScreenWindow() != this;
    }

    /**
     * Applies the opacity.
     *
     * @param opacity opacity (<code>float</code>)
     * @return the result of the check
     */
    private boolean applyOpacity(float opacity) {
        try {
            setOpacity(opacity);
            return true;
        } catch (UnsupportedOperationException | IllegalComponentStateException e) {
            return false;
        }
    }

    /**
     * Updates the fade animation.
     */
    private void updateFadeAnimation() {
        if (!isShowing()) {
            stopFadeAnimation();
            return;
        }
        double elapsed = (System.nanoTime() - fadeStartedAt) / 1_000_000.0;
        double progress = Math.min( 1.0, elapsed / FADE_DURATION );
        double eased = 1.0 - Math.pow( 1.0 - progress, 3 );
        float opacity = (float) ( INITIAL_OPACITY + (1.0 - INITIAL_OPACITY) * eased );
        if (!applyOpacity(opacity)) {
            stopFadeAnimation();
            return;
        }
        if (progress >= 1.0) {
            stopFadeAnimation();
        }
    }

    /**
     * Stops the fade animation.
     */
    private void stopFadeAnimation() {
        fadeTimer.stop();
        if (getOpacity() != 1.0f) {
            applyOpacity(1.0f);
        }
    }

    /**
     * Sets the visible.
     *
     * @param visible visible (<code>boolean</code>)
     */
    @Override
    public void setVisible(boolean visible) {
        if (fadeTimer == null) {
            super.setVisible(visible);
            return;
        }
        if (!visible) {
            if (closeTimer != null) cancelCloseAnimation();
            fadeTimer.stop();
            super.setVisible(false);
            if (getOpacity() != 1.0f) {
                applyOpacity(1.0f);
            }
            return;
        }
        if (isVisible()) {
            super.setVisible(true);
            return;
        }
        if (supportsFadeAnimation() && applyOpacity(INITIAL_OPACITY)) {
            fadeStartedAt = System.nanoTime();
            fadeTimer.restart();
        }
        super.setVisible(true);
    }

    /**
     * Performs the animate close request operation.
     */
    private void animateCloseRequest() {
        if (closeTimer.isRunning()) return;
        if (!isShowing() || getDefaultCloseOperation() == DO_NOTHING_ON_CLOSE
                || getGlassPane().isVisible() || getRootPane().getWidth() <= 0
                || getRootPane().getHeight() <= 0) {
            closeDialog();
            return;
        }
        stopFadeAnimation();
        stopTitleReveal();
        JRootPane root = getRootPane();
        BufferedImage snapshot = new BufferedImage(root.getWidth(), root.getHeight(),
                BufferedImage.TYPE_INT_RGB);
        Graphics2D capture = snapshot.createGraphics();
        try { root.printAll(capture); } finally { capture.dispose(); }
        previousGlass = getGlassPane();
        closeProgress = 0;
        nativeCloseFade = supportsFadeAnimation();
        closingGlass = new JComponent() {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                try {
                    g.setColor(NoirTheme.BACKGROUND);
                    g.fillRect(0, 0, getWidth(), getHeight());
                    double eased = closeProgress * closeProgress;
                    double scale = 1 - .06 * eased;
                    int w = (int) Math.round(getWidth() * scale);
                    int h = (int) Math.round(getHeight() * scale);
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                            RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    if (!nativeCloseFade) g.setComposite(AlphaComposite.SrcOver.derive(
                            (float) Math.max(0, 1 - closeProgress)));
                    g.drawImage(snapshot, (getWidth() - w) / 2, (getHeight() - h) / 2, w, h, null);
                } finally { g.dispose(); }
            }
        };
        closingGlass.addMouseListener(new MouseAdapter() {});
        closingGlass.addMouseMotionListener(new MouseMotionAdapter() {});
        closingGlass.addMouseWheelListener(e -> e.consume());
        setGlassPane(closingGlass);
        closingGlass.setVisible(true);
        closeStartedAt = System.nanoTime();
        closeTimer.start();
    }

    /**
     * Updates the close animation.
     */
    private void updateCloseAnimation() {
        if (!isShowing() || closingGlass == null) {
            cancelCloseAnimation();
            return;
        }
        closeProgress = Math.min(1, (System.nanoTime() - closeStartedAt) / (CLOSE_MS * 1_000_000.0));
        if (nativeCloseFade && !applyOpacity((float) Math.max(.02, 1 - closeProgress))) {
            nativeCloseFade = false;
            applyOpacity(1f);
        }
        closingGlass.repaint();
        if (closeProgress >= 1) {
            closeTimer.stop();
            try { closeDialog(); } finally { cancelCloseAnimation(); }
        }
    }

    /**
     * Cancels the close animation.
     */
    private void cancelCloseAnimation() {
        closeTimer.stop();
        if (closingGlass != null) {
            closingGlass.setVisible(false);
            if (getGlassPane() == closingGlass && previousGlass != null) setGlassPane(previousGlass);
            closingGlass = null;
            previousGlass = null;
            if (getOpacity() != 1f) applyOpacity(1f);
            getRootPane().repaint();
        }
    }

    /**
     * Closes the dialog.
     * Delegates to <code>dispatchEvent</code>.
     */
    public void closeDialog() {
        dispatchEvent( new WindowEvent( this, WindowEvent.WINDOW_CLOSING ) );
    }

    /**
     * Opens the value or state handled by this method.
     */
    public void open() {
        setLocationRelativeTo(getOwner());
        setVisible(true);
    }

    /**
     * Returns the result of the blend operation.
     *
     * @param from from (<code>Color</code>)
     * @param to to (<code>Color</code>)
     * @param progress progress (<code>double</code>)
     * @return the resulting <code>Color</code> value
     */
    private static Color blend( Color from, Color to, double progress ) {
        progress = Math.max( 0, Math.min(1, progress) );
        return new Color( (int) ( from.getRed() + (to.getRed() - from.getRed()) * progress ), (int) ( from.getGreen()
                + (to.getGreen() - from.getGreen()) * progress ), (int) ( from.getBlue()
                + (to.getBlue() - from.getBlue()) * progress ) );
    }

    /**
     * Performs the dispose operation.
     */
    @Override
    public void dispose() {
        if (closeTimer != null) cancelCloseAnimation();
        if (titleRevealTimer != null) stopTitleReveal();
        if (fadeTimer != null) {
            stopFadeAnimation();
        }
        super.dispose();
    }
}
