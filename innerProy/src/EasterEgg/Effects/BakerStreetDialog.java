
package EasterEgg.Effects;

import ui.noir.NoirDialog;
import ui.noir.NoirTheme;
import ui.noir.NoirActionButton;

import javax.swing.*;
import java.awt.*;

/**
 * Represents the baker street dialog.
 * Extends <code>NoirDialog</code>.
 */
public final class BakerStreetDialog
        extends NoirDialog {

    /**
     * Creates a new <code>BakerStreetDialog</code>.
     *
     * @param owner owner (<code>Window</code>)
     */
    public BakerStreetDialog(Window owner) {

        super(
                owner,
                "THE FORBIDDEN CODE",
                "An investigation beyond the mansion.",
                Dialog.ModalityType.APPLICATION_MODAL
        );

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel body = new JPanel(
                new BorderLayout(0, 15)
        );

        body.setOpaque(false);

        body.add(createHeader(), BorderLayout.NORTH);
        body.add(createLetter(), BorderLayout.CENTER);

        NoirActionButton close =
                new NoirActionButton(
                        "Seal the letter",
                        "Return to your investigation.",
                        NoirActionButton.Style.PRIMARY
                );

        close.addActionListener(
                event -> dispose()
        );

        body.add(createFooter(close), BorderLayout.SOUTH);

        setBody(body);

        getRootPane().setDefaultButton(close);

        pack();

        setSize(
                Math.max(540, getWidth()),
                Math.max(590, getHeight())
        );
    }

    /**
     * Builds the 221B plaque and the case file number below it.
     *
     * @return the header panel
     */
    private JPanel createHeader() {
        // BAKER STREET PLAQUE

        JPanel plaque = createPlaque();

        JLabel fileNumber = new JLabel(
                "CASE FILE 221-B / LONDON",
                SwingConstants.CENTER
        );

        fileNumber.setFont(NoirTheme.SUBTITLE_FONT);
        fileNumber.setForeground(NoirTheme.GOLD);

        JPanel header = new JPanel(
                new BorderLayout(0, 8)
        );

        header.setOpaque(false);

        header.add(plaque, BorderLayout.CENTER);
        header.add(fileNumber, BorderLayout.SOUTH);

        return header;
    }

    /**
     * Builds the gold 221B Baker Street plaque.
     *
     * @return the plaque panel
     */
    private JPanel createPlaque() {
        JPanel plaque = new JPanel() {

            @Override
            protected void paintComponent(Graphics graphics) {

                super.paintComponent(graphics);

                Graphics2D g =
                        (Graphics2D) graphics.create();

                try {

                    g.setRenderingHint(
                            RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON
                    );

                    g.setRenderingHint(
                            RenderingHints.KEY_TEXT_ANTIALIASING,
                            RenderingHints.VALUE_TEXT_ANTIALIAS_ON
                    );

                    int width = 180;
                    int height = 100;

                    int x = (getWidth() - width) / 2;
                    int y = (getHeight() - height) / 2;

                    // PLAQUE BACKGROUND

                    g.setColor(NoirTheme.SURFACE);

                    g.fillRoundRect(
                            x, y,
                            width, height,
                            12, 12
                    );

                    // GOLD BORDER

                    g.setColor(NoirTheme.GOLD);
                    g.setStroke(new BasicStroke(2));

                    g.drawRoundRect(
                            x, y,
                            width, height,
                            12, 12
                    );

                    g.setStroke(new BasicStroke(1));

                    g.drawRoundRect(
                            x + 7, y + 7,
                            width - 14,
                            height - 14,
                            8, 8
                    );

                    // DECORATIVE SCREWS

                    for (int dx : new int[]{16, width - 16}) {

                        for (int dy : new int[]{16, height - 16}) {

                            g.fillOval(
                                    x + dx - 3,
                                    y + dy - 3,
                                    6, 6
                            );
                        }
                    }

                    // ADDRESS

                    g.setFont(
                            new Font("Georgia", Font.BOLD, 40)
                    );

                    drawCentered(
                            g, "221B",
                            getWidth() / 2,
                            y + 58
                    );

                    g.setFont(
                            new Font("Georgia", Font.BOLD, 11)
                    );

                    drawCentered(
                            g, "BAKER STREET",
                            getWidth() / 2,
                            y + 80
                    );

                } finally {
                    g.dispose();
                }
            }
        };

        plaque.setOpaque(false);

        plaque.setPreferredSize(
                new Dimension(200, 125)
        );

        return plaque;
    }

    /**
     * Builds the letter from Baker Street.
     *
     * @return the letter text area
     */
    private JTextArea createLetter() {
        // SECRET LETTER

        JTextArea letter = new JTextArea(
                """
                A LETTER FROM BAKER STREET

                Dear Detective,

                It appears your curiosity has led you
                somewhere unexpected.

                A good detective observes. A great
                detective notices what others overlook.

                There are more secrets within this
                mansion than you might imagine.

                The game is afoot.

                                — S. Holmes
                """
        );

        letter.setEditable(false);
        letter.setFocusable(false);
        letter.setLineWrap(true);
        letter.setWrapStyleWord(true);

        letter.setFont(
                new Font("Georgia", Font.PLAIN, 14)
        );

        letter.setForeground(NoirTheme.TEXT);
        letter.setBackground(NoirTheme.PANEL);

        letter.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(
                                NoirTheme.INNER_BORDER
                        ),
                        BorderFactory.createEmptyBorder(
                                16, 16, 16, 16
                        )
                )
        );

        return letter;
    }

    /**
     * Builds the footer with the discovery message and the close button.
     *
     * @param close close button (<code>NoirActionButton</code>)
     * @return the footer panel
     */
    private JPanel createFooter(NoirActionButton close) {
        // FOOTER

        JLabel discovery = new JLabel(
                "Secret discovered: The Forbidden Code"
        );

        discovery.setFont(NoirTheme.BODY_FONT);
        discovery.setForeground(NoirTheme.SUCCESS);

        JPanel footer = new JPanel(
                new BorderLayout(0, 12)
        );

        footer.setOpaque(false);

        footer.add(discovery, BorderLayout.NORTH);
        footer.add(close, BorderLayout.SOUTH);

        return footer;
    }

    /**
     * Draws the centered.
     *
     * @param g graphics context used for rendering
     * @param text text (<code>String</code>)
     * @param centerX center x (<code>int</code>)
     * @param baselineY baseline y (<code>int</code>)
     */
    private static void drawCentered(
            Graphics2D g,
            String text,
            int centerX,
            int baselineY
    ) {

        FontMetrics metrics = g.getFontMetrics();

        g.drawString(
                text,
                centerX - metrics.stringWidth(text) / 2,
                baselineY
        );
    }
}
