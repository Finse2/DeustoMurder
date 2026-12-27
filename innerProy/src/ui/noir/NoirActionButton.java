package ui.noir;
import ui.SoundEffect;
import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
/**
 * Represents the noir action button.
 * Extends <code>JButton</code>.
 */
public final class NoirActionButton extends JButton {
    /**
     * Enumerates the supported style.
     */
    public enum Style {
        /** Enumeration value for primary. */
        PRIMARY,
        /** Enumeration value for secondary. */
        SECONDARY,
        /** Enumeration value for danger. */
        DANGER
    }
    /** Text stored as <code>Color</code>. */
    private static final Color TEXT = NoirTheme.TEXT;
    /** Subtitle stored as <code>String</code>. */
    private final String subtitle;
    /** Style stored as <code>Style</code>. */
    private final Style style;
    /** Hover speed stored as <code>double</code>. */
    private static final double HOVER_SPEED = 0.18;
    /** Press speed stored as <code>double</code>. */
    private static final double PRESS_SPEED = 0.26;
    /** Press scale stored as <code>double</code>. */
    private static final double PRESS_SCALE = 0.045;
    /** Enable speed stored as <code>double</code>. */
    private static final double ENABLE_SPEED = 0.22;
    /** Focus speed stored as <code>double</code>. */
    private static final double FOCUS_SPEED = 0.28;
    /** Shine duration stored as <code>int</code>. */
    private static final int SHINE_DURATION = 550;
    /** Ripple duration stored as <code>int</code>. */
    private static final int RIPPLE_DURATION = 420;
    /** Loading stored as <code>boolean</code>. */
    private boolean loading;
    /** Enabled before loading stored as <code>boolean</code>. */
    private boolean enabledBeforeLoading;
    /** Loading started at stored as <code>long</code>. */
    private long loadingStartedAt;
    /** Ripple origin stored as <code>Point</code>. */
    private Point rippleOrigin;
    /** Ripple started at stored as <code>long</code>. */
    private long rippleStartedAt;
    /** Ripple progress stored as <code>double</code>. */
    private double rippleProgress = 1.0;
    /** Hover progress stored as <code>double</code>. */
    private double hoverProgress = 0.0;
    /** Press progress stored as <code>double</code>. */
    private double pressProgress = 0.0;
    /** Enabled progress stored as <code>double</code>. */
    private double enabledProgress = 1.0;
    /** Focus progress stored as <code>double</code>. */
    private double focusProgress = 0.0;
    /** Shine progress stored as <code>double</code>. */
    private double shineProgress = 1.0;
    /** Shine started at stored as <code>long</code>. */
    private long shineStartedAt;
    /** Shining stored as <code>boolean</code>. */
    private boolean shining = false;
    /** Animation timer stored as <code>Timer</code>. */
    private final Timer animationTimer =
            new Timer(16, e -> updateAnimation());
    /**
     * Creates a new <code>NoirActionButton</code>.
     *
     * @param title title (<code>String</code>)
     * @param subtitle subtitle (<code>String</code>)
     * @param style style (<code>Style</code>)
     */
    public NoirActionButton(
            String title,
            String subtitle,
            Style style
    ) {
        super(title);
        this.subtitle = subtitle;
        this.style = style;
        setOpaque(false);
        setBorderPainted(false);
        setContentAreaFilled(false);
        setFocusPainted(false);
        setRolloverEnabled(true);
        setCursor(
                Cursor.getPredefinedCursor(
                        Cursor.HAND_CURSOR
                )
        );
        setPreferredSize(new Dimension(280, 44));
        setMinimumSize(new Dimension(160, 44));
        setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 44)
        );
        setAlignmentX(Component.CENTER_ALIGNMENT);
        setToolTipText(subtitle);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent event) {
                if (isEnabled()) {
                    SoundEffect.playHover();
                    startShine();
                }
            }
            @Override
            public void mousePressed(MouseEvent event) {
                if (!isEnabled() || !SwingUtilities.isLeftMouseButton(event)) return;
                rippleOrigin = event.getPoint();
                rippleStartedAt = System.nanoTime();
                rippleProgress = 0.0;
                startAnimation();
            }
            @Override
            public void mouseExited(MouseEvent event) {
                startAnimation();
            }
        });
        addActionListener(
                event -> SoundEffect.playClick()
        );
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0) {
                if (isShowing()) startAnimation();
                else animationTimer.stop();
            }
        });
        getModel().addChangeListener(
                e -> startAnimation()
        );
        addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent e) {
                startAnimation();
            }
            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                startAnimation();
            }
        });
    }
    /**
     * Reports whether loading applies.
     * Reads <code>loading</code>.
     *
     * @return whether loading applies
     */
    public boolean isLoading() {
        return loading;
    }

    /**
     * Sets the loading.
     *
     * @param value value (<code>boolean</code>)
     */
    public void setLoading(boolean value) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> setLoading(value));
            return;
        }
        if (loading == value) return;
        if (value) {
            enabledBeforeLoading = isEnabled();
            loading = true;
            loadingStartedAt = System.nanoTime();
            getModel().setArmed(false);
            getModel().setPressed(false);
            shining = false;
            rippleProgress = 1.0;
            super.setEnabled(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        } else {
            loading = false;
            super.setEnabled(enabledBeforeLoading);
            setCursor(Cursor.getPredefinedCursor(isEnabled()
                    ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
        }
        startAnimation();
        repaint();
    }

    /**
     * Sets the enabled.
     *
     * @param enabled enabled (<code>boolean</code>)
     */
    @Override
    public void setEnabled(boolean enabled) {
        if (loading) {
            enabledBeforeLoading = enabled;
            super.setEnabled(false);
        } else {
            super.setEnabled(enabled);
        }
    }

    /**
     * Starts the animation.
     */
    private void startAnimation() {
        if (!isShowing()) {
            enabledProgress = isEnabled() || loading ? 1.0 : 0.0;
            focusProgress = isEnabled() && hasFocus() ? 1.0 : 0.0;
            return;
        }
        if (!animationTimer.isRunning()) {
            animationTimer.start();
        }
    }
    /**
     * Starts the shine.
     */
    private void startShine() {
        shineProgress = 0.0;
        shineStartedAt = System.nanoTime();
        shining = true;
        startAnimation();
    }
    /**
     * Updates the animation.
     */
    private void updateAnimation() {
        if (!isShowing()) {
            enabledProgress = isEnabled() || loading ? 1.0 : 0.0;
            focusProgress = isEnabled() && hasFocus() ? 1.0 : 0.0;
            rippleProgress = 1.0;
            animationTimer.stop();
            return;
        }
        boolean hovered = isEnabled()
                && (
                getModel().isRollover()
                        || isSelected()
        );
        boolean pressed = isEnabled()
                && getModel().isPressed()
                && getModel().isArmed();
        double hoverTarget = hovered ? 1.0 : 0.0;
        double pressTarget = pressed ? 1.0 : 0.0;
        double enabledTarget = isEnabled() || loading ? 1.0 : 0.0;
        enabledProgress += (enabledTarget - enabledProgress) * ENABLE_SPEED;
        double focusTarget = isEnabled() && hasFocus() ? 1.0 : 0.0;
        focusProgress += (focusTarget - focusProgress) * FOCUS_SPEED;
        hoverProgress +=
                (hoverTarget - hoverProgress)
                        * HOVER_SPEED;
        pressProgress +=
                (pressTarget - pressProgress)
                        * PRESS_SPEED;
        if (shining) {
            double elapsed =
                    (System.nanoTime() - shineStartedAt)
                            / 1_000_000.0;
            shineProgress = Math.min(
                    1.0,
                    elapsed / SHINE_DURATION
            );
            if (shineProgress >= 1.0) {
                shining = false;
            }
        }
        if (rippleProgress < 1.0) {
            rippleProgress = Math.min(1.0,
                    (System.nanoTime() - rippleStartedAt) / (RIPPLE_DURATION * 1_000_000.0));
            if (!isEnabled()) rippleProgress = 1.0;
        }
        if (Math.abs(hoverTarget - hoverProgress) < 0.005
                && Math.abs(pressTarget - pressProgress)
                < 0.005
                && Math.abs(enabledTarget - enabledProgress) < 0.005
                && Math.abs(focusTarget - focusProgress) < 0.005
                && !shining && rippleProgress >= 1.0 && !loading) {
            hoverProgress = hoverTarget;
            pressProgress = pressTarget;
            enabledProgress = enabledTarget;
            focusProgress = focusTarget;
            animationTimer.stop();
        }
        repaint();
    }
    /**
     * Paints the component.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g2 =
                (Graphics2D) graphics.create();
        try {
            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );
            g2.setRenderingHint(
                    RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON
            );
            int width = getWidth();
            int height = getHeight();
            if (width <= 3 || height <= 3) {
                return;
            }
            applyPressScale(g2, width, height);
            Palette palette = palette();
            paintBody(g2, palette, width, height);
            paintLabels(g2, palette.foreground(), width, height);
            if (loading) {
                paintLoadingDots(g2, width, height);
                return;
            }
            paintArrow(g2, palette.foreground(), width, height);
        } finally {
            g2.dispose();
        }
    }

    /** Colours of one frame, after hover, press and enabled blending. */
    private record Palette(Color background, Color foreground, Color border) {}

    /**
     * Shrinks the button around its centre while it is pressed.
     *
     * @param g2 g2 (<code>Graphics2D</code>)
     * @param width width (<code>int</code>)
     * @param height height (<code>int</code>)
     */
    private void applyPressScale(Graphics2D g2, int width, int height) {
        double scale = isEnabled()
                ? 1.0 - pressProgress * PRESS_SCALE
                : 1.0;
        g2.translate(
                width / 2.0,
                height / 2.0
        );
        g2.scale(scale, scale);
        g2.translate(
                -width / 2.0,
                -height / 2.0
        );
    }

    /**
     * Returns the colours for the current style and animation state.
     *
     * @return the palette
     */
    private Palette palette() {
        Color background = switch (style) {
            case PRIMARY ->
                    NoirTheme.DARK_CRIMSON;
            case SECONDARY ->
                    NoirTheme.SURFACE;
            case DANGER ->
                    NoirTheme.BACKGROUND;
        };
        Color foreground = switch (style) {
            case PRIMARY, SECONDARY ->
                    NoirTheme.TEXT;
            case DANGER ->
                    new Color(219, 135, 145);
        };
        Color border = switch (style) {
            case PRIMARY ->
                    NoirTheme.GOLD;
            case SECONDARY ->
                    NoirTheme.BORDER;
            case DANGER ->
                    NoirTheme.CRIMSON;
        };
        background = blend(background, background.brighter(), hoverProgress);
        background = blend(background, background.darker(), pressProgress * 0.8);
        border = blend(border, new Color(241, 210, 157), hoverProgress);
        background = blend(NoirTheme.PANEL, background, enabledProgress);
        foreground = blend(new Color(105, 92, 94), foreground, enabledProgress);
        border = blend(NoirTheme.INNER_BORDER, border, enabledProgress);
        return new Palette(background, foreground, border);
    }

    /**
     * Paints the background, effects, border and focus ring.
     *
     * @param g2 g2 (<code>Graphics2D</code>)
     * @param palette palette (<code>Palette</code>)
     * @param width width (<code>int</code>)
     * @param height height (<code>int</code>)
     */
    private void paintBody(Graphics2D g2, Palette palette, int width, int height) {
        Shape buttonShape =
                new RoundRectangle2D.Double(
                        1,
                        1,
                        width - 3,
                        height - 3,
                        12,
                        12
                );
        g2.setColor(palette.background());
        g2.fill(buttonShape);
        if (isEnabled()) {
            paintHoverGlow(
                    g2,
                    buttonShape,
                    width,
                    height
            );
            paintMetallicShine(
                    g2,
                    buttonShape,
                    width,
                    height
            );
        }
        paintRipple(g2, buttonShape);
        g2.setColor(palette.border());
        g2.setStroke(new BasicStroke(1f));
        g2.draw(buttonShape);
        if (focusProgress > 0.005 && width > 10 && height > 10) {
            int alpha = (int) Math.round(220 * focusProgress);
            g2.setColor(new Color(241, 210, 157, alpha));
            g2.setStroke(new BasicStroke(1.5f));
            g2.draw(new RoundRectangle2D.Double(
                    4, 4, width - 9, height - 9, 9, 9));
        }
    }

    /**
     * Paints the icon, title and subtitle, or the loading caption.
     *
     * @param g2 g2 (<code>Graphics2D</code>)
     * @param foreground foreground (<code>Color</code>)
     * @param width width (<code>int</code>)
     * @param height height (<code>int</code>)
     */
    private void paintLabels(Graphics2D g2, Color foreground, int width, int height) {
        g2.setColor(foreground);
        drawIcon(
                g2,
                14,
                height / 2 - 10
        );
        Shape textClip = g2.getClip();
        if (loading) g2.clipRect(43, 0, Math.max(0, width - 80), height);
        g2.setFont(new Font(
                "Georgia",
                Font.BOLD,
                13
        ));
        g2.drawString(
                getText(),
                45,
                18
        );
        g2.setFont(new Font(
                "Arial",
                Font.PLAIN,
                10
        ));
        g2.setColor(style == Style.PRIMARY
                ? foreground
                : blend(new Color(105, 92, 94), TEXT, enabledProgress));
        if (loading || subtitle != null) {
            g2.drawString(
                    loading ? "Processing..." : subtitle,
                    45,
                    32
            );
        }
        g2.setClip(textClip);
    }

    /**
     * Paints the trailing arrow, which slides right on hover.
     *
     * @param g2 g2 (<code>Graphics2D</code>)
     * @param foreground foreground (<code>Color</code>)
     * @param width width (<code>int</code>)
     * @param height height (<code>int</code>)
     */
    private void paintArrow(Graphics2D g2, Color foreground, int width, int height) {
        g2.setColor(foreground);
        g2.setStroke(new BasicStroke(
                1.5f,
                BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND
        ));
        int arrowX = width - 16
                + (isEnabled()
                ? (int) Math.round(
                hoverProgress * 4
        )
                : 0);
        int arrowY = height / 2;
        g2.drawLine(
                arrowX - 4,
                arrowY - 5,
                arrowX + 1,
                arrowY
        );
        g2.drawLine(
                arrowX + 1,
                arrowY,
                arrowX - 4,
                arrowY + 5
        );
    }
    /**
     * Paints the loading dots.
     *
     * @param g2 g2 (<code>Graphics2D</code>)
     * @param width width (<code>int</code>)
     * @param height height (<code>int</code>)
     */
    private void paintLoadingDots(Graphics2D g2, int width, int height) {
        double elapsed = (System.nanoTime() - loadingStartedAt) / 1_000_000_000.0;
        Color gold = NoirTheme.GOLD;
        for (int i = 0; i < 3; i++) {
            double phase = elapsed * Math.PI * 2 / 0.9 - i * Math.PI / 3;
            double lift = Math.max(0, Math.sin(phase));
            int x = width - 29 + i * 8;
            int y = (int) Math.round(height / 2.0 - 4 * lift);
            int alpha = (int) (120 + 135 * lift);
            g2.setColor(new Color(gold.getRed(), gold.getGreen(), gold.getBlue(), alpha));
            g2.fillOval(x - 2, y - 2, 5, 5);
        }
    }

    /**
     * Paints the ripple.
     *
     * @param graphics graphics (<code>Graphics2D</code>)
     * @param shape shape (<code>Shape</code>)
     */
    private void paintRipple(Graphics2D graphics, Shape shape) {
        if (rippleOrigin == null || rippleProgress >= 1.0 || !isEnabled()) return;
        double x = rippleOrigin.x, y = rippleOrigin.y;
        double maxRadius = Math.hypot(Math.max(x, getWidth() - x),
                Math.max(y, getHeight() - y));
        double radius = maxRadius * (1 - Math.pow(1 - rippleProgress, 2));
        int alpha = (int) (90 * (1 - rippleProgress));
        Graphics2D g = (Graphics2D) graphics.create();
        g.clip(shape);
        g.setColor(new Color(241, 210, 157, alpha));
        g.fill(new java.awt.geom.Ellipse2D.Double(x - radius, y - radius,
                radius * 2, radius * 2));
        g.dispose();
    }
    /**
     * Paints the hover glow.
     *
     * @param graphics graphics (<code>Graphics2D</code>)
     * @param shape shape (<code>Shape</code>)
     * @param width width (<code>int</code>)
     * @param height height (<code>int</code>)
     */
    private void paintHoverGlow(
            Graphics2D graphics,
            Shape shape,
            int width,
            int height
    ) {
        if (hoverProgress <= 0.001) {
            return;
        }
        Graphics2D g2 =
                (Graphics2D) graphics.create();
        try {
            g2.clip(shape);
            g2.setPaint(new GradientPaint(
                    0,
                    0,
                    new Color(
                            255,
                            215,
                            150,
                            (int) (38 * hoverProgress)
                    ),
                    width,
                    height,
                    new Color(255, 215, 150, 0)
            ));
            g2.fillRect(
                    0,
                    0,
                    width,
                    height
            );
        } finally {
            g2.dispose();
        }
    }
    /**
     * Paints the metallic shine.
     *
     * @param graphics graphics (<code>Graphics2D</code>)
     * @param shape shape (<code>Shape</code>)
     * @param width width (<code>int</code>)
     * @param height height (<code>int</code>)
     */
    private void paintMetallicShine(
            Graphics2D graphics,
            Shape shape,
            int width,
            int height
    ) {
        if (!shining) {
            return;
        }
        Graphics2D g2 =
                (Graphics2D) graphics.create();
        try {
            g2.clip(shape);
            float shineWidth =
                    Math.max(35, width * 0.25f);
            float position = (float) (
                    -shineWidth
                            + (width + shineWidth * 2)
                            * shineProgress
            );
            g2.setPaint(new LinearGradientPaint(
                    position - shineWidth,
                    0,
                    position + shineWidth,
                    height,
                    new float[]{
                            0f,
                            0.5f,
                            1f
                    },
                    new Color[]{
                            new Color(
                                    255, 225, 175, 0
                            ),
                            new Color(
                                    255, 225, 175, 65
                            ),
                            new Color(
                                    255, 225, 175, 0
                            )
                    }
            ));
            g2.fillRect(
                    0,
                    0,
                    width,
                    height
            );
        } finally {
            g2.dispose();
        }
    }
    /**
     * Draws the icon.
     *
     * @param graphics graphics (<code>Graphics2D</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     */
    private void drawIcon(
            Graphics2D graphics,
            int x,
            int y
    ) {
        Graphics2D g2 =
                (Graphics2D) graphics.create();
        try {
            g2.translate(x, y);
            g2.setStroke(new BasicStroke(
                    1.6f,
                    BasicStroke.CAP_ROUND,
                    BasicStroke.JOIN_ROUND
            ));
            switch (style) {
                case PRIMARY -> {
                    g2.drawRoundRect(
                            1, 1, 18, 18, 5, 5
                    );
                    g2.fillOval(4, 4, 3, 3);
                    g2.fillOval(13, 4, 3, 3);
                    g2.fillOval(8, 8, 3, 3);
                    g2.fillOval(4, 13, 3, 3);
                    g2.fillOval(13, 13, 3, 3);
                }
                case SECONDARY -> {
                    g2.drawRoundRect(
                            4, 1, 15, 19, 3, 3
                    );
                    for (int i = 4;
                         i <= 16;
                         i += 4) {
                        g2.drawLine(
                                1, i, 6, i
                        );
                    }
                    g2.drawLine(9, 6, 15, 6);
                    g2.drawLine(9, 10, 15, 10);
                    g2.drawLine(9, 14, 13, 14);
                }
                case DANGER -> {
                    g2.drawOval(1, 1, 18, 18);
                    g2.drawLine(10, 5, 10, 12);
                    g2.fillOval(9, 15, 2, 2);
                }
            }
        } finally {
            g2.dispose();
        }
    }
    /**
     * Returns the result of the blend operation.
     *
     * @param from from (<code>Color</code>)
     * @param to to (<code>Color</code>)
     * @param progress progress (<code>double</code>)
     * @return the resulting <code>Color</code> value
     */
    private static Color blend(
            Color from,
            Color to,
            double progress
    ) {
        progress = Math.max(
                0,
                Math.min(1, progress)
        );
        return new Color(
                (int) (
                        from.getRed()
                                + (to.getRed()
                                - from.getRed())
                                * progress
                ),
                (int) (
                        from.getGreen()
                                + (to.getGreen()
                                - from.getGreen())
                                * progress
                ),
                (int) (
                        from.getBlue()
                                + (to.getBlue()
                                - from.getBlue())
                                * progress
                ),
                (int) (
                        from.getAlpha()
                                + (to.getAlpha()
                                - from.getAlpha())
                                * progress
                )
        );
    }
    /**
     * Adds the notify.
     */
    @Override
    public void addNotify() {
        super.addNotify();
        enabledProgress = isEnabled() || loading ? 1.0 : 0.0;
        focusProgress = isEnabled() && hasFocus() ? 1.0 : 0.0;
        animationTimer.start();
    }
    /**
     * Removes the notify.
     */
    @Override
    public void removeNotify() {
        animationTimer.stop();
        hoverProgress = 0;
        pressProgress = 0;
        focusProgress = 0;
        shineProgress = 1;
        shining = false;
        rippleProgress = 1.0;
        rippleOrigin = null;
        super.removeNotify();
    }
}
