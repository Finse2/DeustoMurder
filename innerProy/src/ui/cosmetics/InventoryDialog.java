package ui.cosmetics;

import app.ApplicationContext;
import game.cosmetics.Cosmetics;
import game.cosmetics.Cosmetics.Skin;
import game.cosmetics.Cosmetics.Slot;
import ui.noir.NoirDialog;
import ui.noir.NoirTheme;
import javax.swing.*;
import java.awt.*;
import java.util.UUID;

/** Achievement-backed, local cosmetic loadout. Database work stays off the EDT. */
public final class InventoryDialog extends NoirDialog {
    private final JPanel items=new JPanel(new GridLayout(0, 2, 12, 12));
    private final JLabel status=new JLabel("Loading achievement rewards...");
    private final JComboBox<Slot> slots=new JComboBox<>(Slot.values());
    private final UUID profile;
    private InventoryDialog(Window owner,UUID id){
        super(owner,"INVENTORY","Equip cosmetic rewards — no gameplay effects",Dialog.ModalityType.APPLICATION_MODAL);
        profile=id;
        JPanel body=new JPanel(new BorderLayout(12,12));body.setBackground(NoirTheme.PANEL);
        body.setBorder(BorderFactory.createEmptyBorder(15,15,15,15));
        slots.addActionListener(e->refresh());
        JPanel header=new JPanel(new BorderLayout(8,8));header.setOpaque(false);
        header.add(slots,BorderLayout.WEST);status.setForeground(NoirTheme.GOLD);header.add(status,BorderLayout.CENTER);
        body.add(header,BorderLayout.NORTH);items.setOpaque(false);
        JScrollPane scroll=new JScrollPane(items);scroll.setBorder(null);scroll.getViewport().setBackground(NoirTheme.PANEL);
        body.add(scroll,BorderLayout.CENTER);
        JButton close=new JButton("CLOSE INVENTORY");close.addActionListener(e->dispose());body.add(close,BorderLayout.SOUTH);
        setBody(body);setSize(680,650);setLocationRelativeTo(owner);refresh();
        new SwingWorker<Integer,Void>(){
            @Override protected Integer doInBackground() throws Exception {
                return ApplicationContext.getInstance().getAchievementManager().getAchievementModel(profile,"WIN_GAMES")
                    .map(a->a.getLevel().getRank()).orElse(0);
            }
            @Override protected void done(){
                try{Cosmetics.verified(profile,get());status.setText("Rewards synchronized");}
                catch(Exception e){status.setText("Achievement service unavailable; using cached rewards");}
                if(isDisplayable())refresh();
            }
        }.execute();
    }
    public static void show(Window owner){
        ApplicationContext c=ApplicationContext.getInstance();
        if(!c.isInitialized()){JOptionPane.showMessageDialog(owner,"A local profile is required.");return;}
        UUID id=c.getLocalPlayerId();Cosmetics.activate(id);new InventoryDialog(owner,id).open();
    }
    /** Initialize the saved loadout and revalidate it asynchronously. */
    public static void initialize(){
        ApplicationContext c=ApplicationContext.getInstance();if(!c.isInitialized())return;
        UUID id=c.getLocalPlayerId();Cosmetics.activate(id);
        new SwingWorker<Integer,Void>(){
            @Override protected Integer doInBackground() throws Exception{return c.getAchievementManager()
                .getAchievementModel(id,"WIN_GAMES").map(a->a.getLevel().getRank()).orElse(0);}
            @Override protected void done(){try{Cosmetics.verified(id,get());}
                catch(InterruptedException e){Thread.currentThread().interrupt();}
                catch(Exception e){System.err.println("[COSMETICS] Loadout verification failed: "+e);}}
        }.execute();
    }
    private void refresh(){
        items.removeAll();Slot slot=(Slot)slots.getSelectedItem();
        for(Skin skin:Skin.values()){
            JPanel tile=new JPanel(new BorderLayout(6,6));tile.setBackground(NoirTheme.SURFACE);
            tile.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(skin.accent),BorderFactory.createEmptyBorder(8,8,8,8)));
            JLabel name=new JLabel(skin.title,SwingConstants.CENTER);name.setForeground(NoirTheme.TEXT);tile.add(name,BorderLayout.NORTH);
            JComponent preview=new JComponent(){
                @Override protected void paintComponent(Graphics graphics){Graphics2D g=(Graphics2D)graphics.create();try{
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    if(slot==Slot.CARD_BACK){int h=Math.min(118,getHeight()-8),w=(int)(h/1.4);if(w>0)g.drawImage(skin.artwork(),(getWidth()-w)/2,(getHeight()-h)/2,w,h,null);}
                    else{int d=Math.min(70,Math.min(getWidth(),getHeight())-10);if(d<=0)return;int x=(getWidth()-d)/2,y=(getHeight()-d)/2;
                        g.setColor(skin.light);g.fillOval(x,y,d,d);g.setColor(skin.accent);g.drawOval(x+6,y+6,d-12,d-12);g.setFont(new Font("Georgia",Font.BOLD,24));g.drawString(skin.mark,(getWidth()-g.getFontMetrics().stringWidth(skin.mark))/2,getHeight()/2+8);}
                }finally{g.dispose();}}
                @Override public Dimension getPreferredSize(){return new Dimension(140,126);}
            };tile.add(preview,BorderLayout.CENTER);
            boolean unlocked=Cosmetics.unlocked(skin),equipped=Cosmetics.selected(slot)==skin;
            String req=switch(skin.rank){case 1->"Bronze";case 2->"Gold";case 3->"Diamond";case 4->"Champ";default->"Default";};
            JButton equip=new JButton(equipped?"EQUIPPED":unlocked?"EQUIP":"LOCKED — "+req);
            equip.setEnabled(unlocked&&!equipped);equip.setToolTipText("WIN_GAMES achievement: "+req);
            equip.addActionListener(e->{if(Cosmetics.equip(slot,skin)){refresh();if(getOwner()!=null)getOwner().repaint();}});
            tile.add(equip,BorderLayout.SOUTH);items.add(tile);
        }items.revalidate();items.repaint();
    }
}
