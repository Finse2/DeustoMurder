
package ui;

import ui.audio.AudioManager;

public final class SoundEffect {

    private static final AudioManager AUDIO =
            AudioManager.getInstance();

    private static final String EFFECTS_PATH = "effects/";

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

    public static void playDice() {
        play("dice.wav", 500);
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
}
