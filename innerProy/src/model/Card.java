package model;

import java.awt.*;
import java.io.Serializable;
import java.awt.image.BufferedImage;
import java.nio.file.Path;

/**
 * Represents the card.
 * Implements <code>Serializable</code>.
 */
public sealed abstract class Card implements Serializable permits Room, Actor, Weapon{

    /** Serial version uid stored as <code>long</code>. */
    private static final long serialVersionUID = 1L;

    /** Aspect to render stored as <code>Path</code>. */
    private Path aspectToRender;
    /** Circle image to render stored as <code>Path</code>. */
    private Path circleImageToRender;
    /** Name to render stored as <code>String</code>. */
    private String nameToRender;

    // Images are cached by AllPaths; do not serialize the pixel data.
    /** Main background image stored as <code>BufferedImage</code>. */
    private transient BufferedImage mainBackgroundImage;
    /** Front circle image stored as <code>BufferedImage</code>. */
    private transient BufferedImage frontCircleImage;

    /** Card back ground color stored as <code>Color</code>. */
    private Color CardBackGroundColor = Color.BLACK;
    /** Card front circle color stored as <code>Color</code>. */
    private Color CardFrontCircleColor = Color.RED;

    /**
     * Creates a new <code>Card</code>.
     *
     * @param aspectToRender aspect to render (<code>Path</code>)
     * @param nameToRender name to render (<code>String</code>)
     * @param cardBackGroundColor card back ground color (<code>Color</code>)
     * @param cardFrontCircleColor card front circle color (<code>Color</code>)
     */
    public Card(Path aspectToRender, String nameToRender, Color cardBackGroundColor, Color cardFrontCircleColor) {
        this.aspectToRender = aspectToRender;
        this.nameToRender = nameToRender;
        CardBackGroundColor = cardBackGroundColor;
        CardFrontCircleColor = cardFrontCircleColor;
    }

    /**
     * Creates a new <code>Card</code>.
     *
     * @param aspectToRender aspect to render (<code>Path</code>)
     * @param nameToRender name to render (<code>String</code>)
     * @param circleImageToRender circle image to render (<code>Path</code>)
     * @param cardBackGroundColor card back ground color (<code>Color</code>)
     * @param cardFrontCircleColor card front circle color (<code>Color</code>)
     */
    public Card(Path aspectToRender, String nameToRender, Path circleImageToRender,
                Color cardBackGroundColor, Color cardFrontCircleColor) {
        this(aspectToRender, nameToRender, cardBackGroundColor, cardFrontCircleColor);
        this.circleImageToRender = circleImageToRender;
    }

    /**
     * Creates a new <code>Card</code>.
     *
     * @param aspectToRender aspect to render (<code>Path</code>)
     * @param nameToRender name to render (<code>String</code>)
     */
    public Card(Path aspectToRender, String nameToRender) {
        this.aspectToRender = aspectToRender;
        this.nameToRender = nameToRender;
    }

    /**
     * Creates a new <code>Card</code>.
     *
     * @param aspectToRender aspect to render (<code>Path</code>)
     * @param nameToRender name to render (<code>String</code>)
     * @param circleImageToRender circle image to render (<code>Path</code>)
     */
    public Card(Path aspectToRender, String nameToRender, Path circleImageToRender) {
        this(aspectToRender, nameToRender);
        this.circleImageToRender = circleImageToRender;
    }

    /**
     * Creates a new <code>Card</code>.
     */
    public Card(){}

    /** Return the already-loaded main image, when assigned. */
    public BufferedImage getMainBackgroundImage() {
        return mainBackgroundImage;
    }

    /**
     * Sets the main background image.
     * Updates <code>this.mainBackgroundImage</code>.
     *
     * @param mainBackgroundImage main background image (<code>BufferedImage</code>)
     */
    public void setMainBackgroundImage(BufferedImage mainBackgroundImage) {
        this.mainBackgroundImage = mainBackgroundImage;
    }

    /** Return the already-loaded circular badge image, when assigned. */
    public BufferedImage getFrontCircleImage() {
        return frontCircleImage;
    }

    /**
     * Sets the front circle image.
     * Updates <code>this.frontCircleImage</code>.
     *
     * @param frontCircleImage front circle image (<code>BufferedImage</code>)
     */
    public void setFrontCircleImage(BufferedImage frontCircleImage) {
        this.frontCircleImage = frontCircleImage;
    }

    /**
     * Sets the render images.
     *
     * @param mainBackgroundImage main background image (<code>BufferedImage</code>)
     * @param frontCircleImage front circle image (<code>BufferedImage</code>)
     */
    public void setRenderImages(BufferedImage mainBackgroundImage, BufferedImage frontCircleImage) {
        this.mainBackgroundImage = mainBackgroundImage;
        this.frontCircleImage = frontCircleImage;
    }

    /**
     * Returns the card back ground color.
     * Reads <code>CardBackGroundColor</code>.
     *
     * @return the card back ground color
     */
    public Color getCardBackGroundColor() {
        return CardBackGroundColor;
    }

    /**
     * Sets the card back ground color.
     * Updates <code>CardBackGroundColor</code>.
     *
     * @param cardBackGroundColor card back ground color (<code>Color</code>)
     */
    public void setCardBackGroundColor(Color cardBackGroundColor) {
        CardBackGroundColor = cardBackGroundColor;
    }

    /**
     * Returns the card front circle color.
     * Reads <code>CardFrontCircleColor</code>.
     *
     * @return the card front circle color
     */
    public Color getCardFrontCircleColor() {
        return CardFrontCircleColor;
    }

    /**
     * Sets the card front circle color.
     * Updates <code>CardFrontCircleColor</code>.
     *
     * @param cardFrontCircleColor card front circle color (<code>Color</code>)
     */
    public void setCardFrontCircleColor(Color cardFrontCircleColor) {
        CardFrontCircleColor = cardFrontCircleColor;
    }

    /**get the main aspect of the image whitch shows as the image in the center*/
    public Path getAspectToRender() {
        return aspectToRender;
    }

    /**set the main aspect of the image whitch shows as the image in the center*/
    public void setAspectToRender(Path aspectToRender) {
        this.aspectToRender = aspectToRender;
    }

    /**
     * get the aspect of the image inside the circle at the lower part of the card
     */
    public Path getCircleImageToRender() {
        return circleImageToRender;
    }

    /**
     *set the aspect of the image inside the circle at the lower part of the card
     */
    public void setCircleImageToRender(Path circleImageToRender) {
        this.circleImageToRender = circleImageToRender;
    }

    /**
     *returns the unique name of the card<br>
     * Warning: this String should not be confused with the name of the Card Type (which would be either Room, Actor or Weapon)
     */
    public String getNameToRender() {
        return nameToRender;
    }

    /**
     *sets the unique name of the card<br>
     * Warning : this String should not be confused with the name of the Card Type (which would be either Room, Actor or Weapon)
     */
    public void setNameToRender(String nameToRender) {
        this.nameToRender = nameToRender;
    }

    /**
     * gets the name of the class (therefore the name of the type of Card) of this object (whitch is a class)
     */
    public String getCardType(){
        return getClass().getSimpleName();
    }
}
