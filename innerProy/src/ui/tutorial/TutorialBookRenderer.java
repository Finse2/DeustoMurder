package ui.tutorial;

import ui.noir.NoirTheme;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.Random;
import java.util.Map;
import java.util.HashMap;
import java.util.Locale;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageReadParam;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.InputStream;
import java.io.IOException;

/**
 * Represents the tutorial book renderer.
 */
public final class TutorialBookRenderer {
    /** Width stored as <code>int</code>. */
    public static final int WIDTH = 1440, HEIGHT = 900;
    /** Ink stored as <code>Color</code>. */
    private static final Color INK = TutorialTheme.INK, FADED = TutorialTheme.FADED;
    /** Leather stored as <code>Color</code>. */
    private static final Color LEATHER = new Color(34, 20, 19);
    /** Gold stored as <code>Color</code>. */
    private static final Color GOLD = TutorialTheme.GOLD, IVORY = TutorialTheme.CREAM;
    /** Title stored as <code>Font</code>. */
    private static final Font TITLE = TutorialTheme.SERIF.deriveFont(Font.BOLD), BODY = TutorialTheme.SERIF, MONO = TutorialTheme.MONO;
    /** Page count stored as <code>int</code>. */
    public static final int PAGE_COUNT = TutorialPage.ALL.size();
    /** Titles stored as <code>String[]</code>. */
    public static final String[] TITLES = TutorialPage.ALL.stream().map(TutorialPage::title).toArray(String[]::new);
    /** Roman stored as <code>String[]</code>. */
    private static final String[] ROMAN={"I","II","III","IV","V","VI","VII","VIII","IX","X"};
    /** Map stored as <code>BufferedImage</code>. */
    private final BufferedImage map;
    /**
     * Returns the result of the map operation.
     * Reads <code>map</code>.
     *
     * @return the resulting <code>BufferedImage</code> value
     */
    BufferedImage map(){return map;}
    /** Cover stored as <code>BufferedImage</code>. */
    private final BufferedImage cover;
    /** Art stored as <code>Map&lt;String, BufferedImage&gt;</code>. */
    private final Map<String,BufferedImage> art=new HashMap<>();
    /** Spreads stored as <code>BufferedImage[]</code>. */
    private final BufferedImage[] spreads = new BufferedImage[PAGE_COUNT];
    /** Pages stored as <code>BufferedImage[][]</code>. */
    private final BufferedImage[][] pages = new BufferedImage[PAGE_COUNT][2];
    /** Curl stored as <code>PageCurlRenderer</code>. */
    private final PageCurlRenderer curl = new PageCurlRenderer();

    /**
     * Creates a new <code>TutorialBookRenderer</code>.
     */
    public TutorialBookRenderer() {
        loadArt();
        map=TutorialDemoPanel.buildMap(this);
        BufferedImage paper = TutorialTheme.parchment(600, 675, 72);
        BufferedImage leather = texture(1240, 750, LEATHER, 9, 19);
        cover = render(false, paper, leather, 0);
        BufferedImage base = render(true, paper, leather, -1);
        for (int i=0;i<PAGE_COUNT;i++) {
            spreads[i] = new BufferedImage(WIDTH,HEIGHT,BufferedImage.TYPE_INT_RGB);
            Graphics2D g=graphics(spreads[i]);
            try{g.drawImage(base,0,0,null);drawChapter(g,i);}finally{g.dispose();}
            for(int side=0;side<2;side++) pages[i][side]=spreads[i].getSubimage(120+side*600,115,600,675);
        }
    }

    /**
     * Loads the art.
     */
    private void loadArt(){
        String[] names={"CRAI","Baños","Cafeteria","Laboratorios","Sala de Acusación","DeustoTech","Aula E208","Maquinas","Polideportivo","Decanato"};
        int[] numbers={1,10,9,7,3,6,5,8,3,2};
        for(int i=0;i<names.length;i++)cacheArt(names[i],"RomsLook/Imagen"+numbers[i]+".png");
        for(String name:new String[]{"David"})cacheArt(name,"cardAspects/ActorCard/"+name.toUpperCase(Locale.ROOT)+".png");
        for(String name:new String[]{"Teclado"})cacheArt(name,"cardAspects/ActorWeapon/"+name.toUpperCase(Locale.ROOT)+".png");
    }
    /**
     * Performs the cache art operation.
     *
     * @param name name (<code>String</code>)
     * @param path path (<code>String</code>)
     */
    private void cacheArt(String name,String path){try{BufferedImage image=null;try(InputStream in=TutorialBookRenderer.class.getResourceAsStream("/"+path)){if(in!=null)image=readIllustration(in);}if(image==null){for(Path dir=utils.AppPaths.root();dir!=null&&image==null;dir=dir.getParent()){for(Path candidate:new Path[]{dir.resolve("ressources").resolve(path),dir.resolve("innerProy/ressources").resolve(path)})if(Files.isRegularFile(candidate)){try(InputStream in=Files.newInputStream(candidate)){image=readIllustration(in);}if(image!=null)break;}}}if(image!=null){double scale=Math.min(1,360.0/Math.max(image.getWidth(),image.getHeight()));BufferedImage small=new BufferedImage(Math.max(1,(int)(image.getWidth()*scale)),Math.max(1,(int)(image.getHeight()*scale)),BufferedImage.TYPE_INT_ARGB);Graphics2D g=graphics(small);g.drawImage(image,0,0,small.getWidth(),small.getHeight(),null);g.dispose();art.put(normalize(name),small);}}catch(IOException|RuntimeException ignored){}}
    /**
     * Reads the illustration.
     *
     * @param stream stream (<code>InputStream</code>)
     * @return the resulting <code>BufferedImage</code> value
     * @throws IOException if an input or output operation fails
     */
    private static BufferedImage readIllustration(InputStream stream) throws IOException {
        try(var input=new MemoryCacheImageInputStream(stream)){
            var readers=ImageIO.getImageReaders(input);
            if(!readers.hasNext())return null;
            ImageReader reader=readers.next();
            try{
                reader.setInput(input,true,true);
                int sampling=Math.max(1,Math.max(reader.getWidth(0),reader.getHeight(0))/360);
                ImageReadParam param=reader.getDefaultReadParam();
                param.setSourceSubsampling(sampling,sampling,0,0);
                return reader.read(0,param);
            }finally{reader.dispose();}
        }
    }
    /**
     * Returns the result of the normalize operation.
     *
     * @param s s (<code>String</code>)
     * @return the resulting <code>String</code> value
     */
    private static String normalize(String s){return java.text.Normalizer.normalize(s,java.text.Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT).strip();}
    /**
     * Returns the result of the artwork operation.
     *
     * @param name name (<code>String</code>)
     * @return the resulting <code>BufferedImage</code> value
     */
    BufferedImage artwork(String name){return name==null?null:art.get(normalize(name));}
    /**
     * Paints the value or state handled by this method.
     * Delegates to <code>paint</code>.
     *
     * @param g graphics context used for rendering
     * @param opened opened (<code>boolean</code>)
     */
    public void paint(Graphics2D g, boolean opened) {
        paint(g,opened,0);
    }

    /**
     * Paints the value or state handled by this method.
     * Delegates to <code>g.drawImage</code>.
     *
     * @param g graphics context used for rendering
     * @param opened opened (<code>boolean</code>)
     * @param page page (<code>int</code>)
     */
    public void paint(Graphics2D g, boolean opened, int page) {
        g.drawImage(opened ? spreads[page] : cover, 0, 0, null);
    }

    /**
     * Paints the turn.
     *
     * @param g graphics context used for rendering
     * @param from from (<code>int</code>)
     * @param to to (<code>int</code>)
     * @param progress progress (<code>double</code>)
     */
    public void paintTurn(Graphics2D g,int from,int to,double progress) {
        if(from<0 || to<0 || from>=PAGE_COUNT || to>=PAGE_COUNT || from==to) throw new IllegalArgumentException("Different valid pages required");
        if(progress<=0){paint(g,true,from);return;}
        if(progress>=1){paint(g,true,to);return;}
        boolean forward=to>from;
        g.drawImage(spreads[from],0,0,null);
        int side=forward?1:0;
        g.drawImage(pages[to][side],120+side*600,115,null);
        curl.paint(g,pages[from][side],pages[to][1-side],forward,progress);
    }

    /**
     * Returns the result of the texture operation.
     *
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param base base (<code>Color</code>)
     * @param noise noise (<code>int</code>)
     * @param seed seed (<code>long</code>)
     * @return the resulting <code>BufferedImage</code> value
     */
    private static BufferedImage texture(int w, int h, Color base, int noise, long seed) {
        BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        int[] pixels = new int[w * h];
        Random random = new Random(seed);
        int[] edgeShade=new int[Math.max(w,h)];
        for(int i=0;i<edgeShade.length;i++)edgeShade[i]=(int)(14*Math.exp(-i/25.0));
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double edge = Math.min(Math.min(x, w - 1 - x), Math.min(y, h - 1 - y));
                int v = random.nextInt(noise * 2 + 1) - noise;
                v += (int)(3 * Math.sin(x * .041 + y * .025) + 2 * Math.cos(y * .071));
                v -= edgeShade[(int)edge];
                pixels[y * w + x] = (clamp(base.getRed() + v) << 16)
                        | (clamp(base.getGreen() + v) << 8) | clamp(base.getBlue() + v);
            }
        }
        result.setRGB(0, 0, w, h, pixels, 0, w);
        return result;
    }

    /**
     * Returns the result of the clamp operation.
     * Delegates to <code>Math.max</code>.
     *
     * @param v v (<code>int</code>)
     * @return the resulting <code>int</code> value
     */
    private static int clamp(int v) { return Math.max(0, Math.min(255, v)); }
    /**
     * Returns the result of the graphics operation.
     *
     * @param image image (<code>BufferedImage</code>)
     * @return the resulting <code>Graphics2D</code> value
     */
    private static Graphics2D graphics(BufferedImage image) {
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        return g;
    }

    /**
     * Renders the value or state handled by this method.
     *
     * @param opened opened (<code>boolean</code>)
     * @param paper paper (<code>BufferedImage</code>)
     * @param leather leather (<code>BufferedImage</code>)
     * @param chapter chapter (<code>int</code>)
     * @return the resulting <code>BufferedImage</code> value
     */
    private BufferedImage render(boolean opened, BufferedImage paper, BufferedImage leather, int chapter) {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = graphics(image);
        try {
            g.setPaint(new RadialGradientPaint(new Point2D.Double(720, 390), 825,
                    new float[]{0, .55f, 1}, new Color[]{new Color(61, 43, 26), new Color(17, 11, 11), new Color(3, 3, 4)}));
            g.fillRect(0, 0, WIDTH, HEIGHT);
            text(g, "D E U S T O M U R D E R   /   C O N F I D E N T I A L", MONO.deriveFont(12f), GOLD, 52, 48);
            line(g, 52, 62, 1388, 62, new Color(112, 81, 61, 110));
            text(g, opened ? "FIELD MANUAL  /  EDITION 01" : "SEALED ARCHIVE  /  FIELD EDITION", MONO.deriveFont(11f), GOLD, 52, 858);
            if (opened) drawSpread(g, paper, leather, chapter); else drawCover(g, leather);
        } finally { g.dispose(); }
        return image;
    }

    /**
     * Performs the shadow operation.
     *
     * @param g graphics context used for rendering
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     */
    private static void shadow(Graphics2D g, int x, int y, int w, int h) {
        for (int i = 35; i > 0; i--) {
            g.setColor(new Color(0, 0, 0, 4 + (35 - i) / 8));
            g.fillRoundRect(x - i, y + 13 - i / 2, w + i * 2, h + i * 2, 25 + i, 25 + i);
        }
    }

    /**
     * Performs the textured operation.
     *
     * @param g graphics context used for rendering
     * @param texture texture (<code>BufferedImage</code>)
     * @param shape shape (<code>Shape</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     */
    private static void textured(Graphics2D g, BufferedImage texture, Shape shape, int x, int y, int w, int h) {
        Shape clip = g.getClip();
        g.clip(shape); g.drawImage(texture, x, y, w, h, null); g.setClip(clip);
    }

    /**
     * Draws the cover.
     *
     * @param g graphics context used for rendering
     * @param leather leather (<code>BufferedImage</code>)
     */
    private static void drawCover(Graphics2D g, BufferedImage leather) {
        int x = 440, y = 98, w = 560, h = 704;
        shadow(g, x, y, w, h);
        g.setColor(new Color(130, 105, 75));
        g.fillRoundRect(x + 17, y + 12, w - 8, h, 17, 17);
        for (int i = 0; i < 13; i++) line(g, x + 23, y + h - i, x + w - 2, y + h - i, new Color(70, 49, 35, 100));
        Shape board = new RoundRectangle2D.Double(x, y, w, h, 19, 19);
        textured(g, leather, board, x, y, w, h);
        g.setPaint(new GradientPaint(x, y, new Color(255, 195, 129, 25), x+w, y+h, new Color(0, 0, 0, 125)));
        g.fill(board);
        g.setColor(new Color(12, 8, 10)); g.setStroke(new BasicStroke(3)); g.draw(board);
        g.setPaint(new LinearGradientPaint(x, 0, x + 56, 0, new float[]{0,.25f,.75f,1},
                new Color[]{new Color(7,5,7),new Color(73,40,40),new Color(37,18,23),new Color(8,6,8)}));
        g.fillRoundRect(x+4,y+4,52,h-8,12,12);
        for (int k = 0; k < 4; k++) {
            int yy = y+72+k*185;
            g.setColor(new Color(100,62,47)); g.fillRoundRect(x+5,yy,49,10,5,5);
            line(g,x+9,yy+1,x+50,yy+1,GOLD.darker());
        }
        frame(g, x+76,y+31,w-107,h-62,GOLD);
        frame(g, x+85,y+40,w-125,h-80,new Color(145,111,75));
        center(g,"D E U S T O M U R D E R", MONO.deriveFont(14f), GOLD, x+305, y+118);
        emblem(g,x+305,y+244,73,GOLD);
        center(g,"THE DETECTIVE'S", TITLE.deriveFont(33f), IVORY, x+305,y+379);
        center(g,"HANDBOOK", TITLE.deriveFont(48f), GOLD, x+305,y+436);
        ornament(g,x+305,y+468,GOLD,148);
        center(g,"A MANUAL OF DARK INVESTIGATIONS", MONO.deriveFont(11f), GOLD,x+305,y+513);
        center(g,"ARCHIVE No. 001  ·  RESTRICTED", MONO.deriveFont(12f), GOLD,x+305,y+599);
        center(g,"UNIVERSITY OF DEUSTO", BODY.deriveFont(11f), NoirTheme.SECONDARY_TEXT,x+305,y+627);
    }

    /**
     * Draws the spread.
     *
     * @param g graphics context used for rendering
     * @param paper paper (<code>BufferedImage</code>)
     * @param leather leather (<code>BufferedImage</code>)
     * @param chapter chapter (<code>int</code>)
     */
    private void drawSpread(Graphics2D g, BufferedImage paper, BufferedImage leather, int chapter) {
        int x=100,y=100,w=1240,h=710;
        shadow(g,x,y,w,h);
        Shape board=new RoundRectangle2D.Double(x,y,w,h,22,22);
        textured(g,leather,board,x,y,w,h);
        g.setColor(GOLD.darker()); g.setStroke(new BasicStroke(2)); g.draw(board);
        for (int i=9;i>=0;i--) {
            g.setColor(i%2==0?new Color(165,139,102):new Color(193,170,130));
            g.fillRoundRect(116,114+i,1208,677,13,13);
        }
        page(g,paper,120,115,600,675,true);
        page(g,paper,720,115,600,675,false);
        g.setPaint(new LinearGradientPaint(686,0,754,0,new float[]{0,.36f,.5f,.64f,1},
                new Color[]{new Color(0,0,0,0),new Color(47,30,17,60),new Color(22,12,9,175),new Color(58,38,19,70),new Color(0,0,0,0)}));
        g.fillRect(686,116,68,674);
        if(chapter>=0)drawChapter(g,chapter);
        Path2D ribbon=new Path2D.Double(); ribbon.moveTo(1194,102); ribbon.lineTo(1230,102); ribbon.lineTo(1230,114); ribbon.lineTo(1212,110); ribbon.lineTo(1194,114); ribbon.closePath();
        g.setColor(new Color(55,23,29,100)); g.translate(3,4); g.fill(ribbon); g.translate(-3,-4);
        g.setPaint(new GradientPaint(1194,0,NoirTheme.DARK_CRIMSON,1230,0,NoirTheme.CRIMSON.darker())); g.fill(ribbon);
        g.setColor(GOLD.darker()); g.draw(ribbon);

    }

    /**
     * Performs the page operation.
     *
     * @param g graphics context used for rendering
     * @param paper paper (<code>BufferedImage</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param left left (<code>boolean</code>)
     */
    private static void page(Graphics2D g,BufferedImage paper,int x,int y,int w,int h,boolean left) {
        Path2D p=new Path2D.Double(); p.moveTo(x+7,y+3); p.quadTo(x+w*.6,y-9,x+w,y+8); p.lineTo(x+w,y+h-5); p.quadTo(x+w*.4,y+h+8,x+4,y+h-4); p.quadTo(x-3,y+h*.5,x+7,y+3); p.closePath();
        textured(g,paper,p,x,y,w,h);
        g.setPaint(new GradientPaint(left?x+w:x,y,new Color(95,65,35,63),left?x+w-120:x+120,y,new Color(255,248,218,0)));
        g.fill(p); g.setColor(new Color(115,86,53)); g.setStroke(new BasicStroke(1)); g.draw(p);
        frame(g,x+30,y+26,w-60,h-52,new Color(133,99,65,115));
    }

    /**
     * Draws the chapter.
     *
     * @param g graphics context used for rendering
     * @param chapter chapter (<code>int</code>)
     */
    private void drawChapter(Graphics2D g,int chapter) {
        TutorialPage entry=TutorialPage.ALL.get(chapter);
        int x=174;
        text(g,"RESTRICTED ARCHIVE   /   CHAPTER "+ROMAN[chapter],MONO.deriveFont(12f),FADED,x,172);
        Font heading=TITLE.deriveFont(43f);
        while(g.getFontMetrics(heading).stringWidth(entry.title())>490)heading=heading.deriveFont(heading.getSize2D()-1);
        text(g,entry.title(),heading,INK,x,228);
        text(g,entry.subtitle(),BODY.deriveFont(Font.ITALIC,22f),FADED,x,262);
        ornament(g,416,281,FADED,238);
        int y=TutorialTheme.paragraph(g,entry.introduction(),BODY.deriveFont(22f),INK,x,321,478,30);
        y=TutorialTheme.paragraph(g,entry.detail(),BODY.deriveFont(21f),INK,x,y+17,478,29);
        // The marginal note uses smaller type and a handwritten-looking red ink rule.
        int noteY=Math.max(625,y+14);
        line(g,x,noteY-22,x+476,noteY-22,new Color(106,57,38,100));
        text(g,"MARGINALIA",MONO.deriveFont(11f),TutorialTheme.WINE,x,noteY);
        TutorialTheme.paragraph(g,entry.note(),BODY.deriveFont(Font.ITALIC,18f),FADED,x,noteY+25,478,22);
        text(g,String.format("%02d",chapter*2+1),MONO.deriveFont(12f),FADED,x,758);
        text(g,"THE DETECTIVE'S HANDBOOK",MONO.deriveFont(10f),FADED,439,758);
        text(g,"ILLUSTRATED PLATE   /   "+String.format("%02d",chapter+1),MONO.deriveFont(12f),FADED,770,172);
        Font title=TITLE.deriveFont(34f);
        while(g.getFontMetrics(title).stringWidth(entry.plate())>500)title=title.deriveFont(title.getSize2D()-1);
        text(g,entry.plate(),title,INK,770,224);
        ornament(g,1020,242,FADED,250);
        Graphics2D illustration=(Graphics2D)g.create();
        try{illustration.translate(770,258);TutorialDemoPanel.paintScene(illustration,this,chapter,-1,0,0,-1,false);}finally{illustration.dispose();}
        TutorialTheme.paragraph(g,entry.hint(),BODY.deriveFont(Font.ITALIC,18f),TutorialTheme.WINE,770,706,500,22);
        text(g,"INTERACTIVE ILLUSTRATION  /  OPTIONAL",MONO.deriveFont(10f),FADED,770,758);
        text(g,String.format("%02d",chapter*2+2),MONO.deriveFont(12f),FADED,1248,758);
    }

    /**
     * Paints the opening.
     *
     * @param g graphics context used for rendering
     * @param page page (<code>int</code>)
     * @param value value (<code>double</code>)
     * @param backdrop backdrop (<code>BufferedImage</code>)
     */
    public void paintOpening(Graphics2D g,int page,double value,BufferedImage backdrop) {
        double t=Math.max(0,Math.min(1,value));
        if(t>=1){paint(g,true,page);return;}
        Graphics2D scene=(Graphics2D)g.create();
        try {
            scene.setColor(NoirTheme.BACKGROUND);scene.fillRect(0,0,WIDTH,HEIGHT);
            if(backdrop!=null){scene.drawImage(backdrop,0,0,WIDTH,HEIGHT,null);scene.setColor(new Color(0,0,0,(int)(75+155*t)));scene.fillRect(0,0,WIDTH,HEIGHT);}
            double lift=ease(Math.min(1,t/.42)), open=ease(Math.max(0,(t-.42)/.58));
            double hinge=440+280*open, sc=.63+.37*lift;
            Graphics2D book=(Graphics2D)scene.create();
            try {
                book.translate(720,450+500*(1-lift));book.scale(sc,sc);book.rotate(-.08*(1-lift));book.translate(-720,-450);
                if(open>0) {
                    Shape saved=book.getClip();
                    double left=720-620*open;
                    book.clip(new Rectangle2D.Double(left,95,1340-left,720));
                    book.setComposite(AlphaComposite.SrcOver.derive((float)Math.min(1,open*5)));
                    book.drawImage(spreads[page],0,0,null);book.setClip(saved);book.setComposite(AlphaComposite.SrcOver);
                }
                double angle=Math.PI*open, projected=Math.cos(angle), width=560*projected;
                if(Math.abs(width)>1){
                    Graphics2D leaf=(Graphics2D)book.create();
                    try{
                        leaf.translate(hinge,98-35*Math.sin(angle));leaf.scale(Math.abs(projected),1+.08*Math.sin(angle));
                        if(projected<0){leaf.translate(-560,0);leaf.drawImage(pages[page][0],0,0,560,704,null);}else leaf.drawImage(cover,0,0,560,704,440,98,1000,802,null);
                        leaf.setColor(new Color(30,14,10,(int)(105*Math.sin(angle))));leaf.fillRoundRect(0,0,560,704,12,12);
                    }finally{leaf.dispose();}
                }
            }finally{book.dispose();}
            if(open>.85){scene.setComposite(AlphaComposite.SrcOver.derive((float)ease((open-.85)/.15)));scene.drawImage(spreads[page],0,0,null);}
        }finally{scene.dispose();}
    }
    /**
     * Returns the result of the ease operation.
     *
     * @param x x (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private static double ease(double x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}

    /**
     * Performs the text operation.
     *
     * @param g graphics context used for rendering
     * @param s s (<code>String</code>)
     * @param font font (<code>Font</code>)
     * @param color color (<code>Color</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     */
    private static void text(Graphics2D g,String s,Font font,Color color,int x,int y){g.setFont(font);g.setColor(color);g.drawString(s,x,y);}
    /**
     * Performs the center operation.
     *
     * @param g graphics context used for rendering
     * @param s s (<code>String</code>)
     * @param font font (<code>Font</code>)
     * @param color color (<code>Color</code>)
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     */
    private static void center(Graphics2D g,String s,Font font,Color color,int x,int y){g.setFont(font);g.setColor(color);g.drawString(s,x-g.getFontMetrics().stringWidth(s)/2,y);}
    /**
     * Performs the line operation.
     *
     * @param g graphics context used for rendering
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param x2 x2 (<code>int</code>)
     * @param y2 y2 (<code>int</code>)
     * @param color color (<code>Color</code>)
     */
    private static void line(Graphics2D g,int x,int y,int x2,int y2,Color color){g.setColor(color);g.setStroke(new BasicStroke(1));g.drawLine(x,y,x2,y2);}
    /**
     * Performs the frame operation.
     *
     * @param g graphics context used for rendering
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param w w (<code>int</code>)
     * @param h h (<code>int</code>)
     * @param color color (<code>Color</code>)
     */
    private static void frame(Graphics2D g,int x,int y,int w,int h,Color color){g.setColor(color);g.setStroke(new BasicStroke(1));g.drawRoundRect(x,y,w,h,7,7);for(int dx:new int[]{0,w})for(int dy:new int[]{0,h}){int sx=dx==0?1:-1,sy=dy==0?1:-1;g.drawLine(x+dx+sx*5,y+dy+sy*17,x+dx+sx*5,y+dy+sy*5);g.drawLine(x+dx+sx*5,y+dy+sy*5,x+dx+sx*17,y+dy+sy*5);}}
    /**
     * Performs the ornament operation.
     *
     * @param g graphics context used for rendering
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param color color (<code>Color</code>)
     * @param half half (<code>int</code>)
     */
    private static void ornament(Graphics2D g,int x,int y,Color color,int half){line(g,x-half,y,x-9,y,color);line(g,x+9,y,x+half,y,color);Path2D d=new Path2D.Double();d.moveTo(x-5,y);d.lineTo(x,y-5);d.lineTo(x+5,y);d.lineTo(x,y+5);d.closePath();g.draw(d);}
    /**
     * Performs the emblem operation.
     *
     * @param g graphics context used for rendering
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param r r (<code>int</code>)
     * @param color color (<code>Color</code>)
     */
    private static void emblem(Graphics2D g,int x,int y,int r,Color color){g.setColor(color);g.setStroke(new BasicStroke(1.2f));for(double f:new double[]{1,.85,.66}){double a=r*f;g.draw(new Ellipse2D.Double(x-a,y-a,2*a,2*a));}for(int i=0;i<48;i++){double a=i*Math.PI/24;double q=i%4==0?.86:.94;g.draw(new Line2D.Double(x+r*q*Math.cos(a),y+r*q*Math.sin(a),x+r*Math.cos(a),y+r*Math.sin(a)));}Path2D d=new Path2D.Double();d.moveTo(x,y-r*.61);d.lineTo(x+r*.61,y);d.lineTo(x,y+r*.61);d.lineTo(x-r*.61,y);d.closePath();g.draw(d);double a=r*.23;g.draw(new Ellipse2D.Double(x-a,y-a,2*a,2*a));g.draw(new Line2D.Double(x+a*.7,y+a*.7,x+r*.46,y+r*.46));}
}
