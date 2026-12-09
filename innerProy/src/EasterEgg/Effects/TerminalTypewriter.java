
package EasterEgg.Effects;

import ui.SoundEffect;

import javax.swing.*;
import java.util.Objects;

/**
 * Represents the terminal typewriter.
 * Implements <code>AutoCloseable</code>.
 */
public final class TerminalTypewriter
        implements AutoCloseable {

    /** Terminal stored as <code>JTextArea</code>. */
    private final JTextArea terminal;

    /** Timer stored as <code>Timer</code>. */
    private final Timer timer;

    /** Text stored as <code>String</code>. */
    private String text = "";

    /** Index stored as <code>int</code>. */
    private int index;
    /** Character delay stored as <code>int</code>. */
    private int characterDelay;

    /** Typing stored as <code>boolean</code>. */
    private boolean typing;

    /** On finished stored as <code>Runnable</code>. */
    private Runnable onFinished = () -> {};

    /**
     * Creates a new <code>TerminalTypewriter</code>.
     *
     * @param terminal terminal (<code>JTextArea</code>)
     */
    public TerminalTypewriter(JTextArea terminal) {

        this.terminal = Objects.requireNonNull(terminal);

        timer = new Timer(35, event -> typeNext());

        timer.setRepeats(false);
        timer.setCoalesce(true);
    }

    /**
     * Performs the type operation.
     *
     * @param text text (<code>String</code>)
     * @param delay delay (<code>int</code>)
     * @param onFinished on finished (<code>Runnable</code>)
     */
    public void type(
            String text,
            int delay,
            Runnable onFinished
    ) {

        stop();

        this.text = Objects.requireNonNull(text);

        this.characterDelay = Math.max(1, delay);

        this.onFinished = onFinished != null
                ? onFinished
                : () -> {};

        index = 0;
        typing = true;

        timer.setInitialDelay(0);
        timer.restart();
    }

    /**
     * Performs the type next operation.
     */
    private void typeNext() {

        if (!typing) {
            return;
        }

        if (index >= text.length()) {

            finish();

            return;
        }

        char character = text.charAt(index++);

        terminal.append(String.valueOf(character));

        terminal.setCaretPosition(
                terminal.getDocument().getLength()
        );

        int delay = characterDelay;

        if (character == '\n') {

            // Pause between lines.

            delay = 120;

        } else if (character == '.'
                || character == ':') {

            delay += 20;
        }

        if (!Character.isWhitespace(character)) {

            SoundEffect.playTyping();
        }

        timer.setInitialDelay(delay);
        timer.restart();
    }

    /**
     * Finishes the value or state handled by this method.
     */
    private void finish() {

        timer.stop();

        typing = false;

        Runnable callback = onFinished;

        onFinished = () -> {};

        callback.run();
    }

    /**
     * Performs the skip operation.
     */
    public void skip() {

        if (!typing) {
            return;
        }

        terminal.append(text.substring(index));

        terminal.setCaretPosition(
                terminal.getDocument().getLength()
        );

        index = text.length();

        finish();
    }

    /**
     * Reports whether typing applies.
     * Reads <code>typing</code>.
     *
     * @return whether typing applies
     */
    public boolean isTyping() {

        return typing;
    }

    /**
     * Stops the value or state handled by this method.
     */
    public void stop() {

        timer.stop();

        typing = false;

        onFinished = () -> {};
    }

    /**
     * Closes the resources managed by this object.
     * Delegates to <code>stop</code>.
     */
    @Override
    public void close() {

        stop();
    }
}
