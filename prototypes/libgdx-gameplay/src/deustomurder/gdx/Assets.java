package deustomurder.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator.FreeTypeFontParameter;
import com.badlogic.gdx.utils.Disposable;
import deustomurder.gdx.Cards.Card;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fonts and textures. Card art comes from the game's own innerProy/ressources;
 * fonts are read from the system, so nothing is bundled. Every asset has a fallback.
 */
final class Assets implements Disposable {
    private static final String[] SERIF = {"C:/Windows/Fonts/georgia.ttf", "/System/Library/Fonts/Supplemental/Georgia.ttf",
            "/usr/share/fonts/truetype/dejavu/DejaVuSerif.ttf"};
    private static final String[] SERIF_BOLD = {"C:/Windows/Fonts/georgiab.ttf", "/System/Library/Fonts/Supplemental/Georgia Bold.ttf",
            "/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf"};
    private static final String[] MONO = {"C:/Windows/Fonts/consola.ttf", "/System/Library/Fonts/Menlo.ttc",
            "/usr/share/fonts/truetype/dejavu/DejaVuSansMono.ttf"};
    private static final String EXTRA_CHARS = "—·¿¡’“”…";

    final BitmapFont title, lead, body, small, mono, stamp, huge;
    final Map<Card, Texture> art = new HashMap<>();
    private final List<Disposable> owned = new ArrayList<>();

    private final float density;

    /** Fonts are rasterised at density pixels per canvas unit, so text stays sharp at any resolution. */
    Assets(String resources, float density) {
        this.density = density;
        title = font(SERIF_BOLD, 30);
        lead = font(SERIF, 23);
        body = font(SERIF, 18);
        small = font(SERIF, 15);
        mono = font(MONO, 13);
        stamp = font(SERIF_BOLD, 44);
        huge = font(SERIF_BOLD, 64);
        for (Card card : Cards.ALL) {
            Texture t = texture(resources + "/" + card.art());
            if (t != null) art.put(card, t);
        }
    }

    private BitmapFont font(String[] candidates, int size) {
        for (String path : candidates) {
            FileHandle file = Gdx.files.absolute(path);
            if (!file.exists() || path.endsWith(".ttc")) continue;
            FreeTypeFontGenerator generator = new FreeTypeFontGenerator(file);
            try {
                FreeTypeFontParameter p = new FreeTypeFontParameter();
                p.size = Math.round(size * density);
                p.characters = FreeTypeFontGenerator.DEFAULT_CHARS + EXTRA_CHARS;
                p.minFilter = Texture.TextureFilter.Linear;
                p.magFilter = Texture.TextureFilter.Linear;
                BitmapFont font = keep(generator.generateFont(p));
                font.getData().setScale(size / (float) p.size);
                font.setUseIntegerPositions(false);
                return font;
            } finally {
                generator.dispose();
            }
        }
        BitmapFont fallback = keep(new BitmapFont());
        fallback.getData().setScale(size / 15f);
        return fallback;
    }

    private Texture texture(String path) {
        FileHandle file = Gdx.files.absolute(path);
        if (!file.exists()) return null;
        Texture t = keep(new Texture(file, true));
        t.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
        return t;
    }

    private <T extends Disposable> T keep(T resource) {
        owned.add(resource);
        return resource;
    }

    @Override
    public void dispose() {
        owned.forEach(Disposable::dispose);
    }
}
