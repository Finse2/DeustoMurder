// En esta clase ha colaborado ChatGPT.
package ui.match.inGameScreen;

import model.Card;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.List;
import java.util.Objects;

/**
 * Attaches the shared stack to the current game window, never to a separate
 * dialog. The animation begins at the actual evidence-deck button.
 */
final class EvidenceStackOverlay {
    private final JLayeredPane layer;
    private final EvidenceDeckButton button;
    private final EvidenceStackPanel panel;
    private final ComponentAdapter resizeListener;
    private final Runnable onClosed;
    private boolean closed;

    EvidenceStackOverlay(JLayeredPane layer, EvidenceDeckButton button,
                         List<Card> publicClues, boolean motion, Runnable onClosed) {
        this.layer = Objects.requireNonNull(layer);
        this.button = Objects.requireNonNull(button);
        this.onClosed = Objects.requireNonNull(onClosed);
        this.panel = new EvidenceStackPanel(
                EvidenceStackPanel.publicFaces(publicClues), motion, true,
                this::anchor, this::close);
        this.resizeListener = new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent event) {
                if (!closed) resize();
            }
        };
    }

    /** The deck artwork is centered at x=65 in the 155x44 button canvas. */
    private Rectangle anchor() {
        double scale = Math.min(button.getWidth()/155.0, button.getHeight()/44.0);
        int x = (int)Math.round((button.getWidth()-155*scale)/2+65*scale);
        int y = button.getHeight()/2;
        Point center = SwingUtilities.convertPoint(button, x, y, panel);
        int width = Math.max(12,(int)Math.round(24*scale));
        int height = Math.max(17,(int)Math.round(33*scale));
        return new Rectangle(center.x-width/2,center.y-height/2,width,height);
    }

    void open() {
        if (closed) return;
        resize();
        layer.add(panel, JLayeredPane.MODAL_LAYER, 0);
        layer.addComponentListener(resizeListener);
        button.setSelected(true);
        panel.setVisible(true);
        panel.setExpanded(true);
        panel.requestFocusInWindow();
        layer.revalidate();
        layer.repaint();
    }

    private void resize() {
        panel.setBounds(0,0,layer.getWidth(),layer.getHeight());
        panel.repaint();
    }

    void toggle() {
        if (!closed) panel.toggle();
    }

    /** Detaches immediately on a new set of clues, turn transition, or game exit. */
    void close() {
        if (closed) return;
        closed = true;
        panel.release();
        layer.removeComponentListener(resizeListener);
        layer.remove(panel);
        button.setSelected(false);
        layer.revalidate();
        layer.repaint();
        if (button.isShowing()) button.requestFocusInWindow();
        onClosed.run();
    }
}
