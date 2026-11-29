
package ui.noir;

import javax.swing.*;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;

public final class NoirTextField extends JTextField {

    public NoirTextField(String text) {

        super(text);

        setFont(new Font(
                "Georgia", Font.PLAIN, 13
        ));

        setBackground(NoirTheme.BACKGROUND);

        setForeground(NoirTheme.TEXT);

        setCaretColor(NoirTheme.GOLD);

        setSelectionColor(NoirTheme.DARK_CRIMSON);

        setSelectedTextColor(NoirTheme.TEXT);

        setPreferredSize(new Dimension(240, 38));

        updateBorder(false);

        addFocusListener(new FocusAdapter() {

            @Override
            public void focusGained(FocusEvent event) {

                updateBorder(true);
            }

            @Override
            public void focusLost(FocusEvent event) {

                updateBorder(false);
            }
        });
    }

    private void updateBorder(boolean focused) {

        setBorder(BorderFactory.createCompoundBorder(

                BorderFactory.createLineBorder(
                        focused
                                ? NoirTheme.GOLD
                                : NoirTheme.BORDER,
                        1
                ),

                BorderFactory.createEmptyBorder(
                        8, 12, 8, 12
                )
        ));

        repaint();
    }
}
