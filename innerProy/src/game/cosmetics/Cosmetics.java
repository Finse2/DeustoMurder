package game.cosmetics;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.UUID;
import java.util.prefs.Preferences;

/** Local, presentation-only rewards. Achievement verification occurs outside paint paths. */
public final class Cosmetics {
    public enum Slot { CARD_BACK, ENVELOPE_SEAL }
    public enum Skin {
        CLASSIC("Classic", 0, 0x662D3D, 0x261722, 0xD3B073, "DM"),
        BRONZE("Bronze Detective", 1, 0x865337, 0x302018, 0xF0BD85, "B"),
        GOLD("Golden Investigator", 2, 0x80601B, 0x302408, 0xFFE0A0, "G"),
        DIAMOND("Diamond Detective", 3, 0x285777, 0x101F36, 0xBCEAFF, "D"),
        CHAMP("Champion", 4, 0x54376C, 0x1C122A, 0xE2B8FF, "C");
        public final String title;
        public final int rank;
        public final Color light, dark, accent;
        public final String mark;
        private final BufferedImage image;
        Skin(String title, int rank, int light, int dark, int accent, String mark) {
            this.title=title; this.rank=rank; this.light=new Color(light);
            this.dark=new Color(dark); this.accent=new Color(accent); this.mark=mark;
            image=render(this);
        }
        public BufferedImage artwork() { return image; }
        @Override public String toString(){return title;}
    }
    private static final Preferences ROOT=Preferences.userNodeForPackage(Cosmetics.class);
    private static UUID profile;
    private static int rank;
    private static volatile Skin card=Skin.CLASSIC, seal=Skin.CLASSIC;
    private Cosmetics() {}
    private static Preferences prefs(){return ROOT.node(profile.toString());}
    public static synchronized void activate(UUID id){
        profile=id; rank=0; card=seal=Skin.CLASSIC;
        if(id==null)return;
        rank=Math.max(0,Math.min(4,prefs().getInt("verifiedRank",0)));
        card=read("CARD_BACK");seal=read("ENVELOPE_SEAL");
    }
    private static Skin read(String key){
        try {Skin s=Skin.valueOf(prefs().get(key,"CLASSIC"));return s.rank<=rank?s:Skin.CLASSIC;}
        catch(IllegalArgumentException ex){return Skin.CLASSIC;}
    }
    /** Only pass rank returned by the existing achievement manager. */
    public static synchronized void verified(UUID id,int value){
        if(id==null||!id.equals(profile))return;
        rank=Math.max(0,Math.min(4,value));prefs().putInt("verifiedRank",rank);
        if(card.rank>rank){card=Skin.CLASSIC;prefs().put("CARD_BACK",card.name());}
        if(seal.rank>rank){seal=Skin.CLASSIC;prefs().put("ENVELOPE_SEAL",seal.name());}
    }
    public static synchronized boolean unlocked(Skin skin){return skin!=null&&skin.rank<=rank;}
    public static synchronized boolean equip(Slot slot,Skin skin){
        if(profile==null||slot==null||!unlocked(skin))return false;
        prefs().put(slot.name(),skin.name());
        if(slot==Slot.CARD_BACK)card=skin;else seal=skin;
        return true;
    }
    public static Skin cardBack(){return card;}
    public static Skin envelopeSeal(){return seal;}
    public static Skin selected(Slot slot){return slot==Slot.CARD_BACK?card:seal;}
    public static boolean customBack(){return card!=Skin.CLASSIC;}
    public static BufferedImage backOr(BufferedImage original){return customBack()?card.artwork():original;}
    public static void paintBack(Graphics2D g,double x,double y,int w,int h){
        if(w<=0||h<=0)return;
        g.drawImage(card.artwork(),(int)Math.round(x),(int)Math.round(y),w,h,null);
    }
    private static BufferedImage render(Skin skin){
        int w=240,h=336; BufferedImage img=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=img.createGraphics();
        try{
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setPaint(new GradientPaint(0,0,skin.light,w,h,skin.dark));
            g.fillRoundRect(2,2,w-4,h-4,22,22);
            g.setColor(skin.accent);g.setStroke(new BasicStroke(3));g.drawRoundRect(3,3,w-7,h-7,22,22);
            g.setStroke(new BasicStroke(1.5f));g.drawRoundRect(14,14,w-29,h-29,16,16);
            Polygon diamond=new Polygon(new int[]{w/2,w-31,w/2,31},new int[]{39,h/2,h-39,h/2},4);
            g.drawPolygon(diamond);g.drawOval(62,110,116,116);g.drawOval(70,118,100,100);
            g.setFont(new Font("Georgia",Font.BOLD,43));
            center(g,skin.mark,w/2,h/2+15);
            g.setFont(new Font("SansSerif",Font.BOLD,10));center(g,"DEUSTO MURDER",w/2,h-25);
            for(int x:new int[]{27,w-27})for(int y:new int[]{27,h-27})g.fillOval(x-3,y-3,6,6);
        }finally{g.dispose();}return img;
    }
    private static void center(Graphics2D g,String s,int x,int y){g.drawString(s,x-g.getFontMetrics().stringWidth(s)/2,y);}
}
