package ui.intro;


import javax.sound.sampled.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferStrategy;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.Random;
import java.util.function.Supplier;
import java.util.function.Consumer;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.LockSupport;
import java.util.logging.*;


/**
 * Represents the startup intro.
 */
public final class StartupIntro {
    /** Duration stored as <code>double</code>. */
    static final double DURATION = 12.6;
    /** Original duration stored as <code>double</code>. */
    private static final double ORIGINAL_DURATION = 8.4;
    /** Reveal ms stored as <code>int</code>. */
    private static final int REVEAL_MS = 850;
    /** W stored as <code>int</code>. */
    static final int W = 1280, H = 720;
    /** Log stored as <code>Logger</code>. */
    private static final Logger LOG = Logger.getLogger(StartupIntro.class.getName());
    /** Audio stored as <code>String</code>. */
    private static final String AUDIO = "CinematicMenu/audio/menu_intro.wav";
    /** Played stored as <code>AtomicBoolean</code>. */
    private static final AtomicBoolean PLAYED = new AtomicBoolean();
    /** Gold stored as <code>Color</code>. */
    private static final Color GOLD = new Color(202, 166, 112), IVORY = new Color(239, 222, 187);
    /** Muted stored as <code>Color</code>. */
    private static final Color MUTED = new Color(139, 113, 94);
    /** Mono stored as <code>Font</code>. */
    private static final Font MONO = new Font(Font.MONOSPACED, Font.PLAIN, 15);
    /** Serif stored as <code>Font</code>. */
    private static final Font SERIF = serif(24, Font.PLAIN);
    /** Small stored as <code>Font</code>. */
    private static final Font SMALL = serif(18, Font.PLAIN);


    /**
     * Creates a new <code>StartupIntro</code>.
     */
    private StartupIntro() {}


    /**
     * Performs the play operation.
     * Delegates to <code>playAndReveal</code>.
     *
     * @param volume volume (<code>int</code>)
     * @param onFinished on finished (<code>Runnable</code>)
     */
    public static void play(int volume, Runnable onFinished) {
        playAndReveal(volume, () -> { onFinished.run(); return null; }, e -> { throw e; });
    }


    /**
     * Performs the play and reveal operation.
     *
     * @param volume volume (<code>int</code>)
     * @param openMenu open menu (<code>Supplier&lt;? extends Window&gt;</code>)
     * @param onError on error (<code>Consumer&lt;RuntimeException&gt;</code>)
     */
    public static void playAndReveal(int volume, Supplier<? extends Window> openMenu,
                                     Consumer<RuntimeException> onError) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> playAndReveal(volume, openMenu, onError));
            return;
        }
        if (Boolean.getBoolean("deusto.intro.skip") || GraphicsEnvironment.isHeadless()
                || !PLAYED.compareAndSet(false, true)) {
            openWithoutIntro(openMenu, onError);
            return;
        }
        JFrame window = null;
        try {
            GraphicsConfiguration gc = GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .getDefaultScreenDevice().getDefaultConfiguration();
            window = new JFrame(gc);
            window.setUndecorated(true);
            window.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
            window.setBackground(Color.BLACK);
            window.getContentPane().setBackground(Color.BLACK);
            window.getRootPane().setBackground(Color.BLACK);
            window.setIgnoreRepaint(true);
            Canvas canvas = new Canvas(gc);
            canvas.setBackground(Color.BLACK);
            canvas.setIgnoreRepaint(true);
            canvas.setFocusable(true);
            window.add(canvas);
            window.setBounds(gc.getBounds());
            AtomicBoolean skip = new AtomicBoolean();
            AtomicBoolean completed = new AtomicBoolean();
            JFrame intro = window;
            Runnable finish = () -> {
                if (!completed.compareAndSet(false, true)) return;
                revealMenu(intro, openMenu, onError);
            };
            KeyAdapter keys = new KeyAdapter() {
                @Override public void keyPressed(KeyEvent e) {
                    if (e.getKeyCode() == KeyEvent.VK_ESCAPE || e.getKeyCode() == KeyEvent.VK_SPACE
                            || e.getKeyCode() == KeyEvent.VK_ENTER) skip.set(true);
                }
            };
            canvas.addKeyListener(keys);
            window.addKeyListener(keys);
            canvas.addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) { skip.set(true); }
            });
            window.addWindowListener(new WindowAdapter() {
                @Override public void windowClosing(WindowEvent e) { skip.set(true); }
            });
            window.setVisible(true);
            canvas.requestFocusInWindow();
            try { canvas.createBufferStrategy(3); }
            catch (RuntimeException ex) { canvas.createBufferStrategy(2); }
            int refresh = gc.getDevice().getDisplayMode().getRefreshRate();
            int fps = Math.max(30, Math.min(360, Integer.getInteger("deusto.intro.fps", refresh > 0 ? refresh : 60)));
            Thread renderer = new Thread(() -> run(canvas, fps, volume, skip, finish), "Deusto-Intro-Renderer");
            renderer.setDaemon(true);
            renderer.start();
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Intro unavailable; opening menu", e);
            if (window != null) window.dispose();
            openWithoutIntro(openMenu, onError);
        }
    }


    /**
     * Opens the without intro.
     *
     * @param openMenu open menu (<code>Supplier&lt;? extends Window&gt;</code>)
     * @param onError on error (<code>Consumer&lt;RuntimeException&gt;</code>)
     */
    private static void openWithoutIntro(Supplier<? extends Window> openMenu, Consumer<RuntimeException> onError) {
        try { openMenu.get(); } catch (RuntimeException e) { onError.accept(e); }
    }


    /**
     * Performs the reveal menu operation.
     *
     * @param cover cover (<code>JFrame</code>)
     * @param openMenu open menu (<code>Supplier&lt;? extends Window&gt;</code>)
     * @param onError on error (<code>Consumer&lt;RuntimeException&gt;</code>)
     */
    private static void revealMenu(JFrame cover, Supplier<? extends Window> openMenu,
                                   Consumer<RuntimeException> onError) {
        // The intro is black now. Keep it covering the desktop while the menu is constructed.
        try { cover.setAlwaysOnTop(true); } catch (SecurityException ignored) {}
        Window menu;
        try {
            menu = openMenu.get();
            if (menu == null || !menu.isDisplayable()) { cover.dispose(); return; }
            if (!menu.isVisible()) menu.setVisible(true);
            menu.validate();
        } catch (RuntimeException ex) {
            cover.dispose();
            onError.accept(ex);
            return;
        }
        if (menu instanceof RootPaneContainer root) {
            root.getRootPane().paintImmediately(0, 0, root.getRootPane().getWidth(), root.getRootPane().getHeight());
        }
        // A fullscreen menu can be revealed inside its own lightweight layer.
        // Avoid native window opacity and exclusive-mode switches during the handoff.
        if (menu.getBounds().equals(cover.getBounds())) {
            fadeInsideMenu(cover, menu);
            return;
        }
        // Native opacity remains available for an intentionally windowed menu.
        GraphicsDevice device = cover.getGraphicsConfiguration().getDevice();
        if (device.isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.TRANSLUCENT)) {
            try {
                cover.setOpacity(1f);
                final long start = System.nanoTime();
                Timer timer = new Timer(8, null);
                timer.addActionListener(e -> {
                    if (!cover.isDisplayable() || !menu.isShowing()) { timer.stop(); cover.dispose(); return; }
                    double t = (System.nanoTime() - start) / 1e6 / REVEAL_MS;
                    if (t >= 1) { timer.stop(); cover.dispose(); menu.toFront(); return; }
                    try { cover.setOpacity((float)(1 - smooth(0, 1, t))); }
                    catch (RuntimeException ex) { timer.stop(); fadeInsideMenu(cover, menu); }
                });
                timer.setCoalesce(true);
                timer.start();
                return;
            } catch (RuntimeException ignored) { }
        }
        fadeInsideMenu(cover, menu);
    }


    /**
     * Performs the fade inside menu operation.
     *
     * @param cover cover (<code>JFrame</code>)
     * @param menu menu (<code>Window</code>)
     */
    private static void fadeInsideMenu(JFrame cover, Window menu) {
        // Portable fallback: fade a lightweight black layer without replacing the existing glass pane.
        if (!(menu instanceof RootPaneContainer root)) { cover.dispose(); menu.toFront(); return; }
        JLayeredPane layers = root.getLayeredPane();
        final float[] alpha = {1f};
        JComponent shade = new JComponent() {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                try { g.setComposite(AlphaComposite.SrcOver.derive(alpha[0]));
                    g.setColor(Color.BLACK); g.fillRect(0, 0, getWidth(), getHeight()); }
                finally { g.dispose(); }
            }
            @Override public boolean contains(int x, int y) { return false; }
        };
        shade.setOpaque(false);
        shade.setBounds(0, 0, layers.getWidth(), layers.getHeight());
        layers.add(shade, Integer.valueOf(Integer.MAX_VALUE), 0);
        layers.paintImmediately(0, 0, layers.getWidth(), layers.getHeight());
        cover.dispose();
        menu.toFront();
        menu.requestFocus();
        long start = System.nanoTime();
        Timer timer = new Timer(8, null);
        timer.addActionListener(e -> {
            double t = (System.nanoTime() - start) / 1e6 / REVEAL_MS;
            if (t >= 1 || !menu.isShowing()) {
                timer.stop(); layers.remove(shade); layers.repaint(); return;
            }
            alpha[0] = (float)(1 - smooth(0, 1, t));
            shade.setBounds(0, 0, layers.getWidth(), layers.getHeight());
            layers.repaint();
        });
        timer.setCoalesce(true);
        timer.start();
    }


    /**
     * Runs the task implemented by this object.
     *
     * @param canvas canvas (<code>Canvas</code>)
     * @param fps fps (<code>int</code>)
     * @param volume volume (<code>int</code>)
     * @param skip skip (<code>AtomicBoolean</code>)
     * @param finish finish (<code>Runnable</code>)
     */
    private static void run(Canvas canvas, int fps, int volume, AtomicBoolean skip, Runnable finish) {
        Clip clip = null;
        BufferStrategy buffer = null;
        long frames = 0, renderTotal = 0;
        long start = 0;
        try {
            Renderer renderer = new Renderer();
            if (!skip.get() && volume > 0) clip = openAudio(volume);
            buffer = canvas.getBufferStrategy();
            if (buffer == null) return;
            start = System.nanoTime();
            if (clip != null && !skip.get()) clip.start();
            long interval = Math.round(1_000_000_000.0 / fps), next = start;
            while (!skip.get() && canvas.isDisplayable()) {
                long now = System.nanoTime();
                double seconds = (now - start) / 1e9;
                if (seconds >= DURATION) break;
                long renderStart = System.nanoTime();
                // Bounded retries: a lost surface must never trap the startup sequence.
                for (int attempt = 0; attempt < 3 && !skip.get(); attempt++) {
                    Graphics2D g = (Graphics2D) buffer.getDrawGraphics();
                    try { renderer.render(g, canvas.getWidth(), canvas.getHeight(), seconds); }
                    finally { g.dispose(); }
                    if (buffer.contentsRestored()) continue;
                    buffer.show();
                    Toolkit.getDefaultToolkit().sync();
                    if (!buffer.contentsLost()) break;
                }
                renderTotal += System.nanoTime() - renderStart;
                frames++;
                next += interval;
                long remaining = next - System.nanoTime();
                if (remaining > 0) LockSupport.parkNanos(remaining);
                else if (remaining < -interval) next = System.nanoTime();
            }
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Intro interrupted; opening menu", e);
        } finally {
            if (buffer != null && canvas.isDisplayable()) {
                try {
                    for (int attempt = 0; attempt < 3; attempt++) {
                        Graphics g = buffer.getDrawGraphics();
                        try { g.setColor(Color.BLACK); g.fillRect(0, 0, canvas.getWidth(), canvas.getHeight()); }
                        finally { g.dispose(); }
                        buffer.show(); Toolkit.getDefaultToolkit().sync();
                        if (!buffer.contentsLost()) break;
                    }
                } catch (RuntimeException ignored) {}
            }
            if (clip != null) {
                try { clip.stop(); clip.close(); } catch (RuntimeException e) { LOG.fine("Could not release startup audio"); }
            }
            if (Boolean.getBoolean("deusto.intro.debug") && frames > 0 && start != 0) {
                double elapsed = (System.nanoTime() - start) / 1e9;
                LOG.info(String.format(java.util.Locale.ROOT, "Intro: target=%d fps, submitted=%.1f fps, avg render=%.2f ms", fps, frames / elapsed, renderTotal / 1e6 / frames));
            }
            SwingUtilities.invokeLater(finish);
        }
    }


    /**
     * Opens the audio.
     *
     * @param volume volume (<code>int</code>)
     * @return the resulting <code>Clip</code> value
     */
    private static Clip openAudio(int volume) {
        Clip clip = null;
        try (InputStream source = audioStream()) {
            if (source == null) return null;
            try (AudioInputStream audio = AudioSystem.getAudioInputStream(new BufferedInputStream(source))) {
                clip = AudioSystem.getClip();
                clip.open(audio);
                if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                    FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
                    float db = (float) (20 * Math.log10(Math.max(0.001, Math.min(100, volume) / 100.0)));
                    gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
                } else if (clip.isControlSupported(FloatControl.Type.VOLUME)) {
                    FloatControl control = (FloatControl) clip.getControl(FloatControl.Type.VOLUME);
                    control.setValue(Math.max(control.getMinimum(), Math.min(control.getMaximum(), Math.min(100, volume) / 100f)));
                } else if (volume < 100) {
                    clip.close(); return null;
                }
                return clip;
            }
        } catch (Exception e) {
            if (clip != null) clip.close();
            LOG.fine("Startup audio unavailable: " + e.getMessage());
            return null;
        }
    }


    /**
     * Returns the result of the audio stream operation.
     *
     * @return the resulting <code>InputStream</code> value
     * @throws IOException if an input or output operation fails
     */
    private static InputStream audioStream() throws IOException {
        InputStream input = StartupIntro.class.getResourceAsStream("/" + AUDIO);
        if (input != null) return input;
        for (String root : new String[]{"innerProy/ressources", "ressources"}) {
            Path p = utils.AppPaths.resolve(root, AUDIO);
            if (Files.isRegularFile(p)) return Files.newInputStream(p);
        }
        return null;
    }


    /**
     * Represents the renderer.
     */
    static final class Renderer {
        /** Backdrop stored as <code>BufferedImage[]</code>. */
        private final BufferedImage[] backdrop = backdrop();
        /** Seal glow stored as <code>BufferedImage</code>. */
        private final BufferedImage sealGlow = sealGlow();
        /** Seal stored as <code>BufferedImage</code>. */
        private final BufferedImage seal = seal();
        /** Title stored as <code>BufferedImage</code>. */
        private final BufferedImage title = title();
        /** Title mask stored as <code>BufferedImage</code>. */
        private final BufferedImage titleMask = titleMask(title);
        /** Random stored as <code>Random</code>. */
        private final Random random = new Random();
        /** Title small stored as <code>Font</code>. */
        private final Font titleSmall = serif(30, Font.PLAIN);
        /** Code stored as <code>Font</code>. */
        private final Font code = new Font(Font.MONOSPACED, Font.PLAIN, 19);
        /** Prompt stored as <code>Font</code>. */
        private final Font prompt = new Font(Font.MONOSPACED, Font.PLAIN, 12);
        /** Amber stored as <code>Color[]</code>. */
        private final Color[] amber = new Color[13];
        /** Noise colors stored as <code>Color[]</code>. */
        private final Color[] noiseColors = {new Color(194,145,98,35), new Color(161,60,78,40), new Color(236,212,168,55)};
        /**
         * Creates a new <code>Renderer</code>.
         */
        Renderer() {
            for (int i = 0; i < amber.length; i++) amber[i] = new Color(202,166,112,i*12);
        }


        /**
         * Renders the value or state handled by this method.
         *
         * @param g graphics context used for rendering
         * @param width width (<code>int</code>)
         * @param height height (<code>int</code>)
         * @param t t (<code>double</code>)
         */
        void render(Graphics2D g, int width, int height, double t) {
            t = Math.max(0, Math.min(ORIGINAL_DURATION, t * ORIGINAL_DURATION / DURATION));
            g.setColor(Color.BLACK);
            g.fillRect(0, 0, width, height);
            if (width <= 0 || height <= 0) return;
            double scale = Math.min(width / (double) W, height / (double) H);
            g.translate((width - W * scale) / 2, (height - H * scale) / 2);
            g.scale(scale, scale);
            g.clipRect(0, 0, W, H);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(backdrop[(int)(t*24)%backdrop.length], 0, 0, null);
            if (t < 2.45) drawCase(g, t);
            if (t >= 1.65 && t < 5.18) drawSeal(g, t);
            if (t >= 4.25) drawTitle(g, t);
            drawInterference(g, t);
            float end = (float) smooth(7.43, ORIGINAL_DURATION, t);
            if (end > 0) { opacity(g, end); g.setColor(Color.BLACK); g.fillRect(0, 0, W, H); opacity(g, 1); }
            if (t < 7.5) {
                opacity(g, .45 * smooth(.9, 1.6, t) * (1-smooth(7.0,7.5,t)));
                g.setFont(prompt); g.setColor(MUTED);
                g.drawString("ESC / SPACE / CLICK TO SKIP", 991, 681);
                opacity(g, 1);
            }
            float opening = (float)(1 - smooth(0, .38, t));
            if (opening > 0) { opacity(g, opening); g.setColor(Color.BLACK); g.fillRect(0,0,W,H); opacity(g,1); }
        }


        /**
         * Draws the case.
         *
         * @param g graphics context used for rendering
         * @param t t (<code>double</code>)
         */
        private void drawCase(Graphics2D g, double t) {
            double alpha = smooth(.18,.65,t) * (1-smooth(1.75,2.4,t));
            if (alpha <= 0) return;
            opacity(g, alpha);
            g.setColor(GOLD); g.setFont(MONO);
            tracked(g,"DEUSTO  /  BILBAO",W/2,251,4);
            g.setColor(IVORY); g.setFont(titleSmall);
            tracked(g,"CONFIDENTIAL INVESTIGATION",W/2,316,5);
            g.setColor(amber[10]); g.drawLine(420,340,860,340);
            g.setFont(code); g.setColor(MUTED);
            String line="CASE FILE  //  001";
            int n=(int)Math.round(line.length()*smooth(.55,1.42,t));
            tracked(g,line.substring(0,Math.min(n,line.length())),W/2,382,3);
            if (((int)(t*6)&1)==0 && t<1.6) { g.setColor(GOLD); g.fillRect(650+Math.min(n,line.length())*5,365,8,19); }
            opacity(g,1);
        }


        /**
         * Draws the seal.
         *
         * @param g graphics context used for rendering
         * @param t t (<code>double</code>)
         */
        private void drawSeal(Graphics2D g, double t) {
            double a = smooth(1.72,2.05,t)*(1-smooth(4.4,5.15,t));
            double p = smooth(1.85,3.8,t);
            double angle = (1-p)*Math.PI*2.65;
            double face = Math.cos(angle), thickness = Math.abs(Math.sin(angle));
            double s = .80 + .16*smooth(1.8,3.35,t) - .12*smooth(4.2,5.15,t);
            opacity(g,a*.28);
            g.drawImage(sealGlow,380,90,null);
            opacity(g,a);
            Graphics2D z=(Graphics2D)g.create();
            z.translate(640,351); z.scale(s,s);
            double sx=Math.max(.026,Math.abs(face));
            int thicknessPx=(int)(17*thickness+2);
            z.setPaint(new GradientPaint(-170,0,new Color(72,40,25),170,0,new Color(231,188,119)));
            z.fill(new Ellipse2D.Double(-170*sx-thicknessPx/2.0,-170,340*sx+thicknessPx,340));
            z.scale(sx,1);
            z.drawImage(seal,-180,-180,null);
            z.dispose();
            double shine= pulse(t,3.64,.32);
            if (shine>0) {
                opacity(g,shine*.7*a); g.setPaint(new GradientPaint(480,350,new Color(255,230,174,0),640,350,new Color(255,234,184,190),true));
                g.fillRect(490,349,300,2); opacity(g,1);
            }
            opacity(g,a*smooth(3.0,3.8,t)); g.setFont(SMALL); g.setColor(GOLD);
            tracked(g,"THE TRUTH LIES WITHIN",W/2,573,5);
            opacity(g,1);
        }


        /**
         * Draws the title.
         *
         * @param g graphics context used for rendering
         * @param t t (<code>double</code>)
         */
        private void drawTitle(Graphics2D g, double t) {
            double a=smooth(4.35,5.04,t);
            if(a<=0) return;
            opacity(g,a);
            int x=(W-title.getWidth())/2,y=270;
            int reveal=(int)(title.getWidth()*smooth(4.35,5.28,t));
            Shape clip=g.getClip();
            g.clipRect(x,y,reveal,title.getHeight());
            g.drawImage(title,x,y,null);
            g.setClip(clip);
            double sh=smooth(5.15,6.32,t);
            if (t>5.15 && t<6.32) {
                int cx=x+(int)((title.getWidth()+220)*sh)-110;
                Graphics2D q=(Graphics2D)g.create();
                // The bright band is clipped to the actual lettering, not its rectangular bounds.
                BufferedImage glow = titleMask;
                q.clipRect(x,y,title.getWidth(),title.getHeight());
                int l=Math.max(0,cx-105-x),r=Math.min(title.getWidth(),cx+105-x);
                for(int i=l;i<r;i+=8){int end=Math.min(r,i+8);float f=(float)(.42*Math.max(0,1-Math.abs(x+i+4-cx)/105.0));q.setComposite(AlphaComposite.SrcOver.derive(f));q.drawImage(glow,x+i,y,x+end,y+glow.getHeight(),i,0,end,glow.getHeight(),null);}
                q.dispose();
            }
            opacity(g,a*smooth(5.08,5.85,t));
            g.setColor(GOLD); g.setFont(SERIF);
            tracked(g,"THE DARK INVESTIGATION",W/2,455,6);
            g.setColor(amber[8]); g.drawLine(345,484,935,484);
            g.setColor(GOLD); diamond(g,640,484,6);
            g.setFont(MONO); g.setColor(MUTED);
            tracked(g,"EVERY SECRET LEAVES A TRACE",W/2,524,3);
            opacity(g,1);
        }


        /**
         * Draws the interference.
         *
         * @param g graphics context used for rendering
         * @param t t (<code>double</code>)
         */
        private void drawInterference(Graphics2D g, double t) {
            double glitch=Math.max(pulse(t,1.80,.13),Math.max(pulse(t,4.42,.18),pulse(t,5.16,.11)));
            if(glitch>0) {
                random.setSeed((long)(t*90));
                opacity(g,glitch*.65);
                for(int i=0;i<19;i++) {
                    int y=random.nextInt(H), h=1+random.nextInt(7), x=random.nextInt(W), w=25+random.nextInt(380);
                    g.setColor(noiseColors[i%3]); g.fillRect(x,y,w,h);
                }
                // Brief offset slices of the logo provide analog interference without full-screen flashing.
                if(t>4.25) {
                    int x=(W-title.getWidth())/2;
                    int sy=random.nextInt(title.getHeight()-12);
                    g.drawImage(title,x+13,270+sy,x+13+title.getWidth(),282+sy,0,sy,title.getWidth(),sy+12,null);
                }
                opacity(g,1);
            }


        }
    }


    /**
     * Returns the result of the backdrop operation.
     *
     * @return the resulting <code>BufferedImage[]</code> value
     */
    private static BufferedImage[] backdrop() {
        BufferedImage base=background();
        BufferedImage[] noise=grain();
        BufferedImage lines=scanlines();
        BufferedImage[] frames=new BufferedImage[noise.length];
        for(int i=0;i<frames.length;i++) {
            BufferedImage im=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);
            Graphics2D g=im.createGraphics();g.drawImage(base,0,0,null);
            g.setPaint(new GradientPaint(0,0,new Color(84,22,39,0),W,H,new Color(97,35,40,15)));g.fillRect(0,0,W,H);
            g.setColor(new Color(202,166,112,36));g.drawRect(87,100,1106,520);
            g.setColor(new Color(202,166,112,60));
            for(int j=0;j<5;j++){int x=130+j*19;g.drawLine(x,100,x,107);g.drawLine(1280-x,613,1280-x,620);}
            opacity(g,.20);g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);g.drawImage(noise[i],0,0,W,H,null);opacity(g,1);
            g.drawImage(lines,0,0,null);g.dispose();frames[i]=im;
        }
        return frames;
    }
    /**
     * Returns the result of the seal glow operation.
     *
     * @return the resulting <code>BufferedImage</code> value
     */
    private static BufferedImage sealGlow(){
        BufferedImage im=new BufferedImage(520,520,BufferedImage.TYPE_INT_ARGB_PRE);Graphics2D g=im.createGraphics();
        g.setPaint(new RadialGradientPaint(new Point2D.Double(260,260),235,new float[]{0,.58f,1},new Color[]{new Color(120,50,48,150),new Color(90,31,42,50),new Color(0,0,0,0)}));g.fillRect(0,0,520,520);g.dispose();return im;
    }


    /**
     * Returns the result of the background operation.
     *
     * @return the resulting <code>BufferedImage</code> value
     */
    private static BufferedImage background() {
        BufferedImage im=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=im.createGraphics();
        g.setPaint(new RadialGradientPaint(new Point2D.Double(640,348),770,new float[]{0,.55f,1},
                new Color[]{new Color(39,24,31),new Color(18,12,17),new Color(3,3,6)}));
        g.fillRect(0,0,W,H);
        Random r=new Random(13);
        for(int i=0;i<52000;i++) {
            int v=r.nextInt(2)==0?255:0;
            g.setColor(new Color(v,v,v,2+r.nextInt(10))); g.fillRect(r.nextInt(W),r.nextInt(H),1,1);
        }
        g.setColor(new Color(181,141,94,12));
        for(int i=-720;i<W;i+=90) g.drawLine(i,720,i+720,0);
        g.dispose(); return im;
    }


    /**
     * Returns the result of the seal operation.
     *
     * @return the resulting <code>BufferedImage</code> value
     */
    private static BufferedImage seal() {
        BufferedImage im=new BufferedImage(360,360,BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=im.createGraphics(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.translate(180,180);
        g.setPaint(new LinearGradientPaint(-140,-155,140,165,new float[]{0,.24f,.45f,.68f,1},new Color[]{new Color(74,39,24),new Color(247,214,155),new Color(119,77,43),new Color(226,181,104),new Color(68,39,24)}));
        g.fillOval(-170,-170,340,340);
        g.setColor(new Color(21,13,19)); g.fillOval(-158,-158,316,316);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(-60,-65),250,new float[]{0,1},new Color[]{new Color(69,32,40),new Color(13,10,14)}));
        g.fillOval(-148,-148,296,296);
        g.setColor(GOLD);g.setStroke(new BasicStroke(1.7f));g.drawOval(-150,-150,300,300);g.drawOval(-139,-139,278,278);
        for(int i=0;i<72;i++){ double a=i*Math.PI/36;int inner=i%6==0?125:133;g.drawLine((int)(inner*Math.cos(a)),(int)(inner*Math.sin(a)),(int)(139*Math.cos(a)),(int)(139*Math.sin(a))); }
        g.setStroke(new BasicStroke(2));
        Path2D p=new Path2D.Double();p.moveTo(0,-118);p.lineTo(118,0);p.lineTo(0,118);p.lineTo(-118,0);p.closePath();g.draw(p);
        g.setColor(new Color(202,166,112,75));g.drawOval(-91,-91,182,182);
        g.setPaint(new LinearGradientPaint(-70,-70,70,90,new float[]{0,.47f,1},new Color[]{IVORY,GOLD,new Color(128,78,38)}));
        g.setStroke(new BasicStroke(13,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.drawOval(-63,-66,104,104);g.drawLine(29,25,79,75);
        g.setStroke(new BasicStroke(1.6f));g.drawOval(-51,-54,80,80);
        g.setColor(IVORY);g.setFont(serif(20,Font.BOLD));tracked(g,"DM",-10,-5,2);
        g.setFont(new Font(Font.MONOSPACED,Font.PLAIN,11));tracked(g,"DEUSTO MURDER",0,-111,1.4);tracked(g,"EST.  2026",0,119,1.4);
        g.dispose();return im;
    }


    /**
     * Returns the result of the title operation.
     *
     * @return the resulting <code>BufferedImage</code> value
     */
    private static BufferedImage title() {
        BufferedImage im=new BufferedImage(1140,155,BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=im.createGraphics();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        Font f=serif(100,Font.BOLD); String s="DEUSTO MURDER";
        Shape shape=f.createGlyphVector(g.getFontRenderContext(),s).getOutline();
        Rectangle2D b=shape.getBounds2D(); double scale=Math.min(1,1070/b.getWidth());
        AffineTransform at=new AffineTransform();at.translate((1140-b.getWidth()*scale)/2-b.getX()*scale, (155-b.getHeight()*scale)/2-b.getY()*scale);at.scale(scale,scale);
        shape=at.createTransformedShape(shape);
        g.translate(0,4);g.setColor(new Color(0,0,0,180));g.fill(shape);g.translate(0,-4);
        g.setPaint(new LinearGradientPaint(0,25,0,125,new float[]{0,.36f,.55f,1},new Color[]{IVORY,new Color(216,185,131),new Color(163,116,69),new Color(231,199,144)}));g.fill(shape);
        g.setColor(new Color(239,214,167,160));g.setStroke(new BasicStroke(.9f));g.draw(shape);g.dispose();return im;
    }


    /**
     * Returns the result of the title mask operation.
     *
     * @param title title (<code>BufferedImage</code>)
     * @return the resulting <code>BufferedImage</code> value
     */
    private static BufferedImage titleMask(BufferedImage title) {
        BufferedImage im=new BufferedImage(title.getWidth(),title.getHeight(),BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=im.createGraphics();g.drawImage(title,0,0,null);g.setComposite(AlphaComposite.SrcIn);g.setColor(new Color(255,238,189));g.fillRect(0,0,im.getWidth(),im.getHeight());g.dispose();return im;
    }
    /**
     * Returns the result of the scanlines operation.
     *
     * @return the resulting <code>BufferedImage</code> value
     */
    private static BufferedImage scanlines() {
        BufferedImage im = new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=im.createGraphics();g.setColor(new Color(0,0,0,24));
        for(int y=0;y<H;y+=4) g.drawLine(0,y,W,y);g.dispose();return im;
    }
    /**
     * Returns the result of the grain operation.
     *
     * @return the resulting <code>BufferedImage[]</code> value
     */
    private static BufferedImage[] grain() {
        BufferedImage[] frames=new BufferedImage[8];Random r=new Random(9182);
        for(int n=0;n<frames.length;n++){BufferedImage im=new BufferedImage(320,180,BufferedImage.TYPE_INT_ARGB_PRE);for(int y=0;y<180;y++)for(int x=0;x<320;x++){int v=r.nextInt(256);im.setRGB(x,y,((r.nextInt(54))<<24)|(v<<16)|(v<<8)|v);}frames[n]=im;}return frames;
    }
    /**
     * Performs the diamond operation.
     *
     * @param g graphics context used for rendering
     * @param x x (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param r r (<code>int</code>)
     */
    private static void diamond(Graphics2D g,int x,int y,int r){Path2D p=new Path2D.Double();p.moveTo(x,y-r);p.lineTo(x+r,y);p.lineTo(x,y+r);p.lineTo(x-r,y);p.closePath();g.fill(p);}
    /**
     * Performs the tracked operation.
     *
     * @param g graphics context used for rendering
     * @param text text (<code>String</code>)
     * @param cx cx (<code>int</code>)
     * @param y y (<code>int</code>)
     * @param spacing spacing (<code>double</code>)
     */
    private static void tracked(Graphics2D g,String text,int cx,int y,double spacing){FontMetrics fm=g.getFontMetrics();double width=fm.stringWidth(text)+Math.max(0,text.length()-1)*spacing;double x=cx-width/2;for(int i=0;i<text.length();i++){String c=text.substring(i,i+1);g.drawString(c,(float)x,y);x+=fm.charWidth(text.charAt(i))+spacing;}}
    /**
     * Performs the opacity operation.
     * Delegates to <code>g.setComposite</code>.
     *
     * @param g graphics context used for rendering
     * @param a a (<code>double</code>)
     */
    private static void opacity(Graphics2D g,double a){g.setComposite(AlphaComposite.SrcOver.derive((float)Math.max(0,Math.min(1,a))));}
    /**
     * Returns the result of the smooth operation.
     *
     * @param a a (<code>double</code>)
     * @param b b (<code>double</code>)
     * @param t t (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private static double smooth(double a,double b,double t){double p=Math.max(0,Math.min(1,(t-a)/(b-a)));return p*p*(3-2*p);}
    /**
     * Returns the result of the pulse operation.
     *
     * @param t t (<code>double</code>)
     * @param center center (<code>double</code>)
     * @param radius radius (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private static double pulse(double t,double center,double radius){double p=1-Math.abs(t-center)/radius;return Math.max(0,p);}
    /**
     * Returns the result of the serif operation.
     *
     * @param size size (<code>int</code>)
     * @param style style (<code>int</code>)
     * @return the resulting <code>Font</code> value
     */
    private static Font serif(int size,int style){Font f=new Font("Georgia",style,size);return f.getFamily().equals("Dialog")?new Font(Font.SERIF,style,size):f;}
}
