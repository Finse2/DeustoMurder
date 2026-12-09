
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

/**
 * Represents the easter egg manager.
 * Implements <code>AutoCloseable</code>.
 */
public final class EasterEggManager
        implements AutoCloseable {

    /** Owner stored as <code>Window</code>. */
    private final Window owner;

    /** Enabled stored as <code>BooleanSupplier</code>. */
    private final BooleanSupplier enabled;

    /** Triggers stored as <code>List&lt;KeySequenceTrigger&gt;</code>. */
    private final List<KeySequenceTrigger> triggers =
            new ArrayList<>();

    /** Pressed keys stored as <code>Set&lt;Integer&gt;</code>. */
    private final Set<Integer> pressedKeys =
            new HashSet<>();

    /** Dispatcher stored as <code>KeyEventDispatcher</code>. */
    private final KeyEventDispatcher dispatcher =
            this::dispatch;

    /** Installed stored as <code>boolean</code>. */
    private boolean installed;

    /**
     * Creates a new <code>EasterEggManager</code>.
     *
     * @param owner owner (<code>Window</code>)
     * @param enabled enabled (<code>BooleanSupplier</code>)
     */
    public EasterEggManager(
            Window owner,
            BooleanSupplier enabled
    ) {

        this.owner = Objects.requireNonNull(owner);
        this.enabled = Objects.requireNonNull(enabled);
    }

    /**
     * Registers the value or state handled by this method.
     * Delegates to <code>triggers.add</code>.
     *
     * @param trigger trigger (<code>KeySequenceTrigger</code>)
     */
    public void register(
            KeySequenceTrigger trigger
    ) {

        triggers.add(
                Objects.requireNonNull(trigger)
        );
    }

    /**
     * Performs the install operation.
     */
    public void install() {

        if (installed) {
            return;
        }

        KeyboardFocusManager
                .getCurrentKeyboardFocusManager()
                .addKeyEventDispatcher(dispatcher);

        installed = true;
    }

    /**
     * Dispatches the value or state handled by this method.
     *
     * @param event event (<code>KeyEvent</code>)
     * @return the result of the check
     */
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

    /**
     * Resets the value or state handled by this method.
     */
    public void reset() {

        pressedKeys.clear();

        for (KeySequenceTrigger trigger : triggers) {
            trigger.reset();
        }
    }

    /**
     * Closes the resources managed by this object.
     */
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
