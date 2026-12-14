package ui.match.inGameScreen;

import ui.replay.ReplayDialog;

import game.replay.PublicReplay;

import Networking.packets.GameOverPacket;
import game.core.GameSetup;
import model.Actor;
import model.Card;
import model.Room;
import model.Weapon;
import ui.match.cardDisplayer.CardRenderer;
import utils.AllPaths.DefaultCardModels.ActorsData;
import utils.AllPaths.DefaultCardModels.WeaponsData;
import utils.AllPaths.DefaultCardModels.RoomsData;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.text.Normalizer;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import utils.AllFonts;
import utils.AllThemes;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.Objects;


/**
 * Represents the winner screen.
 * Extends <code>JFrame</code>.
 */
public final class WinnerScreen extends JFrame {


    /** Reveal timer stored as <code>Timer</code>. */
    private final Timer revealTimer;
    /** Headline stored as <code>FadePanel</code>. */
    private final FadePanel headline;
    /** Evidence stored as <code>FadePanel</code>. */
    private final FadePanel evidence;
    /** Elapsed ms stored as <code>int</code>. */
    private int elapsedMs;
    /** Reveal started at stored as <code>long</code>. */
    private long revealStartedAt;
    /** Return button stored as <code>JButton</code>. */
    private final JButton returnButton;
    private final JButton replayButton = new JButton("WATCH / SAVE REPLAY");
    private java.util.List<PublicReplay.Frame> publicReplay = java.util.List.of();
    public void setPublicReplay(java.util.List<PublicReplay.Frame> frames) {
        publicReplay = java.util.List.copyOf(frames);
        replayButton.setVisible(!publicReplay.isEmpty());
    }
    /** Return label stored as <code>String</code>. */
    private final String returnLabel;

    /**
     * @param result        verified final match result received from the server
     * @param localPlayerID this client's own player ID
     * @param onReturn      request a return to the existing lobby; the application
     *                      closes this window only after server confirmation
     *                      (nullable for standalone previews)
     */
    public WinnerScreen(
            GameOverPacket result,
            int localPlayerID,
            Runnable onReturn
    ) {
        this(
                requireFinished(result).getWinnerID(),
                result.getWinnerName(),
                result.getMurderer(),
                result.getWeapon(),
                result.getRoom(),
                localPlayerID,
                result.sessionEnded() ? "RETURN TO MAIN MENU" : "RETURN TO LOBBY",
                onReturn
        );
    }

    /**
     * Returns the result of the require finished operation.
     *
     * @param result result (<code>GameOverPacket</code>)
     * @return the resulting <code>GameOverPacket</code> value
     */
    private static GameOverPacket requireFinished(
            GameOverPacket result
    ) {
        Objects.requireNonNull(result);

        if (!result.getGameOver()) {
            throw new IllegalArgumentException(
                    "The match is still running."
            );
        }

        return result;
    }

    /**
     * Creates a new <code>WinnerScreen</code>.
     *
     * @param winnerID winner ID (<code>int</code>)
     * @param rawWinnerName raw winner name (<code>String</code>)
     * @param murderer murderer (<code>String</code>)
     * @param weapon weapon (<code>String</code>)
     * @param room room (<code>String</code>)
     * @param localPlayerID local player ID (<code>int</code>)
     * @param returnLabel return label (<code>String</code>)
     * @param onReturn on return (<code>Runnable</code>)
     */
    public WinnerScreen(
            int winnerID,
            String rawWinnerName,
            String murderer,
            String weapon,
            String room,
            int localPlayerID,
            String returnLabel,
            Runnable onReturn
    ) {
        this.returnLabel = Objects.requireNonNull(returnLabel);

        boolean hasWinner = winnerID >= 0;

        boolean localPlayerWon =
                hasWinner && winnerID == localPlayerID;

        String winnerName = readable(
                rawWinnerName,
                "No winner"
        );
        setTitle("Deusto Cluedo | Case Closed");
        setUndecorated(true);
        setResizable(false);
        setSize(1120, 790);
        setLocationRelativeTo(null);

        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        GradientBackground background = new GradientBackground();
        background.setLayout(new GridBagLayout());
        // Scroll on short displays rather than clipping the final cards or return button.
        JScrollPane viewport = new JScrollPane(background);
        viewport.setBorder(null);
        viewport.getVerticalScrollBar().setUnitIncrement(16);
        viewport.getViewport().setBackground(AllThemes.NegroDM);
        viewport.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        setContentPane(viewport);

        JPanel content = new JPanel();
        content.setOpaque(false);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBorder(new EmptyBorder(16, 30, 16, 30));

        headline = new FadePanel();
        headline.setLayout(new BoxLayout(headline, BoxLayout.Y_AXIS));
        headline.setAlignmentX(Component.CENTER_ALIGNMENT);
        headline.add(centeredLabel("✦  DEUSTO CLUEDO  ✦",
                AllFonts.GEORGIA_PLAIN_14, AllThemes.CremaDM));
        headline.add(Box.createVerticalStrut(14));
        headline.add(centeredLabel(hasWinner ? "THE MYSTERY HAS BEEN SOLVED" : "THE CASE REMAINS UNSOLVED",
                AllFonts.GEORGIA_BOLD_28, AllThemes.DoradorDM));
        headline.add(Box.createVerticalStrut(22));
        headline.add(centeredLabel(!hasWinner ? "NO DETECTIVE WON" : localPlayerWon ? "YOU WON!" : "THE WINNER IS",
                AllFonts.GEORGIA_BOLD_21, AllThemes.CremaDM));
        headline.add(Box.createVerticalStrut(10));
        int nameSize = winnerName.length() > 23 ? 33 : winnerName.length() > 15 ? 41 : 52;
        headline.add(centeredLabel(winnerName,
                new Font("Georgia", Font.BOLD, nameSize), AllThemes.DoradorDM));
        headline.add(Box.createVerticalStrut(9));
        headline.add(centeredLabel(!hasWinner
                        ? "The investigation ended without a correct accusation."
                        : localPlayerWon ? "You uncovered the truth. Case closed."
                        : "The case has finally been solved.",
                AllFonts.SANS_SERIF_PLAIN_15, AllThemes.CremaDM));

        evidence = new FadePanel();
        evidence.setLayout(new BoxLayout(evidence, BoxLayout.Y_AXIS));
        evidence.setAlignmentX(Component.CENTER_ALIGNMENT);
        evidence.add(centeredLabel("THE FINAL REVELATION",
                AllFonts.GEORGIA_BOLD_19, AllThemes.CremaDM));
        evidence.add(Box.createVerticalStrut(18));

        CaseCard[] solutionCards = {
                new CaseCard("MURDERER", murderer),
                new CaseCard("WEAPON", weapon),
                new CaseCard("LOCATION", room)
        };
        SolutionRevealPanel cards = new SolutionRevealPanel(solutionCards);
        evidence.add(cards);

        returnButton = new JButton(returnLabel);
        returnButton.setFont(AllFonts.GEORGIA_BOLD_15);
        returnButton.setForeground(AllThemes.CremaDM);
        returnButton.setBackground(AllThemes.GranateDM);
        returnButton.setFocusPainted(false);
        returnButton.setOpaque(true);
        returnButton.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(AllThemes.DoradorDM, 1),
                new EmptyBorder(14, 28, 14, 28)));
        returnButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        returnButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        returnButton.addActionListener(event -> {
            if (onReturn == null) {
                dispose();
                return;
            }
            setReturning(true);
            onReturn.run();
        });

        content.add(headline);
        content.add(Box.createVerticalStrut(18));
        content.add(evidence);
        content.add(Box.createVerticalStrut(18));
        JPanel resultActions = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        resultActions.setOpaque(false);
        replayButton.setFont(AllFonts.GEORGIA_BOLD_15);
        replayButton.setForeground(AllThemes.CremaDM);
        replayButton.setBackground(AllThemes.GranateDM);
        replayButton.setVisible(false);
        replayButton.addActionListener(e -> ReplayDialog.show(this, publicReplay));
        resultActions.add(replayButton);
        resultActions.add(returnButton);
        content.add(resultActions);

        background.add(content);

        final boolean animateReveal = ui.settings.SettingsManager.getInstance().isMovementAnimations();
        if (!animateReveal) {
            headline.setOpacity(1f);
            evidence.setOpacity(1f);
            cards.setElapsed(3600);
            for (CaseCard card : solutionCards) card.setReveal(1.0);
        }
        revealTimer = TableAnimationTiming.timer(e -> {
            elapsedMs = (int) Math.min(3600L,
                    (System.nanoTime() - revealStartedAt) / 1_000_000L);
            headline.setOpacity(Math.min(1f, elapsedMs / 650f));
            evidence.setOpacity(Math.min(1f, Math.max(0f, (elapsedMs - 450f) / 400f)));
            int revealElapsed = Math.max(0, elapsedMs - 450);
            cards.setElapsed(revealElapsed);
            for (int i = 0; i < solutionCards.length; i++) {
                solutionCards[i].setReveal((revealElapsed - 1650 - i * 280) / 620.0);
            }
            if (elapsedMs >= 3280) {
                ((Timer) e.getSource()).stop();
            }
        });
        revealTimer.setCoalesce(true);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowOpened(java.awt.event.WindowEvent e) {
                if (animateReveal) {
                    revealStartedAt = System.nanoTime();
                    revealTimer.start();
                }
            }
        });

    }
    /**
     * Entry point for <code>WinnerScreen</code>.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        boolean previewAsLoser = args.length > 0
                && "lose".equalsIgnoreCase(args[0]);

        SwingUtilities.invokeLater(() -> {
            GameOverPacket testResult = new GameOverPacket(
                    1,          // Winner ID
                    "Finse",            // Winner name
                    "ANTAL",            // Murderer
                    "TECLADO",          // Weapon
                    "CRAI"              // Room
            );

            int localPlayerID = previewAsLoser ? 2 : 1;

            WinnerScreen preview = new WinnerScreen(
                    testResult,
                    localPlayerID
            );

            preview.setVisible(true);
        });
    }

    /**
     * Creates a new <code>WinnerScreen</code>.
     *
     * @param result result (<code>GameOverPacket</code>)
     * @param localPlayerID local player ID (<code>int</code>)
     */
    public WinnerScreen(GameOverPacket result, int localPlayerID) {
        this(result, localPlayerID, null);
    }

    /** Keep the result visible until the server confirms the return. */
    public void setReturning(boolean returning) {
        returnButton.setEnabled(!returning);

        returnButton.setText(
                returning
                        ? "RETURNING..."
                        : returnLabel
        );
    }
    /**
     * Sets the visible.
     *
     * @param visible visible (<code>boolean</code>)
     */
    @Override
    public void setVisible(boolean visible) {

        if (visible && !isVisible()) {

            GraphicsConfiguration configuration =
                    getGraphicsConfiguration();

            setExtendedState(JFrame.NORMAL);
            setBounds(configuration.getBounds());
        }

        super.setVisible(visible);
    }

    /**
     * Performs the dispose operation.
     */
    @Override
    public void dispose() {
        if (revealTimer != null) {
            revealTimer.stop();
        }
        super.dispose();
    }

    /**
     * Returns the result of the readable operation.
     *
     * @param value value (<code>String</code>)
     * @param fallback fallback (<code>String</code>)
     * @return the resulting <code>String</code> value
     */
    private static String readable(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    /**
     * Returns the result of the centered label operation.
     *
     * @param text text (<code>String</code>)
     * @param font font (<code>Font</code>)
     * @param color color (<code>Color</code>)
     * @return the resulting <code>JLabel</code> value
     */
    private static JLabel centeredLabel(String text, Font font, Color color) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setAlignmentX(Component.CENTER_ALIGNMENT);
        label.setFont(font);
        label.setForeground(color);
        return label;
    }

    /**
     * Represents the fade panel.
     * Extends <code>JPanel</code>.
     */
    private static final class FadePanel extends JPanel {
        /** Opacity stored as <code>float</code>. */
        private float opacity;

        /**
         * Creates a new <code>FadePanel</code>.
         * Delegates to <code>setOpaque</code>.
         */
        FadePanel() {
            setOpaque(false);
        }

        /**
         * Sets the opacity.
         *
         * @param value value (<code>float</code>)
         */
        void setOpacity(float value) {
            float next = Math.max(0f, Math.min(1f, value));
            if (Float.compare(opacity, next) == 0) return;
            opacity = next;
            repaint();
        }

        /**
         * Paints the value or state handled by this method.
         *
         * @param graphics graphics (<code>Graphics</code>)
         */
        @Override
        public void paint(Graphics graphics) {
            if (opacity <= 0f) return;
            if (opacity >= 1f) { super.paint(graphics); return; }
            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, opacity));
            super.paint(g2);
            g2.dispose();
        }
    }

    /**
     * Represents the gradient background.
     * Extends <code>JPanel</code>.
     */
    private static final class GradientBackground extends JPanel {
        /**
         * Paints the component.
         *
         * @param graphics graphics (<code>Graphics</code>)
         */
        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2.setPaint(new GradientPaint(0, 0, AllThemes.Granate2DM,
                    0, getHeight(), AllThemes.NegroDM));
            g2.fillRect(0, 0, getWidth(), getHeight());

            float radius = Math.max(1, Math.max(getWidth(), getHeight()) * .68f);
            g2.setPaint(new RadialGradientPaint(
                    new Point(getWidth() / 2, getHeight() / 3), radius,
                    new float[]{0f, 1f},
                    new Color[]{AllThemes.MarronOscuro2DM, AllThemes.MoradoOscuroDM}));
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.dispose();
        }
    }

    /** Resolve only cards named by the authoritative final result. */
    private static Card resolveSolutionCard(String category, String name) {
        if (name == null || name.isBlank()) return null;
        switch (category) {
            case "MURDERER":
                for (Actor actor : GameSetup.createActors()) {
                    if (!sameCardName(actor.getName(), name)) continue;
                    for (ActorsData art : ActorsData.values()) {
                        if (sameCardName(art.getName(), actor.getName())) {
                            actor.setNameToRender(actor.getName());
                            actor.setRenderImages(art.getMainBackgroundImage(), art.getFrontCircleImage());
                            actor.setCardBackGroundColor(art.getColor().darker().darker());
                            return actor;
                        }
                    }
                }
                break;
            case "WEAPON":
                for (Weapon weapon : GameSetup.createWeapons()) {
                    if (!sameCardName(weapon.getName(), name)) continue;
                    for (WeaponsData art : WeaponsData.values()) {
                        if (sameCardName(art.getName(), weapon.getName())) {
                            weapon.setNameToRender(weapon.getName());
                            weapon.setRenderImages(art.getMainBackgroundImage(), art.getFrontCircleImage());
                            weapon.setCardBackGroundColor(new Color(60, 35, 25));
                            return weapon;
                        }
                    }
                }
                break;
            case "LOCATION":
                // The accusation room is not in the card deck.
                for (Room room : GameSetup.createRoomCards()) {
                    if (!sameCardName(room.getName(), name)) continue;
                    RoomsData art = RoomsData.fromRoomName(room.getName());
                    room.setNameToRender(room.getName());
                    room.setRenderImages(art.getMainBackgroundImage(), art.getFrontCircleImage());
                    room.setCardBackGroundColor(new Color(20, 50, 70));
                    return room;
                }
                break;
            default:
                break;
        }
        return null;
    }

    /**
     * Returns the result of the same card name operation.
     *
     * @param first first (<code>String</code>)
     * @param second second (<code>String</code>)
     * @return the result of the check
     */
    private static boolean sameCardName(String first, String second) {
        return normalizeCardName(first).equals(normalizeCardName(second));
    }

    /**
     * Returns the result of the normalize card name operation.
     *
     * @param name name (<code>String</code>)
     * @return the resulting <code>String</code> value
     */
    private static String normalizeCardName(String name) {
        return Normalizer.normalize(name.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }

    /** Read-only animated card; no card selection or hand mutation. */
    private static final class CaseCard extends JPanel {
        /** Card width stored as <code>int</code>. */
        private static final int CARD_WIDTH = 186;
        /** Card height stored as <code>int</code>. */
        private static final int CARD_HEIGHT = 260;
        /** Face stored as <code>BufferedImage</code>. */
        private final BufferedImage face;
        /** Back stored as <code>BufferedImage</code>. */
        private final BufferedImage back;
        /** Solution stored as <code>String</code>. */
        private final String solution;
        /** Category stored as <code>String</code>. */
        private final String category;
        /** Reveal stored as <code>double</code>. */
        private double reveal;

        /**
         * Creates a new <code>CaseCard</code>.
         *
         * @param category category (<code>String</code>)
         * @param solution solution (<code>String</code>)
         */
        CaseCard(String category, String solution) {
            this.category = category;
            this.solution = readable(solution, "Not revealed");
            setOpaque(false);
            setToolTipText(category + " / " + this.solution);
            BufferedImage frontImage = null;
            BufferedImage backImage = null;
            try {
                Card card = resolveSolutionCard(category, solution);
                if (card != null) {
                    CardRenderer renderer = new CardRenderer(card, CARD_HEIGHT, CARD_WIDTH, 0);
                    frontImage = renderer.renderSnapshot(false);
                    backImage = renderer.renderSnapshot(true);
                } else if (solution != null && !solution.isBlank()) {
                    Logger.getLogger(WinnerScreen.class.getName()).warning(
                            "Unknown final solution card: " + category + " / " + solution);
                }
            } catch (IOException | RuntimeException | LinkageError failure) {
                // A missing image must never prevent access to the match result.
                Logger.getLogger(WinnerScreen.class.getName()).log(Level.WARNING,
                        "Cannot render final solution card: " + category + " / " + this.solution, failure);
            }
            face = frontImage;
            back = backImage;
        }

        /**
         * Sets the reveal.
         *
         * @param progress progress (<code>double</code>)
         */
        void setReveal(double progress) {
            double next = Math.max(0.0, Math.min(1.0, progress));
            if (Double.compare(reveal, next) == 0) return;
            reveal = next;
            repaint();
        }

        /**
         * Paints the component.
         *
         * @param graphics graphics (<code>Graphics</code>)
         */
        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        reveal > 0 && reveal < 1 ? RenderingHints.VALUE_INTERPOLATION_BILINEAR
                                : RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setFont(AllFonts.SANS_SERIF_BOLD_12);
                g.setColor(AllThemes.CremaDM);
                g.drawString(category, (getWidth() - g.getFontMetrics().stringWidth(category)) / 2, 16);
                double scale = Math.min((getWidth() - 12.0) / (CARD_WIDTH + 8),
                        (getHeight() - 30.0) / (CARD_HEIGHT + 8));
                if (scale <= 0) return;
                double eased = reveal * reveal * (3 - 2 * reveal);
                double flip = Math.max(0.035, Math.abs(Math.cos(Math.PI * eased)));
                g.translate(getWidth() / 2.0, 25 + (CARD_HEIGHT + 8) * scale / 2.0);
                g.scale(scale * flip, scale);
                g.translate(-(CARD_WIDTH + 8) / 2.0, -(CARD_HEIGHT + 8) / 2.0);
                boolean showFace = reveal >= .5;
                BufferedImage artwork = showFace ? face : back;
                if (artwork != null) {
                    g.drawImage(artwork, 0, 0, null);
                } else {
                    paintFallback(g, showFace);
                }
            } finally {
                g.dispose();
            }
        }

        /**
         * Paints the fallback.
         *
         * @param g graphics context used for rendering
         * @param showFace show face (<code>boolean</code>)
         */
        private void paintFallback(Graphics2D g, boolean showFace) {
            Shape shape = new RoundRectangle2D.Double(2, 2, CARD_WIDTH, CARD_HEIGHT, 14, 14);
            g.setPaint(new GradientPaint(0, 0, AllThemes.GranateDM,
                    0, CARD_HEIGHT, AllThemes.MoradoOscuroDM));
            g.fill(shape);
            g.setColor(AllThemes.DoradorDM);
            g.draw(shape);
            g.setFont(new Font("Georgia", Font.BOLD, 24));
            String text = showFace ? solution : "✦";
            while (g.getFontMetrics().stringWidth(text) > CARD_WIDTH - 18 && g.getFont().getSize() > 10) {
                g.setFont(g.getFont().deriveFont(g.getFont().getSize2D() - 1f));
            }
            g.clip(shape);
            g.drawString(text, 2 + (CARD_WIDTH - g.getFontMetrics().stringWidth(text)) / 2,
                    CARD_HEIGHT / 2);
        }
    }
}
