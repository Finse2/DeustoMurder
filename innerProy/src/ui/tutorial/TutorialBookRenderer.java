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
import java.io.InputStream;
import java.io.IOException;

public final class TutorialBookRenderer {
    public static final int WIDTH = 1440, HEIGHT = 900;
    private static final Color INK = new Color(54, 35, 29), FADED = new Color(112, 82, 59);
    private static final Color LEATHER = NoirTheme.DARK_CRIMSON.darker().darker();
    private static final Color GOLD = NoirTheme.GOLD, IVORY = NoirTheme.TEXT;
    private static final Font TITLE = NoirTheme.TITLE_FONT.getFamily().equals(Font.DIALOG)
            ? new Font(Font.SERIF, Font.BOLD, 18) : NoirTheme.TITLE_FONT;
    private static final Font BODY = NoirTheme.BODY_FONT, MONO = NoirTheme.SUBTITLE_FONT;
    public static final int PAGE_COUNT = 10;
    public static final String[] TITLES = {"The Crime", "The Evidence", "Know Your Surroundings", "Your Turn", "Follow the Path", "Secret Passages", "Form a Suspicion", "The Detective's Notes", "The Final Accusation", "Your First Investigation"};
    private static final String[] ROMAN={"I","II","III","IV","V","VI","VII","VIII","IX","X"};
    private static final String[] LESSONS={
            "Find the suspect, weapon and room concealed in the case file.",
            "Cards are dealt only once at the beginning. Your own cards and public clues cannot be in the solution. Cards shown privately are evidence only for the recipient.",
            "Explore the corridors and room entrances. The accusation room is reserved for final accusations and is not a possible crime location.",
            "Roll the dice once, then choose a legal destination within your movement allowance. You can end the turn after rolling or using a secret passage, unless an accusation is required.",
            "Use the highlighted destinations. Walls and occupied positions may prevent movement. Enter a room through an authorized entrance. A normal move consumes the movement opportunity for that turn.",
            "CRAI and Decanato are connected, as are Cafeteria and Maquinas. Use a passage before rolling; it replaces the ordinary move and allows a suggestion in the destination room.",
            "Make one suggestion per turn after entering a valid room. The room must match your current location. If you start inside a room, leave and enter a room again, or use an available passage.",
            "Record known cards and keep uncertain possibilities open. A refutation shows that a rival has at least one of the proposed cards; only the recipient sees the revealed card.",
            "Enter the accusation room to make your final accusation that turn. A correct theory wins. A wrong theory or a timeout there eliminates you. Eliminated players keep their cards hidden.",
            "Review your cards, roll, enter a room, make a suggestion and use the evidence to narrow your theory. Then reach the accusation room and submit a final accusation."
    };
    private static final String[][] STEPS={
            {"Identify the suspect", "Identify the weapon", "Identify the crime room"},
            {"Inspect your hand", "Review public clues", "Exclude known cards"},
            {"Locate room entrances", "Identify corridors", "Find the accusation room"},
            {"Roll the dice", "Choose a legal move", "End your turn"},
            {"Check your movement budget", "Choose a reachable tile", "Enter a room"},
            {"CRAI  <->  Decanato", "Cafeteria  <->  Maquinas", "Suggest in the destination"},
            {"Enter a room this turn", "Select suspect and weapon", "Read the private refutation"},
            {"Mark known cards", "Track unresolved evidence", "Combine clues carefully"},
            {"Reach the accusation room", "Select the complete theory", "Accept the verdict"},
            {"Inspect, roll and move", "Suggest and deduce", "Accuse to solve the case"}
    };
    private final BufferedImage cover;
    private final Map<String,BufferedImage> art=new HashMap<>();
    private final BufferedImage[] spreads = new BufferedImage[PAGE_COUNT];
    private final BufferedImage[][] pages = new BufferedImage[PAGE_COUNT][2];
    private final PageCurlRenderer curl = new PageCurlRenderer();

    public TutorialBookRenderer() {
        loadArt();
        BufferedImage paper = texture(590, 685, new Color(222, 203, 165), 11, 72);
        BufferedImage leather = texture(1240, 750, LEATHER, 9, 19);
        cover = render(false, paper, leather, 0);
        for (int i=0;i<PAGE_COUNT;i++) {
            spreads[i] = render(true, paper, leather, i);
            for(int side=0;side<2;side++) pages[i][side]=spreads[i].getSubimage(120+side*600,115,600,675);
        }
    }

    private void loadArt(){
        String[] names={"CRAI","Baños","Cafeteria","Laboratorios","Sala de Acusación","DeustoTech","Aula E208","Maquinas","Polideportivo","Decanato"};
        int[] numbers={1,10,9,7,3,6,5,8,3,2};
        for(int i=0;i<names.length;i++)cacheArt(names[i],"RomsLook/Imagen"+numbers[i]+".png");
        for(String name:new String[]{"Garaizar","Luka","David","Andrada","Antal","Bringas"})cacheArt(name,"cardAspects/ActorCard/"+name.toUpperCase(Locale.ROOT)+".png");
        for(String name:new String[]{"Machete","Tiza","Teclado","Cable","Silla","Destornillador"})cacheArt(name,"cardAspects/ActorWeapon/"+name.toUpperCase(Locale.ROOT)+".png");
    }
    private void cacheArt(String name,String path){try{BufferedImage image=null;try(InputStream in=TutorialBookRenderer.class.getResourceAsStream("/"+path)){if(in!=null)image=ImageIO.read(in);}if(image==null){for(Path dir=Path.of("").toAbsolutePath();dir!=null&&image==null;dir=dir.getParent()){for(Path candidate:new Path[]{dir.resolve("ressources").resolve(path),dir.resolve("innerProy/ressources").resolve(path)})if(Files.isRegularFile(candidate)){image=ImageIO.read(candidate.toFile());if(image!=null)break;}}}if(image!=null){double scale=Math.min(1,360.0/Math.max(image.getWidth(),image.getHeight()));BufferedImage small=new BufferedImage(Math.max(1,(int)(image.getWidth()*scale)),Math.max(1,(int)(image.getHeight()*scale)),BufferedImage.TYPE_INT_ARGB);Graphics2D g=graphics(small);g.drawImage(image,0,0,small.getWidth(),small.getHeight(),null);g.dispose();art.put(normalize(name),small);}}catch(IOException|RuntimeException ignored){}}
    private static String normalize(String s){return java.text.Normalizer.normalize(s,java.text.Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT).strip();}
    BufferedImage artwork(String name){return name==null?null:art.get(normalize(name));}
    public void paint(Graphics2D g, boolean opened) {
        paint(g,opened,0);
    }

    public void paint(Graphics2D g, boolean opened, int page) {
        g.drawImage(opened ? spreads[page] : cover, 0, 0, null);
    }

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

    private static BufferedImage texture(int w, int h, Color base, int noise, long seed) {
        BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        int[] pixels = new int[w * h];
        Random random = new Random(seed);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double edge = Math.min(Math.min(x, w - 1 - x), Math.min(y, h - 1 - y));
                int v = random.nextInt(noise * 2 + 1) - noise;
                v += (int)(3 * Math.sin(x * .041 + y * .025) + 2 * Math.cos(y * .071));
                v -= (int)(14 * Math.exp(-edge / 25));
                pixels[y * w + x] = (clamp(base.getRed() + v) << 16)
                        | (clamp(base.getGreen() + v) << 8) | clamp(base.getBlue() + v);
            }
        }
        result.setRGB(0, 0, w, h, pixels, 0, w);
        return result;
    }

    private static int clamp(int v) { return Math.max(0, Math.min(255, v)); }
    private static Graphics2D graphics(BufferedImage image) {
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        return g;
    }

    private static BufferedImage render(boolean opened, BufferedImage paper, BufferedImage leather, int chapter) {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = graphics(image);
        try {
            g.setPaint(new RadialGradientPaint(new Point2D.Double(720, 390), 825,
                    new float[]{0, .55f, 1}, new Color[]{new Color(64, 46, 37), NoirTheme.BACKGROUND, new Color(5, 5, 7)}));
            g.fillRect(0, 0, WIDTH, HEIGHT);
            text(g, "D E U S T O M U R D E R   /   C O N F I D E N T I A L", MONO.deriveFont(12f), GOLD, 52, 48);
            line(g, 52, 62, 1388, 62, new Color(112, 81, 61, 110));
            text(g, opened ? "FIELD MANUAL  /  EDITION 01" : "PERSONNEL TRAINING  /  ARCHIVE 001", MONO.deriveFont(11f), GOLD, 52, 858);
            if (opened) drawSpread(g, paper, leather, chapter); else drawCover(g, leather);
        } finally { g.dispose(); }
        return image;
    }

    private static void shadow(Graphics2D g, int x, int y, int w, int h) {
        for (int i = 35; i > 0; i--) {
            g.setColor(new Color(0, 0, 0, 4 + (35 - i) / 8));
            g.fillRoundRect(x - i, y + 13 - i / 2, w + i * 2, h + i * 2, 25 + i, 25 + i);
        }
    }

    private static void textured(Graphics2D g, BufferedImage texture, Shape shape, int x, int y, int w, int h) {
        Shape clip = g.getClip();
        g.clip(shape); g.drawImage(texture, x, y, w, h, null); g.setClip(clip);
    }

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
        center(g,"CONFIDENTIAL INVESTIGATION MANUAL", MONO.deriveFont(11f), GOLD,x+305,y+513);
        center(g,"FIELD EDITION  ·  001", MONO.deriveFont(12f), GOLD,x+305,y+599);
        center(g,"UNIVERSITY OF DEUSTO", BODY.deriveFont(11f), NoirTheme.SECONDARY_TEXT,x+305,y+627);
    }

    private static void drawSpread(Graphics2D g, BufferedImage paper, BufferedImage leather, int chapter) {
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
        if(chapter==0){drawLeft(g);drawRight(g);}else drawPreview(g,chapter);
        Path2D ribbon=new Path2D.Double(); ribbon.moveTo(1194,102); ribbon.lineTo(1230,102); ribbon.lineTo(1230,114); ribbon.lineTo(1212,110); ribbon.lineTo(1194,114); ribbon.closePath();
        g.setColor(new Color(55,23,29,100)); g.translate(3,4); g.fill(ribbon); g.translate(-3,-4);
        g.setPaint(new GradientPaint(1194,0,NoirTheme.DARK_CRIMSON,1230,0,NoirTheme.CRIMSON.darker())); g.fill(ribbon);
        g.setColor(GOLD.darker()); g.draw(ribbon);

    }

    private static void page(Graphics2D g,BufferedImage paper,int x,int y,int w,int h,boolean left) {
        Path2D p=new Path2D.Double(); p.moveTo(x+7,y+3); p.quadTo(x+w*.6,y-9,x+w,y+8); p.lineTo(x+w,y+h-5); p.quadTo(x+w*.4,y+h+8,x+4,y+h-4); p.quadTo(x-3,y+h*.5,x+7,y+3); p.closePath();
        textured(g,paper,p,x,y,w,h);
        g.setPaint(new GradientPaint(left?x+w:x,y,new Color(95,65,35,63),left?x+w-120:x+120,y,new Color(255,248,218,0)));
        g.fill(p); g.setColor(new Color(115,86,53)); g.setStroke(new BasicStroke(1)); g.draw(p);
        frame(g,x+30,y+26,w-60,h-52,new Color(133,99,65,115));
    }

    private static void drawLeft(Graphics2D g) {
        int x=174;
        text(g,"CASE FILE  /  CHAPTER I",MONO.deriveFont(13f),FADED,x,170);
        text(g,"The Crime",TITLE.deriveFont(46f),INK,x,227);
        ornament(g,416,249,FADED,238);
        paragraph(g,"Every investigation begins with three unanswered questions. Your task is to discover who committed the crime, what weapon was used and where it happened.",x,289,475,23);
        int[] xs={x,x+163,x+326}; String[] names={"SUSPECT","WEAPON","LOCATION"};
        Color[] colors={NoirTheme.SUSPECT_CARD,NoirTheme.WEAPON_CARD,NoirTheme.LOCATION_CARD};
        for(int i=0;i<3;i++) {
            int cx=xs[i],cy=401;
            g.setColor(new Color(60,40,25,40));g.fillRoundRect(cx+3,cy+5,145,164,9,9);
            g.setColor(colors[i]);g.fillRoundRect(cx,cy,145,164,8,8);
            frame(g,cx+8,cy+8,129,148,GOLD);
            center(g,names[i],MONO.deriveFont(11f),IVORY,cx+72,cy+26);
            symbol(g,i,cx+72,cy+83,GOLD);
            center(g,"CLASSIFIED",MONO.deriveFont(10f),GOLD,cx+72,cy+142);
        }
        text(g,"DETECTIVE'S NOTE",MONO.deriveFont(12f),FADED,x,613);
        g.setFont(TITLE.deriveFont(Font.ITALIC,18f));g.setColor(INK);
        g.drawString("Never mistake a suspicion for proof.",x,646);
        line(g,x,666,x+475,666,new Color(130,99,64,100));
        text(g,"01",MONO.deriveFont(13f),FADED,x,751);
        text(g,"THE DETECTIVE'S HANDBOOK",MONO.deriveFont(10f),FADED,x+267,751);
    }

    private static void drawRight(Graphics2D g) {
        int x=776;
        text(g,"INVESTIGATION DOSSIER  /  001",MONO.deriveFont(13f),FADED,x,170);
        text(g,"The missing truth",TITLE.deriveFont(34f),INK,x,222);
        paragraph(g,"Three concealed cards form the solution. The rest of the evidence will help you rule out possibilities.",x,261,477,22);
        int bx=x+12,by=344,bw=455,bh=274;
        g.setColor(new Color(95,61,32,50));g.fillRoundRect(bx+7,by+9,bw,bh,7,7);
        g.setPaint(new GradientPaint(bx,by,new Color(182,153,110),bx+bw,by+bh,new Color(155,122,82)));
        Path2D folder=new Path2D.Double();folder.moveTo(bx,by+20);folder.lineTo(bx+145,by+20);folder.lineTo(bx+159,by);folder.lineTo(bx+280,by);folder.lineTo(bx+294,by+20);folder.lineTo(bx+bw,by+20);folder.lineTo(bx+bw,by+bh);folder.lineTo(bx,by+bh);folder.closePath();g.fill(folder);g.setColor(FADED);g.draw(folder);
        for(int i=0;i<3;i++) {
            int cx=bx+22+i*142,cy=by+60;
            g.setColor(new Color(40,25,24));g.fillRoundRect(cx,cy,125,159,9,9);
            frame(g,cx+7,cy+7,111,145,GOLD.darker());
            emblem(g,cx+62,cy+72,31,GOLD);
            center(g,"?",TITLE.deriveFont(26f),IVORY,cx+62,cy+83);
            center(g,new String[]{"WHO","WHAT","WHERE"}[i],MONO.deriveFont(11f),GOLD,cx+62,cy+139);
        }
        Graphics2D stamp=(Graphics2D)g.create();stamp.rotate(-.08,bx+bw/2.0,by+bh-27);stamp.setColor(new Color(110,43,41,185));stamp.setStroke(new BasicStroke(2));stamp.drawRoundRect(bx+121,by+bh-48,212,37,4,4);center(stamp,"CONFIDENTIAL",TITLE.deriveFont(19f),new Color(110,43,41),bx+bw/2,by+bh-23);stamp.dispose();
        text(g,"FIELD OBJECTIVE",MONO.deriveFont(12f),FADED,x,660);
        paragraph(g,"Identify the three categories before entering your first investigation.",x,686,475,22);
        text(g,"TRAINING MANUAL",MONO.deriveFont(10f),FADED,x,751);
        text(g,"02",MONO.deriveFont(13f),FADED,x+452,751);
    }

    private static void drawPreview(Graphics2D g,int chapter) {
        text(g,"CASE FILE  /  CHAPTER "+ROMAN[chapter],MONO.deriveFont(13f),FADED,174,170);
        Font heading=TITLE.deriveFont(38f);
        while(g.getFontMetrics(heading).stringWidth(TITLES[chapter])>475) heading=heading.deriveFont(heading.getSize2D()-1);
        text(g,TITLES[chapter],heading,INK,174,227);
        ornament(g,416,249,FADED,238);
        paragraph(g,LESSONS[chapter],174,289,475,23);
        int y=460;
        frame(g,174,y,475,210,FADED);
        emblem(g,258,y+102,60,FADED);
        text(g,"FIELD NOTES",MONO.deriveFont(13f),FADED,342,y+43);
        paragraph(g,chapter==8?"The last active investigator does not win automatically. A correct accusation is still required.":chapter==6?"No refutation is not proof: your own cards or eliminated opponents may account for the theory.":"Observe the evidence. Plan your next action. Never confuse a possibility with proof.",342,y+76,280,22);
        text(g,String.format("%02d",chapter*2+1),MONO.deriveFont(13f),FADED,174,751);
        text(g,"THE DETECTIVE'S HANDBOOK",MONO.deriveFont(10f),FADED,441,751);
        text(g,"INVESTIGATION DOSSIER  /  "+String.format("%03d",chapter+1),MONO.deriveFont(13f),FADED,776,170);
        text(g,"Field procedure",TITLE.deriveFont(34f),INK,776,222);
        paragraph(g,"Review the following procedure before the practical training exercise.",776,261,477,22);
        for(int i=0;i<3;i++) {
            int cy=345+i*94;
            g.setColor(new Color(98,66,42,30));g.fillRoundRect(786,cy+4,455,78,8,8);
            g.setColor(new Color(196,172,132));g.fillRoundRect(780,cy,455,78,8,8);
            frame(g,780,cy,455,78,FADED);
            g.setColor(NoirTheme.DARK_CRIMSON);g.fillOval(794,cy+19,40,40);
            center(g,"0"+(i+1),MONO.deriveFont(15f),IVORY,814,cy+44);
            paragraph(g,STEPS[chapter][i],852,cy+32,365,20);
        }
        text(g,"FIELD TRAINING / READING EDITION",MONO.deriveFont(10f),FADED,780,661);
        text(g,"TRAINING MANUAL",MONO.deriveFont(10f),FADED,776,751);
        text(g,String.format("%02d",chapter*2+2),MONO.deriveFont(13f),FADED,1228,751);
    }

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
    private static double ease(double x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}

    private static void paragraph(Graphics2D g,String value,int x,int y,int width,int leading) {
        g.setFont(BODY.deriveFont(17f));g.setColor(INK);FontMetrics fm=g.getFontMetrics();String line="";
        for(String word:value.split(" ")) {String next=line.isEmpty()?word:line+" "+word;if(fm.stringWidth(next)>width&&!line.isEmpty()){g.drawString(line,x,y);y+=leading;line=word;}else line=next;}
        if(!line.isEmpty())g.drawString(line,x,y);
    }
    private static void text(Graphics2D g,String s,Font font,Color color,int x,int y){g.setFont(font);g.setColor(color);g.drawString(s,x,y);}
    private static void center(Graphics2D g,String s,Font font,Color color,int x,int y){g.setFont(font);g.setColor(color);g.drawString(s,x-g.getFontMetrics().stringWidth(s)/2,y);}
    private static void line(Graphics2D g,int x,int y,int x2,int y2,Color color){g.setColor(color);g.setStroke(new BasicStroke(1));g.drawLine(x,y,x2,y2);}
    private static void frame(Graphics2D g,int x,int y,int w,int h,Color color){g.setColor(color);g.setStroke(new BasicStroke(1));g.drawRoundRect(x,y,w,h,7,7);for(int dx:new int[]{0,w})for(int dy:new int[]{0,h}){int sx=dx==0?1:-1,sy=dy==0?1:-1;g.drawLine(x+dx+sx*5,y+dy+sy*17,x+dx+sx*5,y+dy+sy*5);g.drawLine(x+dx+sx*5,y+dy+sy*5,x+dx+sx*17,y+dy+sy*5);}}
    private static void ornament(Graphics2D g,int x,int y,Color color,int half){line(g,x-half,y,x-9,y,color);line(g,x+9,y,x+half,y,color);Path2D d=new Path2D.Double();d.moveTo(x-5,y);d.lineTo(x,y-5);d.lineTo(x+5,y);d.lineTo(x,y+5);d.closePath();g.draw(d);}
    private static void emblem(Graphics2D g,int x,int y,int r,Color color){g.setColor(color);g.setStroke(new BasicStroke(1.2f));for(double f:new double[]{1,.85,.66}){double a=r*f;g.draw(new Ellipse2D.Double(x-a,y-a,2*a,2*a));}for(int i=0;i<48;i++){double a=i*Math.PI/24;double q=i%4==0?.86:.94;g.draw(new Line2D.Double(x+r*q*Math.cos(a),y+r*q*Math.sin(a),x+r*Math.cos(a),y+r*Math.sin(a)));}Path2D d=new Path2D.Double();d.moveTo(x,y-r*.61);d.lineTo(x+r*.61,y);d.lineTo(x,y+r*.61);d.lineTo(x-r*.61,y);d.closePath();g.draw(d);double a=r*.23;g.draw(new Ellipse2D.Double(x-a,y-a,2*a,2*a));g.draw(new Line2D.Double(x+a*.7,y+a*.7,x+r*.46,y+r*.46));}
    private static void symbol(Graphics2D g,int type,int x,int y,Color color){g.setColor(color);g.setStroke(new BasicStroke(2,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));if(type==0){g.drawOval(x-14,y-28,28,28);g.draw(new Arc2D.Double(x-28,y+1,56,45,0,180,Arc2D.OPEN));line(g,x-28,y+23,x+28,y+23,color);}else if(type==1){g.rotate(-.55,x,y);g.drawRoundRect(x-9,y-29,18,43,5,5);g.drawRoundRect(x-5,y+14,10,15,3,3);g.rotate(.55,x,y);}else{g.drawRect(x-24,y-25,48,50);g.drawRect(x-13,y-17,26,42);g.fillOval(x+6,y+4,3,3);}}
}
