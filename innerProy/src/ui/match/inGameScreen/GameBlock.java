package ui.match.inGameScreen;

import javax.swing.*;
import java.awt.*;

/**
 * clase usada para renderizar JLabels place-holders de los objetos gráficos de la InGameScreen que aún faltan
 */
public class GameBlock extends JPanel {

    /**
     * Creates a new <code>GameBlock</code>.
     *
     * @param title title (<code>String</code>)
     * @param color color (<code>Color</code>)
     */
    public GameBlock(String title, Color color) {
        setLayout(new BorderLayout());
        setBackground(color);

        JLabel label = new JLabel(title, SwingConstants.CENTER);
        label.setForeground(Color.WHITE);
        label.setFont(new Font("Arial", Font.BOLD, 25));

        add(label, BorderLayout.CENTER);
    }
}