package activation.Screen;

import javax.swing.*;
import java.awt.*;
/**
 * The BackGround class is a custom JPanel that displays a background image.
 * It extends JPanel and overrides the paintComponent method to draw the specified image as the background.
 * The image is scaled to fit the size of the panel.
 */
public class
BackGround extends JPanel {

    /** Background image stored as <code>Image</code>. */
    private Image backgroundImage;
/**
     * Constructor for the BackGround class.
     *
     * @param imagePath The path to the image file to be used as the background.
     */
    public BackGround(String imagePath) {
        backgroundImage = new ImageIcon(utils.AppPaths.resolve(imagePath).toString()).getImage();
        setLayout(new BorderLayout());
    }
    /**
     * Paints the component.
     *
     * @param g graphics context used for rendering
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        g.drawImage(backgroundImage,0,0,getWidth(), getHeight(),this );
    }

}
