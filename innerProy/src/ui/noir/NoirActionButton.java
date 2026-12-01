package ui.noir;
import ui.SoundEffect;
import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
public final class NoirActionButton extends JButton {
    public enum Style {
        PRIMARY,
        SECONDARY,
        DANGER
    }
    private static final Color TEXT = NoirTheme.TEXT;
    private final String subtitle;
    private final Style style;
    // ANIMATION SETTINGS
    private static final double HOVER_SPEED = 0.18;
    private static final double PRESS_SPEED = 0.26;
    private static final double PRESS_SCALE = 0.045;
    private static final double ENABLE_SPEED = 0.22;
    private static final double FOCUS_SPEED = 0.28;
    private static final int SHINE_DURATION = 550;
    private static final int RIPPLE_DURATION = 420;
    private Point rippleOrigin;
    private long rippleStartedAt;
    private double rippleProgress = 1.0;
    private double hoverProgress = 0.0;
    private double pressProgress = 0.0;
    private double enabledProgress = 1.0;
    private double focusProgress = 0.0;
    private double shineProgress = 1.0;
    private long shineStartedAt;
    private boolean shining = false;
    private final Timer animationTimer =
            new Timer(16, e -> updateAnimation());
    // CONSTRUCTOR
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
        // SOUND AND SHINE EFFECT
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
        // ANIMATE BUTTON MODEL CHANGES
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
    // ANIMATION MANAGEMENT
    private void startAnimation() {
        if (!isShowing()) {
            enabledProgress = isEnabled() ? 1.0 : 0.0;
            focusProgress = isEnabled() && hasFocus() ? 1.0 : 0.0;
            return;
        }
        if (!animationTimer.isRunning()) {
            animationTimer.start();
        }
    }
    private void startShine() {
        shineProgress = 0.0;
        shineStartedAt = System.nanoTime();
        shining = true;
        startAnimation();
    }
    private void updateAnimation() {
        if (!isShowing()) {
            enabledProgress = isEnabled() ? 1.0 : 0.0;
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
        double enabledTarget = isEnabled() ? 1.0 : 0.0;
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
                && !shining && rippleProgress >= 1.0) {
            hoverProgress = hoverTarget;
            pressProgress = pressTarget;
            enabledProgress = enabledTarget;
            focusProgress = focusTarget;
            animationTimer.stop();
        }
        repaint();
    }
    // MAIN RENDERING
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
            // PRESS SCALE ANIMATION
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
            // BUTTON COLORS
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
            // ANIMATED INTERACTION STATES
            background = blend(background, background.brighter(), hoverProgress);
            background = blend(background, background.darker(), pressProgress * 0.8);
            border = blend(border, new Color(241, 210, 157), hoverProgress);
            background = blend(NoirTheme.PANEL, background, enabledProgress);
            foreground = blend(new Color(105, 92, 94), foreground, enabledProgress);
            border = blend(NoirTheme.INNER_BORDER, border, enabledProgress);
            Shape buttonShape =
                    new RoundRectangle2D.Double(
                            1,
                            1,
                            width - 3,
                            height - 3,
                            12,
                            12
                    );
            // BACKGROUND
            g2.setColor(background);
            g2.fill(buttonShape);
            // GOLDEN HOVER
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
            // BORDER
            g2.setColor(border);
            g2.setStroke(new BasicStroke(1f));
            g2.draw(buttonShape);
            if (focusProgress > 0.005 && width > 10 && height > 10) {
                int alpha = (int) Math.round(220 * focusProgress);
                g2.setColor(new Color(241, 210, 157, alpha));
                g2.setStroke(new BasicStroke(1.5f));
                g2.draw(new RoundRectangle2D.Double(
                        4, 4, width - 9, height - 9, 9, 9));
            }
            // ICON
            g2.setColor(foreground);
            drawIcon(
                    g2,
                    14,
                    height / 2 - 10
            );
            // TITLE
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
            // SUBTITLE
            g2.setFont(new Font(
                    "Arial",
                    Font.PLAIN,
                    10
            ));
            g2.setColor(style == Style.PRIMARY
                    ? foreground
                    : blend(new Color(105, 92, 94), TEXT, enabledProgress));
            if (subtitle != null) {
                g2.drawString(
                        subtitle,
                        45,
                        32
                );
            }
            // ANIMATED ARROW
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
        } finally {
            g2.dispose();
        }
    }
    // GOLDEN HOVER GLOW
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
    // METALLIC SHINE ANIMATION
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
    // BUTTON ICONS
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
                    // DICE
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
                    // NOTEBOOK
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
                    // ACCUSATION
                    g2.drawOval(1, 1, 18, 18);
                    g2.drawLine(10, 5, 10, 12);
                    g2.fillOval(9, 15, 2, 2);
                }
            }
        } finally {
            g2.dispose();
        }
    }
    // COLOR INTERPOLATION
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
    // COMPONENT LIFECYCLE
    @Override
    public void addNotify() {
        super.addNotify();
        enabledProgress = isEnabled() ? 1.0 : 0.0;
        focusProgress = isEnabled() && hasFocus() ? 1.0 : 0.0;
        animationTimer.start();
    }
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
