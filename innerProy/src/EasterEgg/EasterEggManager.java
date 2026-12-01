
package EasterEgg;

import EasterEgg.Triggers.KeySequenceTrigger;

import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import java.awt.KeyboardFocusManager;
import java.awt.KeyEventDispatcher;
import java.awt.Window;
import java.awt.event.KeyEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.Objects;
import java.util.function.BooleanSupplier;

public final class EasterEggManager
        implements AutoCloseable {

    private final Window owner;

    private final BooleanSupplier enabled;

    private final List<KeySequenceTrigger> triggers =
            new ArrayList<>();

    private final Set<Integer> pressedKeys =
            new HashSet<>();

    private final KeyEventDispatcher dispatcher =
            this::dispatch;

    private boolean installed;

    public EasterEggManager(
            Window owner,
            BooleanSupplier enabled
    ) {

        this.owner = Objects.requireNonNull(owner);
        this.enabled = Objects.requireNonNull(enabled);
    }

    public void register(
            KeySequenceTrigger trigger
    ) {

        triggers.add(
                Objects.requireNonNull(trigger)
        );
    }

    public void install() {

        if (installed) {
            return;
        }

        KeyboardFocusManager
                .getCurrentKeyboardFocusManager()
                .addKeyEventDispatcher(dispatcher);

        installed = true;
    }

    private boolean dispatch(KeyEvent event) {
        if (event.getID() == KeyEvent.KEY_PRESSED) {
            System.out.println(
                    "[EASTER EGG] Key: "
                            + KeyEvent.getKeyText(event.getKeyCode())
            );
        }

        KeyboardFocusManager manager =
                KeyboardFocusManager
                        .getCurrentKeyboardFocusManager();

        if (manager.getActiveWindow() != owner
                || !owner.isShowing()
                || !enabled.getAsBoolean()
                || manager.getFocusOwner()
                instanceof JTextComponent) {

            reset();

            return false;
        }

        int keyCode = event.getKeyCode();

        if (event.getID() == KeyEvent.KEY_RELEASED) {

            pressedKeys.remove(keyCode);

            return false;
        }

        if (event.getID() != KeyEvent.KEY_PRESSED) {
            return false;
        }

        // Ignore keyboard auto-repeat.

        if (!pressedKeys.add(keyCode)) {
            return false;
        }

        if (event.isControlDown()
                || event.isAltDown()
                || event.isMetaDown()) {

            reset();

            return false;

        }

        for (KeySequenceTrigger trigger : triggers) {

            if (trigger.accept(keyCode)) {
                return true;
            }
        }


        return false;
    }

    public void reset() {

        pressedKeys.clear();

        for (KeySequenceTrigger trigger : triggers) {
            trigger.reset();
        }
    }

    @Override
    public void close() {

        if (!installed) {
            return;
        }

        KeyboardFocusManager
                .getCurrentKeyboardFocusManager()
                .removeKeyEventDispatcher(dispatcher);

        reset();

        installed = false;
    }
}
