package ui.match.inGameScreen;

import javax.swing.*;
import java.awt.*;

/** Opens the envelope, then fans out existing result-card components. */
final class SolutionRevealPanel extends JPanel {
    private int elapsed;
    private final JComponent[] cards;
    SolutionRevealPanel(JComponent... cards) {
        super(null);this.cards=cards.clone();setOpaque(false);
        setAlignmentX(Component.CENTER_ALIGNMENT);
        setPreferredSize(new Dimension(900,400));setMaximumSize(new Dimension(900,400));
        for(JComponent card:cards){add(card);card.setVisible(false);}
    }
    void setElapsed(int ms){elapsed=ms;doLayout();repaint();}
    private static double ease(double f){f=Math.max(0,Math.min(1,f));return f*f*(3-2*f);}
    @Override public void doLayout(){
        int gap=17,w=Math.max(1,(getWidth()-2*gap)/3),h=getHeight();
        for(int i=0;i<cards.length;i++){
            double p=ease((elapsed-750-i*120)/700.0);
            int end=i*(w+gap),start=(getWidth()-w)/2;
            cards[i].setBounds((int)Math.round(start+(end-start)*p),(int)Math.round((1-p)*h*.30),w,h);
            cards[i].setVisible(elapsed>=750+i*120);
        }
    }
    @Override protected void paintChildren(Graphics graphics){
        super.paintChildren(graphics);
        double alpha=1-ease((elapsed-1050)/650.0);
        if(alpha>0){
            double w=Math.min(290,getWidth()*.48),h=w*.64;
            double opening=ease((elapsed-350)/450.0);
            TableEnvelope.draw((Graphics2D)graphics,(getWidth()-w)/2,(getHeight()-h)/2+15,w,h,opening,alpha);
        }
    }
}
