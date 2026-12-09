
package ui;

import ui.audio.AudioManager;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Represents the sound effect.
 */
public final class SoundEffect {

    /** Audio stored as <code>AudioManager</code>. */
    private static final AudioManager AUDIO = AudioManager.getInstance();
    /** Effects path stored as <code>String</code>. */
    private static final String EFFECTS_PATH = "effects/";
    /** Dice sounds stored as <code>String[]</code>. */
    private static final String[] DICE_SOUNDS = {
            "dice_01.wav",
            "dice_02.wav",
            "dice_03.wav"
    };

    /** Dice shake stored as <code>String</code>. */
    private static final String DICE_SHAKE =
            "dice_shake.wav";

    /** Last dice sound stored as <code>int</code>. */
    private static int lastDiceSound = -1;

    /**
     * Creates a new <code>SoundEffect</code>.
     */
    private SoundEffect() {
    }

    // INTERFACE SOUNDS

    /**
     * Performs the play hover operation.
     * Delegates to <code>play</code>.
     */
    public static void playHover() {
        play("hover.wav", 180);
    }

    /**
     * Performs the play click operation.
     * Delegates to <code>play</code>.
     */
    public static void playClick() {
        play("click.wav", 80);
    }

    /**
     * Performs the play scroll operation.
     * Delegates to <code>play</code>.
     */
    public static void playScroll() {
        play("scroll.wav", 250);
    }

    /**
     * Performs the play open dialog operation.
     * Delegates to <code>play</code>.
     */
    public static void playOpenDialog() {
        play("open_dialog.wav", 250);
    }

    /**
     * Performs the play close dialog operation.
     * Delegates to <code>play</code>.
     */
    public static void playCloseDialog() {
        play("close_dialog.wav", 250);
    }

    /**
     * Performs the play error operation.
     * Delegates to <code>play</code>.
     */
    public static void playError() {
        play("error.wav", 500);
    }

    /**
     * Performs the play success operation.
     * Delegates to <code>play</code>.
     */
    public static void playSuccess() {
        play("success.wav", 500);
    }

    // GAMEPLAY SOUNDS

    /**
     * Performs the play dice operation.
     * Execution is synchronized on the method's monitor.
     */
    public static synchronized void playDice() {

        int variation;

        do {

            variation = ThreadLocalRandom
                    .current()
                    .nextInt(DICE_SOUNDS.length);

        } while (variation == lastDiceSound);

        lastDiceSound = variation;

        play(DICE_SOUNDS[variation], 500);
    }

    /**
     * Starts the dice shake.
     * Delegates to <code>AUDIO.playLoop</code>.
     */
    public static void startDiceShake() {

        AUDIO.playLoop(
                EFFECTS_PATH + DICE_SHAKE
        );
    }

    /**
     * Stops the dice shake.
     * Delegates to <code>AUDIO.stopLoop</code>.
     */
    public static void stopDiceShake() {

        AUDIO.stopLoop(
                EFFECTS_PATH + DICE_SHAKE
        );
    }

    /**
     * Performs the play movement operation.
     * Delegates to <code>play</code>.
     */
    public static void playMovement() {
        play("movement.wav", 100);
    }

    /**
     * Performs the play room entrance operation.
     * Delegates to <code>play</code>.
     */
    public static void playRoomEntrance() {
        play("door.wav", 500);
    }

    /**
     * Performs the play turn start operation.
     * Delegates to <code>play</code>.
     */
    public static void playTurnStart() {
        play("turn.wav", 1000);
    }

    /**
     * Performs the play accusation operation.
     * Delegates to <code>play</code>.
     */
    public static void playAccusation() {
        play("accusation.wav", 1000);
    }

    /**
     * Performs the play evidence operation.
     * Delegates to <code>play</code>.
     */
    public static void playEvidence() {
        play("evidence.wav", 500);
    }

    /**
     * Performs the play victory operation.
     * Delegates to <code>play</code>.
     */
    public static void playVictory() {
        play("victory.wav", 2000);
    }

    /**
     * Performs the play defeat operation.
     * Delegates to <code>play</code>.
     */
    public static void playDefeat() {
        play("defeat.wav", 2000);
    }

    // COMMUNICATION SOUNDS

    /**
     * Performs the play notification operation.
     * Delegates to <code>play</code>.
     */
    public static void playNotification() {
        play("notification.wav", 500);
    }

    /**
     * Performs the play private message operation.
     * Delegates to <code>play</code>.
     */
    public static void playPrivateMessage() {
        play("private_message.wav", 500);
    }

    /**
     * Performs the play player joined operation.
     * Delegates to <code>play</code>.
     */
    public static void playPlayerJoined() {
        play("player_joined.wav", 500);
    }

    /**
     * Performs the play player disconnected operation.
     * Delegates to <code>play</code>.
     */
    public static void playPlayerDisconnected() {
        play("player_disconnected.wav", 1000);
    }

    // AUDIO SETTINGS

    /**
     * Sets the volume.
     * Delegates to <code>AUDIO.setSoundVolume</code>.
     *
     * @param volume volume (<code>int</code>)
     */
    public static void setVolume(int volume) {
        AUDIO.setSoundVolume(volume);
    }

    /**
     * Returns the volume.
     * Delegates to <code>AUDIO.getSoundVolume</code>.
     *
     * @return the volume
     */
    public static int getVolume() {
        return AUDIO.getSoundVolume();
    }

    /**
     * Sets the muted.
     * Delegates to <code>AUDIO.setMuted</code>.
     *
     * @param muted muted (<code>boolean</code>)
     */
    public static void setMuted(boolean muted) {
        AUDIO.setMuted(muted);
    }

    /**
     * Reports whether muted applies.
     * Delegates to <code>AUDIO.isMuted</code>.
     *
     * @return whether muted applies
     */
    public static boolean isMuted() {
        return AUDIO.isMuted();
    }

    /**
     * Stops the all.
     * Delegates to <code>AUDIO.stopAll</code>.
     */
    public static void stopAll() {
        AUDIO.stopAll();
    }

    // INTERNAL PLAYBACK

    /**
     * Performs the play operation.
     * Delegates to <code>AUDIO.play</code>.
     *
     * @param fileName file name (<code>String</code>)
     * @param cooldown cooldown (<code>long</code>)
     */
    private static void play(
            String fileName,
            long cooldown
    ) {

        AUDIO.play(
                EFFECTS_PATH + fileName,
                cooldown
        );
    }

    // TYPING SOUND
    /**
     * Performs the play typing operation.
     * Delegates to <code>play</code>.
     */
    public static void playTyping() {
        play("typing.wav", 25);
    }
}
