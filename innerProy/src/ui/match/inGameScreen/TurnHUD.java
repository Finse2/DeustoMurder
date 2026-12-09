package ui.match.inGameScreen;

import ui.noir.NoirTheme;
import ui.noir.NoirCircularProgress;
import javax.swing.*;
import java.awt.*;
import java.util.Objects;

/**
 * Represents the turn hud.
 * Extends <code>JPanel</code>.
 */
public final class TurnHUD extends JPanel {
    /** Move ms stored as <code>int</code>. */
    private static final int MOVE_MS = 220;
    /** Text ms stored as <code>int</code>. */
    private static final int TEXT_MS = 180;

    /** Player label stored as <code>FadeLabel</code>. */
    private final FadeLabel playerLabel = new FadeLabel("Waiting for turn");
    /** Dice label stored as <code>JLabel</code>. */
    private final JLabel diceLabel = new JLabel("DICE RESULT");
    /** Moves label stored as <code>JLabel</code>. */
    private final JLabel movesLabel = new JLabel("Moves: —");
    /** Phase label stored as <code>FadeLabel</code>. */
    private final FadeLabel phaseLabel = new FadeLabel("WAITING FOR TURN");
    /** Timer stored as <code>NoirCircularProgress</code>. */
    private final NoirCircularProgress timer = new NoirCircularProgress();

    /** First dice stored as <code>int</code>. */
    private int firstDice, secondDice, totalMoves, remainingMoves;
    /** Displayed moves stored as <code>double</code>. */
    private double displayedMoves, startMoves;
    /** Move started at stored as <code>long</code>. */
    private long moveStartedAt;
    /** Dice display stored as <code>JComponent</code>. */
    private final JComponent diceDisplay = createDiceDisplay();
    /** Moves display stored as <code>JComponent</code>. */
    private final JComponent movesDisplay = createMovesDisplay();
    /** Move timer stored as <code>Timer</code>. */
    private final Timer moveTimer = new Timer(16, e -> tickMoves());
    /** Warning timer stored as <code>Timer</code>. */
    private final Timer warningTimer = new Timer(33, e -> animateTimerWarning());
    /** Warning started at stored as <code>long</code>. */
    private long warningStartedAt;
    /** Warning active stored as <code>boolean</code>. */
    private boolean warningActive;

    /**
     * Creates a new <code>TurnHUD</code>.
     */
    public TurnHUD() {
        super(new BorderLayout(0, 8));
        setBackground(InvestigationSkin.INK);
        setBorder(InvestigationSkin.frame(9));
        add(createHeader(), BorderLayout.NORTH);
        add(createMainContent(), BorderLayout.CENTER);
        add(createPhasePanel(), BorderLayout.SOUTH);
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0)
                updateWarningAnimation();
        });
    }

    /**
     * Creates the header.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createHeader() {
        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("CURRENT TURN");
        title.setFont(new Font("Georgia", Font.BOLD, 14));
        title.setForeground(InvestigationSkin.GOLD);
        playerLabel.setFont(new Font("Georgia", Font.BOLD, 19));
        playerLabel.setForeground(InvestigationSkin.IVORY);
        title.setAlignmentX(LEFT_ALIGNMENT);
        playerLabel.setAlignmentX(LEFT_ALIGNMENT);
        header.add(title);
        header.add(Box.createVerticalStrut(5));
        header.add(playerLabel);
        return header;
    }

    /**
     * Creates the main content.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createMainContent() {
        JPanel content = new JPanel(new BorderLayout(8, 0));
        content.setOpaque(false);
        timer.setPreferredSize(new Dimension(74, 74));
        timer.setSubtitle("TIME LEFT");
        timer.setMaximum(60);
        timer.setValue(0);
        timer.setProgressColor(NoirTheme.SUCCESS);
        content.add(timer, BorderLayout.WEST);
        JPanel info = new JPanel();
        info.setOpaque(false);
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        diceLabel.setFont(new Font("Monospaced", Font.BOLD, 10));
        diceLabel.setForeground(NoirTheme.SECONDARY_TEXT);
        movesLabel.setFont(new Font("Georgia", Font.BOLD, 11));
        movesLabel.setForeground(NoirTheme.TEXT);
        for (JComponent component : new JComponent[]{diceLabel, diceDisplay, movesLabel, movesDisplay}) {
            component.setAlignmentX(LEFT_ALIGNMENT);
        }
        info.add(Box.createVerticalGlue());
        info.add(diceLabel);
        info.add(Box.createVerticalStrut(4));
        info.add(diceDisplay);
        info.add(Box.createVerticalStrut(6));
        info.add(movesLabel);
        info.add(Box.createVerticalStrut(5));
        info.add(movesDisplay);
        info.add(Box.createVerticalGlue());
        content.add(info, BorderLayout.CENTER);
        return content;
    }

    /**
     * Creates the phase panel.
     *
     * @return the resulting <code>JPanel</code> value
     */
    private JPanel createPhasePanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(InvestigationSkin.SURFACE);
        panel.setBorder(InvestigationSkin.frame(6));
        phaseLabel.setFont(new Font("Monospaced", Font.BOLD, 10));
        phaseLabel.setForeground(NoirTheme.GOLD);
        phaseLabel.setHorizontalAlignment(SwingConstants.CENTER);
        panel.add(phaseLabel, BorderLayout.CENTER);
        return panel;
    }

    /**
     * Creates the dice display.
     *
     * @return the resulting <code>JComponent</code> value
     */
    private JComponent createDiceDisplay() {
        JComponent display = new JComponent() {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                try {
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    int size = Math.min(Math.min(24, getHeight() - 2), Math.max(12, (getWidth() - 30) / 2));
                    if (size <= 0) return;
                    int y = (getHeight() - size) / 2;
                    paintDice(g, 1, y, size, firstDice);
                    paintDice(g, size + 7, y, size, secondDice);
                    if (totalMoves > 0) {
                        g.setColor(NoirTheme.GOLD);
                        g.setFont(new Font("Georgia", Font.BOLD, 13));
                        FontMetrics fm = g.getFontMetrics();
                        g.drawString("= " + totalMoves, size * 2 + 13,
                                (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
                    }
                } finally { g.dispose(); }
            }
        };
        display.setPreferredSize(new Dimension(84, 26));
        display.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        return display;
    }

    /**
     * Paints the dice.
     *
     * @param g graphics context used for rendering
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param size size (<code>int</code>)
     * @param value value (<code>int</code>)
     */
    private void paintDice(Graphics2D g, int x, int y, int size, int value) {
        InvestigationSkin.paintPlate(g, x, y, size - 1, size - 1, false, false, false);
        g.setColor(InvestigationSkin.GOLD);
        if (value < 1 || value > 6) {
            g.setFont(new Font("Georgia", Font.BOLD, 12));
            FontMetrics fm = g.getFontMetrics();
            g.drawString("?", x + (size - fm.stringWidth("?")) / 2,
                    y + (size + fm.getAscent() - fm.getDescent()) / 2);
            return;
        }
        int l = x + size / 4, c = x + size / 2, r = x + size * 3 / 4;
        int t = y + size / 4, m = y + size / 2, b = y + size * 3 / 4;
        int dot = Math.max(2, size / 7);
        g.setColor(NoirTheme.TEXT);
        if (value % 2 != 0) paintDot(g, c, m, dot);
        if (value >= 2) { paintDot(g, l, t, dot); paintDot(g, r, b, dot); }
        if (value >= 4) { paintDot(g, r, t, dot); paintDot(g, l, b, dot); }
        if (value == 6) { paintDot(g, l, m, dot); paintDot(g, r, m, dot); }
    }

    /**
     * Paints the dot.
     * Delegates to <code>g.fillOval</code>.
     *
     * @param g graphics context used for rendering
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param size size (<code>int</code>)
     */
    private void paintDot(Graphics2D g, int x, int y, int size) {
        g.fillOval(x - size / 2, y - size / 2, size, size);
    }

    /**
     * Creates the moves display.
     *
     * @return the resulting <code>JComponent</code> value
     */
    private JComponent createMovesDisplay() {
        JComponent display = new JComponent() {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                try {
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    int segments = Math.max(1, totalMoves);
                    int gap = 2;
                    int available = getWidth() - gap * (segments - 1);
                    if (available <= 0 || getHeight() <= 0) return;
                    double width = (double) available / segments;
                    for (int i = 0; i < segments; i++) {
                        double fill = Math.max(0, Math.min(1, displayedMoves - i));
                        g.setColor(blend(NoirTheme.INNER_BORDER, NoirTheme.GOLD, fill));
                        int x = (int) Math.round(i * (width + gap));
                        g.fillRoundRect(x, 0, Math.max(1, (int) width), getHeight(), 3, 3);
                    }
                } finally { g.dispose(); }
            }
        };
        display.setPreferredSize(new Dimension(100, 7));
        display.setMaximumSize(new Dimension(Integer.MAX_VALUE, 7));
        return display;
    }

    /**
     * Performs the animate moves operation.
     */
    private void animateMoves() {
        if (!isShowing()) { settleMoves(); return; }
        startMoves = displayedMoves;
        moveStartedAt = System.nanoTime();
        moveTimer.restart();
        movesDisplay.repaint();
    }

    /**
     * Performs the tick moves operation.
     */
    private void tickMoves() {
        if (!isShowing()) { settleMoves(); return; }
        double t = Math.min(1.0,
                (System.nanoTime() - moveStartedAt) / 1_000_000.0 / MOVE_MS);
        displayedMoves = startMoves + (remainingMoves - startMoves) * (1 - Math.pow(1 - t, 3));
        if (t >= 1) settleMoves();
        else movesDisplay.repaint();
    }

    /**
     * Performs the settle moves operation.
     */
    private void settleMoves() {
        moveTimer.stop();
        displayedMoves = remainingMoves;
        movesDisplay.repaint();
    }

    /**
     * Returns the result of the blend operation.
     *
     * @param a a (<code>Color</code>)
     * @param b b (<code>Color</code>)
     * @param t t (<code>double</code>)
     * @return the resulting <code>Color</code> value
     */
    private static Color blend(Color a, Color b, double t) {
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    /**
     * Starts the turn.
     *
     * @param playerName player name (<code>String</code>)
     */
    public void startTurn(String playerName) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> startTurn(playerName)); return;
        }
        warningActive = false;
        warningTimer.stop();
        timer.setProgressColor(NoirTheme.SUCCESS);
        playerLabel.transitionTo(playerName == null ? "Waiting for turn" : playerName);
        firstDice = secondDice = totalMoves = remainingMoves = 0;
        settleMoves();
        movesLabel.setText("Moves: —");
        setPhase(playerName == null ? "WAITING FOR TURN" : "ROLL THE DICE");
        diceDisplay.repaint();
    }

    /**
     * Sets the dice result.
     *
     * @param first first (<code>int</code>)
     * @param second second (<code>int</code>)
     */
    public void setDiceResult(int first, int second) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> setDiceResult(first, second)); return;
        }
        firstDice = first;
        secondDice = second;
        int nextTotal = Math.max(0, first + second);
        if (nextTotal != totalMoves) {
            moveTimer.stop();
            displayedMoves = 0;
        }
        totalMoves = nextTotal;
        setRemainingMoves(totalMoves);
        diceDisplay.repaint();
    }

    /**
     * Sets the remaining moves.
     *
     * @param remaining remaining (<code>int</code>)
     */
    public void setRemainingMoves(int remaining) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> setRemainingMoves(remaining)); return;
        }
        int next = Math.max(0, Math.min(remaining, totalMoves));
        boolean changed = next != remainingMoves;
        remainingMoves = next;
        movesLabel.setText("Moves: " + remainingMoves + " / " + totalMoves);
        if (totalMoves > 0) {
            setPhase(remainingMoves > 0 ? "SELECT DESTINATION" : "END YOUR TURN");
        }
        if (changed || (!moveTimer.isRunning() && displayedMoves != remainingMoves)) animateMoves();
        else movesDisplay.repaint();
    }

    /**
     * Updates the timer.
     *
     * @param remainingSeconds remaining seconds (<code>int</code>)
     * @param totalSeconds total seconds (<code>int</code>)
     */
    public void updateTimer(int remainingSeconds, int totalSeconds) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> updateTimer(remainingSeconds, totalSeconds)); return;
        }
        int total = Math.max(1, totalSeconds);
        int remaining = Math.max(0, Math.min(remainingSeconds, total));
        timer.setMaximum(total);
        timer.setValue(remaining);
        boolean wasWarning = warningActive;
        warningActive = remaining > 0 && remaining <= 10;
        if (warningActive) {
            if (!wasWarning || !warningTimer.isRunning())
                timer.setProgressColor(NoirTheme.DANGER);
        } else {
            double ratio = (double) remaining / total;
            timer.setProgressColor(ratio <= .15 ? NoirTheme.DANGER
                    : ratio <= .35 ? NoirTheme.GOLD : NoirTheme.SUCCESS);
        }
        updateWarningAnimation();
    }

    /**
     * Updates the warning animation.
     */
    private void updateWarningAnimation() {
        if (warningActive && isShowing()) {
            if (!warningTimer.isRunning()) {
                warningStartedAt = System.nanoTime();
                warningTimer.start();
            }
        } else {
            warningTimer.stop();
            if (warningActive) timer.setProgressColor(NoirTheme.DANGER);
        }
    }

    /**
     * Performs the animate timer warning operation.
     */
    private void animateTimerWarning() {
        if (!warningActive || !isShowing()) {
            updateWarningAnimation();
            return;
        }
        double elapsed = (System.nanoTime() - warningStartedAt) / 1_000_000_000.0;
        double pulse = (1 - Math.cos(elapsed * Math.PI * 2)) / 2;
        timer.setProgressColor(blend(NoirTheme.DANGER, new Color(255, 135, 135), pulse));
    }

    /**
     * Sets the phase.
     *
     * @param phase phase (<code>String</code>)
     */
    public void setPhase(String phase) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> setPhase(phase)); return;
        }
        phaseLabel.transitionTo(phase);
    }

    /**
     * Removes the notify.
     */
    @Override
    public void removeNotify() {
        warningTimer.stop();
        settleMoves();
        super.removeNotify();
    }

    /**
     * Represents the fade label.
     * Extends <code>JLabel</code>.
     */
    private static final class FadeLabel extends JLabel {
        /** Progress stored as <code>double</code>. */
        private double progress = 1;
        /** Started at stored as <code>long</code>. */
        private long startedAt;
        /** Fade stored as <code>Timer</code>. */
        private final Timer fade = new Timer(16, e -> tick());

        /**
         * Creates a new <code>FadeLabel</code>.
         *
         * @param text text (<code>String</code>)
         */
        FadeLabel(String text) { super(text); }

        /**
         * Performs the transition to operation.
         *
         * @param text text (<code>String</code>)
         */
        void transitionTo(String text) {
            if (Objects.equals(getText(), text)) return;
            setText(text);
            if (!isShowing()) { settle(); return; }
            progress = 0;
            startedAt = System.nanoTime();
            fade.restart();
            repaint();
        }

        /**
         * Performs the tick operation.
         */
        private void tick() {
            if (!isShowing()) { settle(); return; }
            double t = Math.min(1.0,
                    (System.nanoTime() - startedAt) / 1_000_000.0 / TEXT_MS);
            progress = 1 - Math.pow(1 - t, 3);
            if (t >= 1) settle();
            else repaint();
        }

        /**
         * Performs the settle operation.
         */
        private void settle() {
            fade.stop();
            progress = 1;
            repaint();
        }

        /**
         * Paints the component.
         *
         * @param graphics graphics (<code>Graphics</code>)
         */
        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setComposite(AlphaComposite.SrcOver.derive((float) (.45 + .55 * progress)));
                g.translate(0, 3 * (1 - progress));
                super.paintComponent(g);
            } finally { g.dispose(); }
        }

        /**
         * Removes the notify.
         */
        @Override
        public void removeNotify() { settle(); super.removeNotify(); }
    }
}
