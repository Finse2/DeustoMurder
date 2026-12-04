
package EasterEgg.Effects;

import ui.SoundEffect;

import javax.swing.*;
import java.util.Objects;

public final class TerminalTypewriter
        implements AutoCloseable {

    private final JTextArea terminal;

    private final Timer timer;

    private String text = "";

    private int index;
    private int characterDelay;

    private boolean typing;

    private Runnable onFinished = () -> {};

    public TerminalTypewriter(JTextArea terminal) {

        this.terminal = Objects.requireNonNull(terminal);

        timer = new Timer(35, event -> typeNext());

        timer.setRepeats(false);
        timer.setCoalesce(true);
    }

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

    private void finish() {

        timer.stop();

        typing = false;

        Runnable callback = onFinished;

        onFinished = () -> {};

        callback.run();
    }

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

    public boolean isTyping() {

        return typing;
    }

    public void stop() {

        timer.stop();

        typing = false;

        onFinished = () -> {};
    }

    @Override
    public void close() {

        stop();
    }
}
