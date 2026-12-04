package ui.tutorial;

import ui.noir.NoirTheme;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.Objects;

public final class TutorialBookPanel extends JPanel {
    private final TutorialBookRenderer renderer;
    private final Runnable onClose;
    private boolean opened;
    private final JButton toggle = button("OPEN HANDBOOK"), close = button("CLOSE  ×");

    public TutorialBookPanel(TutorialBookRenderer renderer, Runnable onClose) {
        this.renderer = Objects.requireNonNull(renderer);
        this.onClose = Objects.requireNonNull(onClose);
        setLayout(null);
        setOpaque(true);
        setBackground(NoirTheme.BACKGROUND);
        setDoubleBuffered(true);
        setPreferredSize(new Dimension(1152,720));
        add(toggle); add(close);
        toggle.addActionListener(e -> setOpened(!opened));
        close.addActionListener(e -> onClose.run());
        bind("ESCAPE", "close", onClose);
        bind("ENTER", "toggle", () -> setOpened(!opened));
        bind("RIGHT", "open", () -> setOpened(true));
        bind("LEFT", "cover", () -> setOpened(false));
        getAccessibleContext().setAccessibleName("The Detective's Handbook");
        setToolTipText("Enter: open or close cover. Escape: exit handbook.");
    }

    public boolean isOpened() { return opened; }
    public void setOpened(boolean value) {
        if (!SwingUtilities.isEventDispatchThread()) { SwingUtilities.invokeLater(() -> setOpened(value)); return; }
        if(opened==value)return;
        opened=value;toggle.setText(value?"VIEW COVER":"OPEN HANDBOOK");repaint();
    }
    private void bind(String key,String name,Runnable action){getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key),name);getActionMap().put(name,new AbstractAction(){@Override public void actionPerformed(ActionEvent e){action.run();}});}
    private double scale(){return Math.min(getWidth()/(double)TutorialBookRenderer.WIDTH,getHeight()/(double)TutorialBookRenderer.HEIGHT);}
    @Override public void doLayout(){double s=scale();int ox=(int)((getWidth()-TutorialBookRenderer.WIDTH*s)/2),oy=(int)((getHeight()-TutorialBookRenderer.HEIGHT*s)/2);int h=Math.max(26,(int)(34*s));int w=Math.max(124,(int)(198*s));toggle.setBounds(ox+(int)(720*s)-w/2,oy+(int)(815*s),w,h);int cw=Math.max(86,(int)(118*s));close.setBounds(ox+(int)(1388*s)-cw,oy+(int)(27*s),cw,h);}
    @Override protected void paintComponent(Graphics graphics){super.paintComponent(graphics);double s=scale();if(s<=0)return;Graphics2D g=(Graphics2D)graphics.create();try{g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);g.translate((getWidth()-TutorialBookRenderer.WIDTH*s)/2,(getHeight()-TutorialBookRenderer.HEIGHT*s)/2);g.scale(s,s);renderer.paint(g,opened);}finally{g.dispose();}}
    private static JButton button(String label){JButton b=new JButton(label){@Override protected void paintComponent(Graphics graphics){Graphics2D g=(Graphics2D)graphics.create();try{g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);boolean hot=getModel().isRollover()||getModel().isPressed();int w=getWidth(),h=getHeight();Path2D p=new Path2D.Double();p.moveTo(7,1);p.lineTo(w-7,1);p.lineTo(w-1,7);p.lineTo(w-1,h-7);p.lineTo(w-7,h-1);p.lineTo(7,h-1);p.lineTo(1,h-7);p.lineTo(1,7);p.closePath();g.setPaint(new GradientPaint(0,0,hot?NoirTheme.DARK_CRIMSON:NoirTheme.SURFACE,0,h,NoirTheme.BACKGROUND));g.fill(p);g.setColor(hot||hasFocus()?NoirTheme.GOLD:NoirTheme.BORDER);g.draw(p);g.setFont(getFont());g.setColor(NoirTheme.TEXT);FontMetrics fm=g.getFontMetrics();g.drawString(getText(),(w-fm.stringWidth(getText()))/2,(h-fm.getHeight())/2+fm.getAscent());}finally{g.dispose();}}};b.setFont((NoirTheme.TITLE_FONT.getFamily().equals(Font.DIALOG)?new Font(Font.SERIF,Font.BOLD,18):NoirTheme.TITLE_FONT).deriveFont(12f));b.setContentAreaFilled(false);b.setBorderPainted(false);b.setFocusPainted(false);b.setOpaque(false);b.setRolloverEnabled(true);b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));return b;}
}
