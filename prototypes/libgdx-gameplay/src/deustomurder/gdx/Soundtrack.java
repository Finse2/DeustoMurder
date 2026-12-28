package deustomurder.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Disposable;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** The game's own sounds. Live it plays them; when recording it writes a cue list to be mixed afterwards. */
final class Soundtrack implements Disposable {
    private final String folder;
    private final boolean live;
    private final StringBuilder cues = new StringBuilder();
    private final Map<String, Sound> sounds = new HashMap<>();
    private Music music;
    private String musicName = "";
    private double clock;

    Soundtrack(String resources, boolean live) {
        this.folder = resources + "/audio/";
        this.live = live;
    }

    void tick(float dt) {
        clock += dt;
    }

    void effect(String name, float volume) {
        cue("effects/" + name + ".wav", volume, false);
        if (!live) return;
        Sound s = sounds.computeIfAbsent(name, this::load);
        if (s != null) s.play(volume);
    }

    void music(String name, float volume) {
        if (name.equals(musicName)) return;
        musicName = name;
        cue("music/" + name + ".wav", volume, true);
        if (!live) return;
        if (music != null) music.dispose();
        music = null;
        FileHandle file = Gdx.files.absolute(folder + "music/" + name + ".wav");
        if (!file.exists()) return;
        try {
            music = Gdx.audio.newMusic(file);
            music.setLooping(!name.equals("victory"));
            music.setVolume(volume);
            music.play();
        } catch (RuntimeException e) {
            Gdx.app.error("audio", "No se puede reproducir " + file, e);
        }
    }

    private Sound load(String name) {
        FileHandle file = Gdx.files.absolute(folder + "effects/" + name + ".wav");
        if (!file.exists()) return null;
        try {
            return Gdx.audio.newSound(file);
        } catch (RuntimeException e) {
            Gdx.app.error("audio", "Formato no admitido: " + file.name());
            return null;
        }
    }

    private void cue(String path, float volume, boolean isMusic) {
        if (!live) cues.append(String.format(Locale.ROOT, "%.4f\t%s\t%.2f\t%s%n", clock, path, volume, isMusic ? "music" : "effect"));
    }

    void writeCues(FileHandle target) {
        target.writeString(cues + String.format(Locale.ROOT, "%.4f\tend\t0\tend%n", clock), false, "UTF-8");
    }

    @Override
    public void dispose() {
        sounds.values().forEach(s -> {
            if (s != null) s.dispose();
        });
        if (music != null) music.dispose();
    }
}
