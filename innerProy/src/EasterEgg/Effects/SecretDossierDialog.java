
package EasterEgg.Effects;

import ui.noir.NoirDialog;
import ui.noir.NoirTheme;
import ui.noir.NoirActionButton;

import javax.swing.*;
import java.awt.*;

/**
 * Represents the secret dossier dialog.
 * Extends <code>NoirDialog</code>.
 */
public final class SecretDossierDialog
        extends NoirDialog {

    /**
     * Creates a new <code>SecretDossierDialog</code>.
     *
     * @param owner owner (<code>Window</code>)
     */
    public SecretDossierDialog(Window owner) {

        super(
                owner,
                "THE CLASSIFIED FILES",
                "Restricted material. Authorized personnel only.",
                Dialog.ModalityType.APPLICATION_MODAL
        );

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel body = new JPanel(
                new BorderLayout(0, 15)
        );

        body.setOpaque(false);

        // CLASSIFIED STAMP

        JLabel stamp = new JLabel(
                "ACCESS GRANTED",
                SwingConstants.CENTER
        );

        stamp.setFont(
                new Font("Monospaced", Font.BOLD, 28)
        );

        stamp.setForeground(NoirTheme.DANGER);

        JPanel stampPanel = new JPanel(
                new BorderLayout()
        );

        stampPanel.setOpaque(false);

        stampPanel.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(
                                NoirTheme.CRIMSON, 2
                        ),
                        BorderFactory.createEmptyBorder(
                                12, 12, 12, 12
                        )
                )
        );

        stampPanel.add(stamp, BorderLayout.CENTER);

        JLabel fileNumber = new JLabel(
                "FILE NO. 030-K / SECURITY OVERRIDE",
                SwingConstants.CENTER
        );

        fileNumber.setFont(NoirTheme.SUBTITLE_FONT);
        fileNumber.setForeground(NoirTheme.GOLD);

        JPanel header = new JPanel(
                new BorderLayout(0, 8)
        );

        header.setOpaque(false);
        header.add(stampPanel, BorderLayout.CENTER);
        header.add(fileNumber, BorderLayout.SOUTH);

        body.add(header, BorderLayout.NORTH);

        // DOSSIER CONTENT

        JTextArea report = new JTextArea(
                """
                INTERNAL INVESTIGATION REPORT

                Detective,

                You have discovered something that was
                never intended to be found.

                The mansion holds more secrets than
                its inhabitants are willing to admit.

                Not every clue belongs to the murder
                investigation.

                Keep looking.
                """
        );

        report.setEditable(false);
        report.setFocusable(false);
        report.setLineWrap(true);
        report.setWrapStyleWord(true);

        report.setFont(
                new Font("Georgia", Font.PLAIN, 14)
        );

        report.setForeground(NoirTheme.TEXT);
        report.setBackground(NoirTheme.PANEL);

        report.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(
                                NoirTheme.INNER_BORDER
                        ),
                        BorderFactory.createEmptyBorder(
                                16, 16, 16, 16
                        )
                )
        );

        body.add(report, BorderLayout.CENTER);

        // SECRET DISCOVERED

        JLabel discovery = new JLabel(
                "Secret discovered: The Classified Files"
        );

        discovery.setFont(NoirTheme.BODY_FONT);
        discovery.setForeground(NoirTheme.SUCCESS);

        NoirActionButton close =
                new NoirActionButton(
                        "Seal dossier",
                        "This conversation never happened.",
                        NoirActionButton.Style.PRIMARY
                );

        close.addActionListener(
                event -> dispose()
        );

        JPanel footer = new JPanel(
                new BorderLayout(0, 12)
        );

        footer.setOpaque(false);
        footer.add(discovery, BorderLayout.NORTH);
        footer.add(close, BorderLayout.SOUTH);

        body.add(footer, BorderLayout.SOUTH);

        setBody(body);

        getRootPane().setDefaultButton(close);

        setSize(540, 540);
    }
}
