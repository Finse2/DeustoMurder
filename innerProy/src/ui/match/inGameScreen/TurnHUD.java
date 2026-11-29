
package ui.match.inGameScreen;

import ui.noir.NoirTheme;
import ui.noir.NoirCircularProgress;

import javax.swing.*;
import java.awt.*;

public final class TurnHUD extends JPanel {

    private final JLabel playerLabel =
            new JLabel("Waiting for turn");

    private final JLabel diceLabel =
            new JLabel("DICE RESULT");

    private final JLabel movesLabel =
            new JLabel("Moves: —");

    private final JLabel phaseLabel =
            new JLabel("WAITING FOR TURN");

    private final NoirCircularProgress timer =
            new NoirCircularProgress();

    private int firstDice;
    private int secondDice;

    private int totalMoves;
    private int remainingMoves;

    private final JComponent diceDisplay =
            createDiceDisplay();

    private final JComponent movesDisplay =
            createMovesDisplay();

    public TurnHUD() {

        setLayout(new BorderLayout(0, 8));

        setBackground(NoirTheme.BACKGROUND);

        setBorder(BorderFactory.createCompoundBorder(

                BorderFactory.createLineBorder(
                        NoirTheme.BORDER
                ),

                BorderFactory.createEmptyBorder(
                        10, 10, 10, 10
                )
        ));

        add(createHeader(), BorderLayout.NORTH);

        add(createMainContent(), BorderLayout.CENTER);

        add(createPhasePanel(), BorderLayout.SOUTH);
    }

    // HEADER

    private JPanel createHeader() {

        JPanel header = new JPanel();

        header.setLayout(
                new BoxLayout(header, BoxLayout.Y_AXIS)
        );

        header.setOpaque(false);

        JLabel title = new JLabel("CURRENT TURN");

        title.setFont(
                new Font("Georgia", Font.BOLD, 14)
        );

        title.setForeground(NoirTheme.GOLD);

        playerLabel.setFont(
                new Font("Georgia", Font.BOLD, 19)
        );

        playerLabel.setForeground(NoirTheme.TEXT);

        title.setAlignmentX(LEFT_ALIGNMENT);

        playerLabel.setAlignmentX(LEFT_ALIGNMENT);

        header.add(title);

        header.add(Box.createVerticalStrut(5));

        header.add(playerLabel);

        return header;
    }

    // TIMER AND MOVEMENTS

    private JPanel createMainContent() {

        JPanel content = new JPanel(
                new BorderLayout(8, 0)
        );

        content.setOpaque(false);

        timer.setPreferredSize(
                new Dimension(86, 86)
        );

        timer.setSubtitle("TIME LEFT");

        timer.setMaximum(60);

        timer.setValue(0);

        timer.setProgressColor(NoirTheme.SUCCESS);

        content.add(timer, BorderLayout.WEST);

        JPanel information = new JPanel();

        information.setLayout(
                new BoxLayout(
                        information,
                        BoxLayout.Y_AXIS
                )
        );

        information.setOpaque(false);

        diceLabel.setFont(
                new Font("Monospaced", Font.BOLD, 10)
        );

        diceLabel.setForeground(
                NoirTheme.SECONDARY_TEXT
        );

        movesLabel.setFont(
                new Font("Georgia", Font.BOLD, 11)
        );

        movesLabel.setForeground(NoirTheme.TEXT);

        diceLabel.setAlignmentX(LEFT_ALIGNMENT);

        diceDisplay.setAlignmentX(LEFT_ALIGNMENT);

        movesLabel.setAlignmentX(LEFT_ALIGNMENT);

        movesDisplay.setAlignmentX(LEFT_ALIGNMENT);

        information.add(Box.createVerticalGlue());

        information.add(diceLabel);

        information.add(Box.createVerticalStrut(4));

        information.add(diceDisplay);

        information.add(Box.createVerticalStrut(6));

        information.add(movesLabel);

        information.add(Box.createVerticalStrut(5));

        information.add(movesDisplay);

        information.add(Box.createVerticalGlue());

        content.add(
                information,
                BorderLayout.CENTER
        );

        return content;
    }

    // CURRENT PHASE

    private JPanel createPhasePanel() {

        JPanel panel = new JPanel(
                new BorderLayout()
        );

        panel.setBackground(NoirTheme.SURFACE);

        panel.setBorder(BorderFactory.createCompoundBorder(

                BorderFactory.createLineBorder(
                        NoirTheme.INNER_BORDER
                ),

                BorderFactory.createEmptyBorder(
                        5, 4, 5, 4
                )
        ));

        phaseLabel.setFont(
                new Font("Monospaced", Font.BOLD, 10)
        );

        phaseLabel.setForeground(NoirTheme.GOLD);

        phaseLabel.setHorizontalAlignment(
                SwingConstants.CENTER
        );

        panel.add(
                phaseLabel,
                BorderLayout.CENTER
        );

        return panel;
    }

    // DICE COMPONENT

    private JComponent createDiceDisplay() {

        JComponent display = new JComponent() {

            @Override
            protected void paintComponent(Graphics graphics) {

                Graphics2D g2 =
                        (Graphics2D) graphics.create();

                try {

                    g2.setRenderingHint(
                            RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON
                    );

                    int size = Math.min(24, getHeight() - 2);

                    if (size <= 0) return;

                    int y = (getHeight() - size) / 2;

                    paintDice(
                            g2,
                            1,
                            y,
                            size,
                            firstDice
                    );

                    paintDice(
                            g2,
                            size + 7,
                            y,
                            size,
                            secondDice
                    );

                    if (totalMoves > 0) {

                        g2.setColor(NoirTheme.GOLD);

                        g2.setFont(new Font(
                                "Georgia", Font.BOLD, 13
                        ));

                        FontMetrics fm =
                                g2.getFontMetrics();

                        g2.drawString(
                                "= " + totalMoves,
                                size * 2 + 13,
                                (getHeight()
                                        - fm.getHeight()) / 2
                                        + fm.getAscent()
                        );
                    }

                } finally {

                    g2.dispose();
                }
            }
        };

        display.setPreferredSize(
                new Dimension(100, 26)
        );

        display.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 26)
        );

        return display;
    }

    // DRAW INDIVIDUAL DICE

    private void paintDice(
            Graphics2D g2,
            int x,
            int y,
            int size,
            int value
    ) {

        g2.setColor(NoirTheme.SURFACE);

        g2.fillRoundRect(
                x, y,
                size, size,
                6, 6
        );

        g2.setColor(NoirTheme.GOLD);

        g2.setStroke(new BasicStroke(1.2f));

        g2.drawRoundRect(
                x, y,
                size, size,
                6, 6
        );

        if (value < 1 || value > 6) {

            g2.setFont(
                    new Font("Georgia", Font.BOLD, 12)
            );

            FontMetrics fm =
                    g2.getFontMetrics();

            g2.drawString(
                    "?",
                    x + (size - fm.stringWidth("?")) / 2,
                    y + (size + fm.getAscent()
                            - fm.getDescent()) / 2
            );

            return;
        }

        int left = x + size / 4;

        int centerX = x + size / 2;

        int right = x + size * 3 / 4;

        int top = y + size / 4;

        int centerY = y + size / 2;

        int bottom = y + size * 3 / 4;

        int dotSize = Math.max(2, size / 7);

        g2.setColor(NoirTheme.TEXT);

        if (value % 2 != 0) {

            paintDot(
                    g2, centerX, centerY, dotSize
            );
        }

        if (value >= 2) {

            paintDot(g2, left, top, dotSize);

            paintDot(g2, right, bottom, dotSize);
        }

        if (value >= 4) {

            paintDot(g2, right, top, dotSize);

            paintDot(g2, left, bottom, dotSize);
        }

        if (value == 6) {

            paintDot(g2, left, centerY, dotSize);

            paintDot(g2, right, centerY, dotSize);
        }
    }

    private void paintDot(
            Graphics2D g2,
            int x,
            int y,
            int size
    ) {

        g2.fillOval(
                x - size / 2,
                y - size / 2,
                size,
                size
        );
    }

    // MOVEMENT SEGMENTS

    private JComponent createMovesDisplay() {

        JComponent display = new JComponent() {

            @Override
            protected void paintComponent(Graphics graphics) {

                Graphics2D g2 =
                        (Graphics2D) graphics.create();

                try {

                    g2.setRenderingHint(
                            RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON
                    );

                    int segments =
                            Math.max(1, totalMoves);

                    int gap = 2;

                    int availableWidth =
                            getWidth()
                                    - gap * (segments - 1);

                    if (availableWidth <= 0) return;

                    double segmentWidth =
                            (double) availableWidth / segments;

                    int height = getHeight();

                    for (int i = 0; i < segments; i++) {

                        int x = (int) Math.round(
                                i * (segmentWidth + gap)
                        );

                        g2.setColor(
                                i < remainingMoves
                                        ? NoirTheme.GOLD
                                        : NoirTheme.INNER_BORDER
                        );

                        g2.fillRoundRect(
                                x,
                                0,
                                Math.max(1,
                                        (int) segmentWidth),
                                height,
                                3, 3
                        );
                    }

                } finally {

                    g2.dispose();
                }
            }
        };

        display.setPreferredSize(
                new Dimension(100, 7)
        );

        display.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 7)
        );

        return display;
    }

    // START TURN

    public void startTurn(String playerName) {

        if (!SwingUtilities.isEventDispatchThread()) {

            SwingUtilities.invokeLater(
                    () -> startTurn(playerName)
            );

            return;
        }

        playerLabel.setText(
                playerName == null
                        ? "Waiting for turn"
                        : playerName
        );

        firstDice = 0;
        secondDice = 0;

        totalMoves = 0;
        remainingMoves = 0;

        movesLabel.setText("Moves: —");

        setPhase(
                playerName == null
                        ? "WAITING FOR TURN"
                        : "ROLL THE DICE"
        );

        diceDisplay.repaint();

        movesDisplay.repaint();
    }

    // DICE RESULT

    public void setDiceResult(int first, int second) {

        if (!SwingUtilities.isEventDispatchThread()) {

            SwingUtilities.invokeLater(
                    () -> setDiceResult(first, second)
            );

            return;
        }

        firstDice = first;

        secondDice = second;

        totalMoves = Math.max(
                0, first + second
        );

        setRemainingMoves(totalMoves);

        diceDisplay.repaint();
    }

    // UPDATE MOVEMENTS

    public void setRemainingMoves(int remaining) {

        if (!SwingUtilities.isEventDispatchThread()) {

            SwingUtilities.invokeLater(
                    () -> setRemainingMoves(remaining)
            );

            return;
        }

        remainingMoves = Math.max(
                0,
                Math.min(remaining, totalMoves)
        );

        movesLabel.setText(
                "Moves: " + remainingMoves
                        + " / " + totalMoves
        );

        if (totalMoves > 0) {

            setPhase(
                    remainingMoves > 0
                            ? "SELECT DESTINATION"
                            : "END YOUR TURN"
            );
        }

        movesDisplay.repaint();
    }

    // UPDATE TIMER

    public void updateTimer(
            int remainingSeconds,
            int totalSeconds
    ) {

        if (!SwingUtilities.isEventDispatchThread()) {

            SwingUtilities.invokeLater(() ->
                    updateTimer(
                            remainingSeconds,
                            totalSeconds
                    )
            );

            return;
        }

        int total = Math.max(1, totalSeconds);

        int remaining = Math.max(
                0,
                Math.min(remainingSeconds, total)
        );

        timer.setMaximum(total);

        timer.setValue(remaining);

        double progress =
                (double) remaining / total;

        Color color;

        if (progress <= 0.15) {

            color = NoirTheme.DANGER;

        } else if (progress <= 0.35) {

            color = NoirTheme.GOLD;

        } else {

            color = NoirTheme.SUCCESS;
        }

        timer.setProgressColor(color);
    }

    // UPDATE PHASE

    public void setPhase(String phase) {

        if (!SwingUtilities.isEventDispatchThread()) {

            SwingUtilities.invokeLater(
                    () -> setPhase(phase)
            );

            return;
        }

        phaseLabel.setText(phase);
    }
}
