package ui.tutorial;

import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/** The reading palette is independent of the look-and-feel of Swing. */
final class TutorialTheme {
    /** Ink stored as <code>Color</code>. */
    static final Color INK = new Color(48, 29, 21), FADED = new Color(97, 63, 42);
    /** Gold stored as <code>Color</code>. */
    static final Color GOLD = new Color(181, 145, 89), PAPER = new Color(216, 190, 143);
    /** Night stored as <code>Color</code>. */
    static final Color NIGHT = new Color(23, 18, 18), WINE = new Color(112, 43, 40);
    /** Cream stored as <code>Color</code>. */
    static final Color CREAM = new Color(240, 218, 174);
    /** Serif stored as <code>Font</code>. */
    static final Font SERIF = new Font("Georgia", Font.PLAIN, 20).getFamily().equals(Font.DIALOG)
            ? new Font(Font.SERIF, Font.PLAIN, 20) : new Font("Georgia", Font.PLAIN, 20);
    /** Mono stored as <code>Font</code>. */
    static final Font MONO = new Font(Font.MONOSPACED, Font.PLAIN, 12);
    /**
     * Creates a new <code>TutorialTheme</code>.
     */
    private TutorialTheme() {}

    /**
     * Performs the quality operation.
     *
     * @param g graphics context used for rendering
     */
    static void quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    }
    /**
     * Performs the text operation.
     *
     * @param g graphics context used for rendering
     * @param value value (<code>String</code>)
     * @param font font (<code>Font</code>)
     * @param color color (<code>Color</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     */
    static void text(Graphics2D g, String value, Font font, Color color, int x, int y) {
        g.setFont(font); g.setColor(color); g.drawString(value,x,y);
    }
    /**
     * Performs the center operation.
     *
     * @param g graphics context used for rendering
     * @param value value (<code>String</code>)
     * @param font font (<code>Font</code>)
     * @param color color (<code>Color</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     */
    static void center(Graphics2D g,String value,Font font,Color color,int x,int y) {
        g.setFont(font); text(g,value,font,color,x-g.getFontMetrics().stringWidth(value)/2,y);
    }
    /**
     * Returns the result of the paragraph operation.
     *
     * @param g graphics context used for rendering
     * @param value value (<code>String</code>)
     * @param font font (<code>Font</code>)
     * @param color color (<code>Color</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param width width (<code>int</code>)
     * @param leading leading (<code>int</code>)
     * @return the resulting <code>int</code> value
     */
    static int paragraph(Graphics2D g,String value,Font font,Color color,int x,int y,int width,int leading) {
        g.setFont(font); g.setColor(color); FontMetrics fm=g.getFontMetrics(); String line="";
        for(String word:value.split(" ")) {
            String next=line.isEmpty()?word:line+" "+word;
            if(!line.isEmpty()&&fm.stringWidth(next)>width){g.drawString(line,x,y); y+=leading;line=word;}else line=next;
        }
        if(!line.isEmpty()){g.drawString(line,x,y);y+=leading;}return y;
    }
    /**
     * Returns the result of the parchment operation.
     *
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param seed seed (<code>long</code>)
     * @return the resulting <code>BufferedImage</code> value
     */
    static BufferedImage parchment(int w,int h,long seed) {
        BufferedImage result=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        Random random=new Random(seed); int[] pixels=new int[w*h];
        double[] sx=new double[12],sy=new double[12],sr=new double[12];
        for(int i=0;i<sx.length;i++){sx[i]=random.nextDouble()*w;sy[i]=random.nextDouble()*h;sr[i]=35+random.nextDouble()*110;}
        // Gaussian stains are separable: compute exponential terms once per axis.
        double[][] gx=new double[sx.length][w], gy=new double[sy.length][h];
        for(int i=0;i<sx.length;i++){
            double radius2=sr[i]*sr[i];
            for(int x=0;x<w;x++){double dx=x-sx[i];gx[i][x]=7*Math.exp(-dx*dx/radius2);}
            for(int y=0;y<h;y++){double dy=y-sy[i];gy[i][y]=Math.exp(-dy*dy/radius2);}
        }
        double[] sinY=new double[h],cosX=new double[w],sinSum=new double[w+h],edgeFade=new double[Math.max(w,h)];
        for(int y=0;y<h;y++)sinY[y]=3*Math.sin(y*.09);
        for(int x=0;x<w;x++)cosX[x]=4*Math.cos(x*.054);
        for(int i=0;i<sinSum.length;i++)sinSum[i]=2*Math.sin(i*.19);
        for(int i=0;i<edgeFade.length;i++)edgeFade[i]=18*Math.exp(-i/60.0);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++) {
            double edge=Math.min(Math.min(x,w-1-x),Math.min(y,h-1-y));
            double irregular=sinY[y]+cosX[x]+sinSum[x+y];
            double burn=78*Math.exp(-Math.max(0,edge+irregular)/13.0)+edgeFade[(int)edge];
            double stain=0;for(int i=0;i<sx.length;i++)stain+=gx[i][x]*gy[i][y];
            double grain=random.nextInt(13)-6+3*Math.sin(x*.044+y*.031)+2*Math.cos(y*.14);
            int r=clamp((int)(222+grain-burn-stain)),gr=clamp((int)(199+grain-burn*1.08-stain)),b=clamp((int)(157+grain-burn*1.12-stain));
            pixels[y*w+x]=r<<16|gr<<8|b;
        }
        result.setRGB(0,0,w,h,pixels,0,w);
        Graphics2D g=result.createGraphics();quality(g);
        for(int i=0;i<2200;i++){int x=random.nextInt(w),y=random.nextInt(h);g.setColor(new Color(65,40,20,random.nextInt(24)));g.drawLine(x,y,x+1+random.nextInt(4),y+random.nextInt(2));}
        g.setPaint(new RadialGradientPaint(new Point2D.Double(w*.45,h*.25),(float)(h*.85),new float[]{0,.65f,1},new Color[]{new Color(255,235,180,25),new Color(255,235,180,0),new Color(52,26,12,34)}));g.fillRect(0,0,w,h);g.dispose();return result;
    }
    /**
     * Returns the result of the clamp operation.
     * Delegates to <code>Math.max</code>.
     *
     * @param x x (<code>int</code>)
     * @return the resulting <code>int</code> value
     */
    private static int clamp(int x){return Math.max(0,Math.min(255,x));}
}
