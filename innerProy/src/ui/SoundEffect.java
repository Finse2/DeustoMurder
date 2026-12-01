
package ui;

import ui.audio.AudioManager;
import java.util.concurrent.ThreadLocalRandom;

public final class SoundEffect {

    private static final AudioManager AUDIO = AudioManager.getInstance();
    private static final String EFFECTS_PATH = "effects/";
    private static final String[] DICE_SOUNDS = {
            "dice_01.wav",
            "dice_02.wav",
            "dice_03.wav"
    };

    private static final String DICE_SHAKE =
            "dice_shake.wav";

    private static int lastDiceSound = -1;

    private SoundEffect() {
    }

    // INTERFACE SOUNDS

    public static void playHover() {
        play("hover.wav", 180);
    }

    public static void playClick() {
        play("click.wav", 80);
    }

    public static void playScroll() {
        play("scroll.wav", 250);
    }

    public static void playOpenDialog() {
        play("open_dialog.wav", 250);
    }

    public static void playCloseDialog() {
        play("close_dialog.wav", 250);
    }

    public static void playError() {
        play("error.wav", 500);
    }

    public static void playSuccess() {
        play("success.wav", 500);
    }

    // GAMEPLAY SOUNDS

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

    public static void startDiceShake() {

        AUDIO.playLoop(
                EFFECTS_PATH + DICE_SHAKE
        );
    }

    public static void stopDiceShake() {

        AUDIO.stopLoop(
                EFFECTS_PATH + DICE_SHAKE
        );
    }

    public static void playMovement() {
        play("movement.wav", 100);
    }

    public static void playRoomEntrance() {
        play("door.wav", 500);
    }

    public static void playTurnStart() {
        play("turn.wav", 1000);
    }

    public static void playAccusation() {
        play("accusation.wav", 1000);
    }

    public static void playEvidence() {
        play("evidence.wav", 500);
    }

    public static void playVictory() {
        play("victory.wav", 2000);
    }

    public static void playDefeat() {
        play("defeat.wav", 2000);
    }

    // COMMUNICATION SOUNDS

    public static void playNotification() {
        play("notification.wav", 500);
    }

    public static void playPrivateMessage() {
        play("private_message.wav", 500);
    }

    public static void playPlayerJoined() {
        play("player_joined.wav", 500);
    }

    public static void playPlayerDisconnected() {
        play("player_disconnected.wav", 1000);
    }

    // AUDIO SETTINGS

    public static void setVolume(int volume) {
        AUDIO.setSoundVolume(volume);
    }

    public static int getVolume() {
        return AUDIO.getSoundVolume();
    }

    public static void setMuted(boolean muted) {
        AUDIO.setMuted(muted);
    }

    public static boolean isMuted() {
        return AUDIO.isMuted();
    }

    public static void stopAll() {
        AUDIO.stopAll();
    }

    // INTERNAL PLAYBACK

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
    public static void playTyping() {
        play("typing.wav", 25);
    }
}
