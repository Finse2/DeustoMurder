package ui.match.inGameScreen;

import game.dice.Dice;
import ui.SoundEffect;
import ui.settings.AnimationFrameRate;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.util.Locale;
import java.util.Objects;
import java.util.Random;
import java.util.function.BiConsumer;

/**
 * Dos dados rigidos animados encima del tablero.
 * Cada dado conserva sus seis caras durante toda la animacion:
 * solo cambia la orientacion de un cubo tridimensional.
 *
 * clic en "Tirar dados" -> aviso -> mantener raton (maximo 5 s)
 * -> soltar / limite de tiempo -> rebotes -> resultado y retirar la capa.
 * Si no se pulsa el raton en 5 s, la tirada se resuelve al instante.
 */
public final class DiceRollPanel extends JPanel {

    /**
     * Enumerates the supported phase.
     */
    private enum Phase { /** Enumeration value for waiting. */ WAITING, /** Enumeration value for holding. */ HOLDING, /** Enumeration value for falling. */ FALLING, /** Enumeration value for settled. */ SETTLED }

    /** Frame ms stored as <code>int</code>. */
    private static final int FRAME_MS = 15;
    /** Max hold ms stored as <code>int</code>. */
    private static final int MAX_HOLD_MS = 5000;
    /** Max wait ms stored as <code>int</code>. */
    private static final int MAX_WAIT_MS = 5000;
    /** Cream stored as <code>Color</code>. */
    private static final Color CREAM = new Color(240, 220, 180);
    /** Gold stored as <code>Color</code>. */
    private static final Color GOLD = new Color(205, 165, 105);
    /** World up stored as <code>Vec3</code>. */
    private static final Vec3 WORLD_UP = new Vec3(0, 0, 1);
    /** Camera stored as <code>Vec3</code>. */
    private static final Vec3 CAMERA = new Vec3(6, -8, 11).unit();
    /** Screen right stored as <code>Vec3</code>. */
    private static final Vec3 SCREEN_RIGHT = new Vec3(8, 6, 0).unit();
    /** Screen up stored as <code>Vec3</code>. */
    private static final Vec3 SCREEN_UP = CAMERA.cross(SCREEN_RIGHT).unit();
    /** Light stored as <code>Vec3</code>. */
    private static final Vec3 LIGHT = new Vec3(-4, -5, 10).unit();
    /** Dice impact ms stored as <code>int</code>. */
    private static final int DICE_IMPACT_MS = 680;

    /** Dice sound played stored as <code>boolean</code>. */
    private boolean diceSoundPlayed = false;

    // normas fijas para un dado real: las caras opuestas suman siete.
    /** Faces stored as <code>Face[]</code>. */
    private static final Face[] FACES = {
            new Face(1, new Vec3(0, 0, 1), new Vec3(1, 0, 0), new Vec3(0, 1, 0)),
            new Face(6, new Vec3(0, 0, -1), new Vec3(1, 0, 0), new Vec3(0, -1, 0)),
            new Face(3, new Vec3(1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, 0, 1)),
            new Face(4, new Vec3(-1, 0, 0), new Vec3(0, -1, 0), new Vec3(0, 0, 1)),
            new Face(2, new Vec3(0, 1, 0), new Vec3(-1, 0, 0), new Vec3(0, 0, 1)),
            new Face(5, new Vec3(0, -1, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1))
    };

    /** Dice stored as <code>Dice</code>. */
    private final Dice dice;
    /** Random stored as <code>Random</code>. */
    private final Random random;
    /** Timer stored as <code>Timer</code>. */
    private final Timer timer;
    /** Animated stored as <code>AnimatedDie[]</code>. */
    private final AnimatedDie[] animated = {new AnimatedDie(), new AnimatedDie()};

    /** Phase stored as <code>Phase</code>. */
    private Phase phase = Phase.WAITING;
    /** Phase start stored as <code>long</code>. */
    private long phaseStart = System.nanoTime();
    /** On roll complete stored as <code>BiConsumer&lt;Integer, Integer&gt;</code>. */
    private BiConsumer<Integer, Integer> onRollComplete;
    /** First result stored as <code>int</code>. */
    private int firstResult;
    /** Second result stored as <code>int</code>. */
    private int secondResult;

    /**
     * Creates a new <code>DiceRollPanel</code>.
     */
    public DiceRollPanel() {
        this(new Dice(), new Random());
    }

    /**
     * Creates a new <code>DiceRollPanel</code>.
     *
     * @param dice dice (<code>Dice</code>)
     * @param random random (<code>Random</code>)
     */
    public DiceRollPanel(Dice dice, Random random) {
        this.dice = Objects.requireNonNull(dice, "dice");
        this.random = Objects.requireNonNull(random, "random");
        this.timer = AnimationFrameRate.timer(event -> tick());

        setOpaque(false);
        setFocusable(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        for (int i = 0; i < animated.length; i++) resetDie(i);

        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                if (!SwingUtilities.isLeftMouseButton(event)) return;
                if (phase == Phase.WAITING) beginHold();
            }

            @Override
            public void mouseReleased(MouseEvent event) {
                if (SwingUtilities.isLeftMouseButton(event)) releaseAndRoll();
            }
        });

    }

    /** Prepara dos dados en el centro; aun no decide su resultado. */
    public void prepareRoll() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::prepareRoll);
            return;
        }
        if (phase == Phase.FALLING || phase == Phase.HOLDING) return;
        SoundEffect.stopDiceShake();
        diceSoundPlayed = false;
        timer.stop();
        phase = Phase.WAITING;
        firstResult = 0;
        secondResult = 0;
        phaseStart = System.nanoTime();
        for (int i = 0; i < animated.length; i++) resetDie(i);
        setVisible(true);
        timer.start(); // el plazo de espera comienza incluso sin interactuar.
        requestFocusInWindow();
        repaint();
    }

    /** Inicia la agitacion al presionar con el boton izquierdo. */
    public void beginHold() {

        if (!SwingUtilities.isEventDispatchThread()) {

            SwingUtilities.invokeLater(this::beginHold);
            return;
        }

        if (phase != Phase.WAITING) {
            return;
        }

        phase = Phase.HOLDING;

        phaseStart = System.nanoTime();

        SoundEffect.startDiceShake();

        timer.start();

        repaint();
    }

    /**
     * Performs the play server roll operation.
     *
     * @param first first (<code>int</code>)
     * @param second second (<code>int</code>)
     */
    public void playServerRoll(int first, int second) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(
                    () -> playServerRoll(first, second)
            );
            return;
        }
        if (first < 1 || first > 6 || second < 1 || second > 6) {
            throw new IllegalArgumentException("Invalid dice result.");
        }
        if (phase == Phase.FALLING || phase == Phase.HOLDING) {
            return;
        }
        prepareRoll();
        animateRoll(first, second);
    }


    /** Soltar el raton o agotar el plazo produce exactamente una tirada. */

    public void releaseAndRoll() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::releaseAndRoll);
            return;
        }

        if (phase != Phase.HOLDING) {
            return;
        }

        double heldSeconds = Math.min(
                MAX_HOLD_MS / 1000.0,
                elapsedMs() / 1000.0
        );

        for (AnimatedDie animatedDie : animated) {
            updateHoldingDie(animatedDie, heldSeconds);
        }

        dice.roll();

        animateRoll(
                dice.getFirstDie(),
                dice.getSecondDie()
        );
    }


    /**
     * Performs the animate roll operation.
     *
     * @param first first (<code>int</code>)
     * @param second second (<code>int</code>)
     */
    private void animateRoll(int first, int second) {
        SoundEffect.stopDiceShake();

        int[] outcomes = {first, second};

        for (int i = 0; i < animated.length; i++) {
            AnimatedDie d = animated[i];

            d.result = outcomes[i];
            d.releaseRotation = d.orientation;

            d.axis = new Vec3(
                    randomRange(-1, 1),
                    randomRange(-1, 1),
                    randomRange(0.3, 1)
            ).unit();

            d.turns = 2.0 + random.nextInt(3);
            d.durationMs = 1950 + i * 250;

            d.endX = (i == 0 ? -2.1 : 2.1)
                    + randomRange(-0.30, 0.30);

            d.endY = randomRange(-0.25, 0.35);

            Face topFace = faceOf(outcomes[i]);

            Quaternion align = Quaternion.fromTo(
                    topFace.normal, WORLD_UP
            );

            Quaternion yaw = Quaternion.fromAxisAngle(
                    WORLD_UP,
                    randomRange(-Math.PI, Math.PI)
            );

            d.targetRotation = yaw.multiply(align).unit();
        }

        phase = Phase.FALLING;
        phaseStart = System.nanoTime();
        diceSoundPlayed = false;

        timer.start();
        repaint();
    }


    /**
     * Sets the on roll complete.
     * Updates <code>onRollComplete</code>.
     *
     * @param listener listener to use for notifications
     */
    public void setOnRollComplete(BiConsumer<Integer, Integer> listener) {
        onRollComplete = listener;
    }

    /**
     * Reports whether waiting applies.
     *
     * @return whether waiting applies
     */
    public boolean isWaiting() { return phase == Phase.WAITING; }
    /**
     * Reports whether holding applies.
     *
     * @return whether holding applies
     */
    public boolean isHolding() { return phase == Phase.HOLDING; }
    /**
     * Reports whether rolling applies.
     *
     * @return whether rolling applies
     */
    public boolean isRolling() { return phase == Phase.FALLING; }
    /**
     * Reports whether settled applies.
     *
     * @return whether settled applies
     */
    public boolean isSettled() { return phase == Phase.SETTLED; }
    /**
     * Returns the first die.
     *
     * @return the first die
     */
    public int getFirstDie() { return isSettled() ? firstResult : 0; }
    /**
     * Returns the second die.
     *
     * @return the second die
     */
    public int getSecondDie() { return isSettled() ? secondResult : 0; }
    /**
     * Returns the total.
     *
     * @return the total
     */
    public int getTotal() { return getFirstDie() + getSecondDie(); }

    /** Cara que apunta hacia arriba fisicamente; util para verificar la orientacion. */
    public int getTopFace(int index) {
        if (index < 0 || index >= animated.length) throw new IndexOutOfBoundsException(index);
        AnimatedDie d = animated[index];
        int best = 0;
        double highest = -Double.MAX_VALUE;
        for (Face f : FACES) {
            double height = d.orientation.rotate(f.normal).dot(WORLD_UP);
            if (height > highest) { highest = height; best = f.value; }
        }
        return best;
    }

    /**
     * Removes the notify.
     */
    @Override
    public void removeNotify() {
        timer.stop();
        SoundEffect.stopDiceShake();
        super.removeNotify();
    }

    /**
     * Resets the die.
     *
     * @param index index (<code>int</code>)
     */
    private void resetDie(int index) {
        AnimatedDie d = animated[index];
        d.startX = index == 0 ? -1.0 : 1.0;
        d.endX = d.startX;
        d.endY = 0;
        d.result = 0;
        d.seed = randomRange(-Math.PI, Math.PI);
        d.initialRotation = Quaternion.fromAxisAngle(new Vec3(1, 1, 1).unit(), d.seed + 1.0);
        d.orientation = d.initialRotation;
        d.height = 1.15;
        d.x = d.startX;
        d.y = 0;
    }

    /**
     * Performs the tick operation.
     */
    private void tick() {

        if (phase == Phase.WAITING) {

            if (elapsedMs() >= MAX_WAIT_MS) {
                phase = Phase.HOLDING;
                phaseStart = System.nanoTime();
                releaseAndRoll();
                return;
            }

        } else if (phase == Phase.HOLDING) {
            double t = elapsedMs() / 1000.0;

            for (AnimatedDie d : animated) {
                updateHoldingDie(d, t);
            }

            if (elapsedMs() >= MAX_HOLD_MS) {
                releaseAndRoll();
            }

        } else if (phase == Phase.FALLING) {
            double ms = elapsedMs();

            // Reproducir el sonido al impactar con la mesa.

            if (!diceSoundPlayed && ms >= DICE_IMPACT_MS) {
                diceSoundPlayed = true;
                SoundEffect.playDice();
            }

            boolean bothStopped = true;

            for (AnimatedDie d : animated) {
                updateFallingDie(d, ms);
                if (ms < d.durationMs) {
                    bothStopped = false;
                }
            }
            if (bothStopped) {
                completeRoll(
                        animated[0].result,
                        animated[1].result
                );
                return;
            }

        } else {
            timer.stop();
            return;
        }

        repaint();
    }

    /** Transcurridos 5 s sin pulsar, sortea las caras y termina inmediatamente. */
    private void forceInstantRoll() {
        if (phase != Phase.WAITING) return;
        dice.roll();
        int[] results = {dice.getFirstDie(), dice.getSecondDie()};
        for (int i = 0; i < animated.length; i++) {
            AnimatedDie d = animated[i];
            d.result = results[i];
            Quaternion upright = Quaternion.fromTo(faceOf(results[i]).normal, WORLD_UP);
            Quaternion yaw = Quaternion.fromAxisAngle(WORLD_UP, randomRange(-Math.PI, Math.PI));
            d.orientation = yaw.multiply(upright).unit();
            d.height = 0;
        }
        completeRoll(results[0], results[1]);
    }

    /** Publica el resultado una sola vez y libera el tablero de forma inmediata. */
    private void completeRoll(int first, int second) {

        if (phase == Phase.SETTLED) {
            return;
        }
        SoundEffect.stopDiceShake();
        firstResult = first;
        secondResult = second;
        phase = Phase.SETTLED;
        timer.stop();
        setVisible(false);

        if (onRollComplete != null) {

            onRollComplete.accept(
                    firstResult,
                    secondResult
            );
        }
    }

    /**
     * Updates the holding die.
     *
     * @param d d (<code>AnimatedDie</code>)
     * @param seconds seconds (<code>double</code>)
     */
    private void updateHoldingDie(AnimatedDie d, double seconds) {
        // giro rigido: la matriz de orientacion rota todas las caras a la vez.
        Quaternion pitch = Quaternion.fromAxisAngle(new Vec3(1, 0, 0), seconds * 12 + d.seed);
        Quaternion roll = Quaternion.fromAxisAngle(new Vec3(0, 1, 0), seconds * 15 - d.seed);
        Quaternion yaw = Quaternion.fromAxisAngle(WORLD_UP, seconds * 9);
        d.orientation = yaw.multiply(pitch).multiply(roll).multiply(d.initialRotation).unit();
        d.x = d.startX + Math.sin(seconds * 26 + d.seed) * 0.22;
        d.y = Math.cos(seconds * 20 - d.seed) * 0.25;
        d.height = 1.05 + Math.abs(Math.sin(seconds * 19 + d.seed)) * 0.35;
    }

    /**
     * Updates the falling die.
     *
     * @param d d (<code>AnimatedDie</code>)
     * @param elapsed elapsed (<code>double</code>)
     */
    private void updateFallingDie(AnimatedDie d, double elapsed) {
        double p = clamp(elapsed / d.durationMs);
        double slide = 1.0 - Math.pow(1.0 - p, 2.0); // desplazamiento amortiguado.
        d.x = d.startX + (d.endX - d.startX) * slide;
        d.y = d.endY * slide;

        // caida inicial seguida de tres rebotes con altura decreciente.
        if (p < 0.35) {
            double u = p / 0.35;
            d.height = 1.35 * (1.0 - u) * (1.0 - u);
        } else if (p < 0.60) {
            d.height = bounce(p, 0.35, 0.60, 0.70);
        } else if (p < 0.80) {
            d.height = bounce(p, 0.60, 0.80, 0.25);
        } else if (p < 0.95) {
            d.height = bounce(p, 0.80, 0.95, 0.07);
        } else {
            d.height = 0;
        }

        double spinProgress = 1.0 - Math.pow(1.0 - Math.min(1, p * 1.35), 3.0);
        Quaternion spin = Quaternion.fromAxisAngle(d.axis, 2.0 * Math.PI * d.turns * spinProgress);
        Quaternion spinning = spin.multiply(d.releaseRotation).unit();
        double alignProgress = smoothstep(clamp((p - 0.55) / 0.40));
        // interpolacion esferica: el cubo termina apoyado en la cara del resultado.
        d.orientation = Quaternion.slerp(spinning, d.targetRotation, alignProgress);
    }

    /**
     * Returns the result of the elapsed ms operation.
     *
     * @return the resulting <code>double</code> value
     */
    private double elapsedMs() {
        return (System.nanoTime() - phaseStart) / 1_000_000.0;
    }

    /**
     * Returns the result of the random range operation.
     *
     * @param min min (<code>double</code>)
     * @param max max (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private double randomRange(double min, double max) {
        return min + random.nextDouble() * (max - min);
    }

    /**
     * Returns the result of the bounce operation.
     *
     * @param t t (<code>double</code>)
     * @param from from (<code>double</code>)
     * @param to to (<code>double</code>)
     * @param height height (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private static double bounce(double t, double from, double to, double height) {
        return height * Math.sin(Math.PI * clamp((t - from) / (to - from)));
    }

    /**
     * Returns the result of the clamp operation.
     * Delegates to <code>Math.max</code>.
     *
     * @param value value (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private static double clamp(double value) {
        return Math.max(0, Math.min(1, value));
    }

    /**
     * Returns the result of the smoothstep operation.
     *
     * @param p p (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private static double smoothstep(double p) {
        return p * p * (3 - 2 * p);
    }

    /**
     * Returns the result of the face of operation.
     *
     * @param value value (<code>int</code>)
     * @return the resulting <code>Face</code> value
     */
    private static Face faceOf(int value) {
        for (Face f : FACES) if (f.value == value) return f;
        throw new IllegalArgumentException("Die value out of range: " + value);
    }

    /**
     * Paints the component.
     *
     * @param graphics graphics (<code>Graphics</code>)
     */
    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setColor(new Color(10, 7, 5, 105));
            g.fillRect(0, 0, getWidth(), getHeight());
            paintDice(g);
            paintMessage(g);
        } finally {
            g.dispose();
        }
    }

    /**
     * Paints the dice.
     *
     * @param g graphics context used for rendering
     */
    private void paintDice(Graphics2D g) {
        double dieSize = Math.max(30, Math.min(65, Math.min(getWidth() / 11.0, getHeight() / 8.0)));
        for (AnimatedDie d : animated) {
            double x = getWidth() * 0.5 + dieSize * d.x;
            double groundY = getHeight() * 0.62 + d.y * dieSize;
            paintShadow(g, x, groundY, dieSize, d.height);
            double centerY = groundY - dieSize * (0.30 + d.height);
            paintCube(g, d.orientation, x, centerY, dieSize);
        }
    }

    /**
     * Paints the shadow.
     *
     * @param g graphics context used for rendering
     * @param x x (<code>double</code>)
     * @param y y (<code>double</code>)
     * @param size size (<code>double</code>)
     * @param height height (<code>double</code>)
     */
    private void paintShadow(Graphics2D g, double x, double y, double size, double height) {
        int opacity = (int) (110 / (1.0 + height * 0.8));
        g.setColor(new Color(0, 0, 0, opacity));
        double w = size * (1.5 + height * 0.2);
        g.fill(new Ellipse2D.Double(x - w / 2, y - size * 0.16, w, size * 0.32));
    }

    /**
     * Paints the cube.
     *
     * @param g graphics context used for rendering
     * @param rotation rotation (<code>Quaternion</code>)
     * @param x x (<code>double</code>)
     * @param y y (<code>double</code>)
     * @param size size (<code>double</code>)
     */
    private void paintCube(Graphics2D g, Quaternion rotation, double x, double y, double size) {
        for (Face face : FACES) {
            Vec3 normal = rotation.rotate(face.normal);
            if (normal.dot(CAMERA) <= 0.015) continue; // solo las caras visibles.

            Path2D polygon = new Path2D.Double();
            double[][] corners = {{-0.5, -0.5}, {0.5, -0.5}, {0.5, 0.5}, {-0.5, 0.5}};
            for (int i = 0; i < corners.length; i++) {
                Vec3 point = facePoint(face, corners[i][0], corners[i][1], 0.5);
                double[] xy = project(rotation.rotate(point), x, y, size);
                if (i == 0) polygon.moveTo(xy[0], xy[1]);
                else polygon.lineTo(xy[0], xy[1]);
            }
            polygon.closePath();

            double brightness = Math.max(0.50, Math.min(1.0, 0.69 + normal.dot(LIGHT) * 0.28));
            g.setColor(new Color((int) (236 * brightness), (int) (218 * brightness), (int) (188 * brightness)));
            g.fill(polygon);
            g.setColor(new Color(75, 45, 27));
            g.setStroke(new BasicStroke(Math.max(1.5f, (float) (size * 0.025))));
            g.draw(polygon);

            drawPips(g, face, rotation, x, y, size);
        }
    }

    /**
     * Draws the pips.
     *
     * @param g graphics context used for rendering
     * @param face face (<code>Face</code>)
     * @param rotation rotation (<code>Quaternion</code>)
     * @param x x (<code>double</code>)
     * @param y y (<code>double</code>)
     * @param size size (<code>double</code>)
     */
    private void drawPips(Graphics2D g, Face face, Quaternion rotation, double x, double y, double size) {
        for (double[] uv : pipCoordinates(face.value)) {
            Path2D pip = new Path2D.Double();
            int steps = 16;
            for (int i = 0; i <= steps; i++) {
                double angle = Math.PI * 2 * i / steps;
                double u = uv[0] + Math.cos(angle) * 0.072;
                double v = uv[1] + Math.sin(angle) * 0.072;
                Vec3 point = facePoint(face, u, v, 0.504);
                double[] xy = project(rotation.rotate(point), x, y, size);
                if (i == 0) pip.moveTo(xy[0], xy[1]);
                else pip.lineTo(xy[0], xy[1]);
            }
            pip.closePath();
            g.setColor(new Color(56, 35, 28));
            g.fill(pip);
        }
    }

    /**
     * Returns the result of the pip coordinates operation.
     *
     * @param n n (<code>int</code>)
     * @return the resulting <code>double[][]</code> value
     */
    private static double[][] pipCoordinates(int n) {
        double a = 0.27;
        return switch (n) {
            case 1 -> new double[][]{{0, 0}};
            case 2 -> new double[][]{{-a, -a}, {a, a}};
            case 3 -> new double[][]{{-a, -a}, {0, 0}, {a, a}};
            case 4 -> new double[][]{{-a, -a}, {-a, a}, {a, -a}, {a, a}};
            case 5 -> new double[][]{{-a, -a}, {-a, a}, {0, 0}, {a, -a}, {a, a}};
            case 6 -> new double[][]{{-a, -a}, {-a, 0}, {-a, a}, {a, -a}, {a, 0}, {a, a}};
            default -> throw new IllegalArgumentException("Invalid face: " + n);
        };
    }

    /**
     * Returns the result of the face point operation.
     *
     * @param face face (<code>Face</code>)
     * @param u u (<code>double</code>)
     * @param v v (<code>double</code>)
     * @param offset offset (<code>double</code>)
     * @return the resulting <code>Vec3</code> value
     */
    private static Vec3 facePoint(Face face, double u, double v, double offset) {
        return face.normal.times(offset).plus(face.u.times(u)).plus(face.v.times(v));
    }

    /**
     * Returns the result of the project operation.
     *
     * @param point point (<code>Vec3</code>)
     * @param centerX center x (<code>double</code>)
     * @param centerY center y (<code>double</code>)
     * @param size size (<code>double</code>)
     * @return the resulting <code>double[]</code> value
     */
    private static double[] project(Vec3 point, double centerX, double centerY, double size) {
        return new double[]{centerX + size * point.dot(SCREEN_RIGHT), centerY - size * point.dot(SCREEN_UP)};
    }

    /**
     * Paints the message.
     *
     * @param g graphics context used for rendering
     */
    private void paintMessage(Graphics2D g) {
        // El resultado final se muestra en GameActionsPanel debajo de "Tirar dados".
        if (phase == Phase.SETTLED) return;

        int width = Math.min(380, Math.max(180, getWidth() - 30));
        int height = 80;
        int x = (getWidth() - width) / 2;
        int y = 20;
        g.setColor(new Color(29, 19, 13, 235));
        g.fillRoundRect(x, y, width, height, 10, 10);
        g.setStroke(new BasicStroke(2));
        g.setColor(GOLD);
        g.drawRoundRect(x, y, width, height, 10, 10);

        String heading;
        String subheading;
        if (phase == Phase.WAITING) {
            heading = "ROLL THE DICE";
            subheading = String.format(Locale.ROOT, "Pulsa antes de %.1f s o se lanzaran solos",
                    Math.max(0, (MAX_WAIT_MS - elapsedMs()) / 1000.0));
        } else if (phase == Phase.HOLDING) {
            double remaining = Math.max(0, (MAX_HOLD_MS - elapsedMs()) / 1000.0);
            heading = String.format(Locale.ROOT, "%.1f s", remaining);
            subheading = "Suelta para lanzarlos";
        } else if (phase == Phase.FALLING) {
            heading = "LANZANDO...";
            subheading = "Los dados estan rebotando";
        } else {
            heading = "LANZANDO...";
            subheading = "Los dados estan rebotando";
        }

        int titleSize = Math.max(16, Math.min(24, width / 15));
        g.setFont(new Font("Georgia", Font.BOLD, titleSize));
        g.setColor(CREAM);
        centerText(g, heading, getWidth() / 2, y + 36);
        g.setFont(new Font("Arial", Font.PLAIN, 13));
        g.setColor(new Color(205, 180, 143));
        centerText(g, subheading, getWidth() / 2, y + 62);
    }

    /**
     * Performs the center text operation.
     *
     * @param g graphics context used for rendering
     * @param s s (<code>String</code>)
     * @param centerX center x (<code>int</code>)
     * @param baseline baseline (<code>int</code>)
     */
    private void centerText(Graphics2D g, String s, int centerX, int baseline) {
        FontMetrics metrics = g.getFontMetrics();
        g.drawString(s, centerX - metrics.stringWidth(s) / 2, baseline);
    }

    /**
     * Represents the animated die.
     */
    private static final class AnimatedDie {
        /** Initial rotation stored as <code>Quaternion</code>. */
        Quaternion initialRotation = Quaternion.IDENTITY;
        /** Orientation stored as <code>Quaternion</code>. */
        Quaternion orientation = Quaternion.IDENTITY;
        /** Release rotation stored as <code>Quaternion</code>. */
        Quaternion releaseRotation = Quaternion.IDENTITY;
        /** Target rotation stored as <code>Quaternion</code>. */
        Quaternion targetRotation = Quaternion.IDENTITY;
        /** Axis stored as <code>Vec3</code>. */
        Vec3 axis = WORLD_UP;
        /** X stored as <code>double</code>. */
        double x;
        /** Y stored as <code>double</code>. */
        double y;
        /** Height stored as <code>double</code>. */
        double height;
        /** Start x stored as <code>double</code>. */
        double startX;
        /** End x stored as <code>double</code>. */
        double endX;
        /** End y stored as <code>double</code>. */
        double endY;
        /** Seed stored as <code>double</code>. */
        double seed;
        /** Turns stored as <code>double</code>. */
        double turns;
        /** Result stored as <code>int</code>. */
        int result;
        /** Duration ms stored as <code>int</code>. */
        int durationMs;
    }

    /**
     * Represents the data record for face.
     * @param value value (<code>int</code>)
     * @param normal normal (<code>Vec3</code>)
     * @param u u (<code>Vec3</code>)
     * @param v v (<code>Vec3</code>)
     */
    private record Face(int value, Vec3 normal, Vec3 u, Vec3 v) { }

    /**
     * Represents the data record for vec3.
     * @param x x (<code>double</code>)
     * @param y y (<code>double</code>)
     * @param z z (<code>double</code>)
     */
    private record Vec3(double x, double y, double z) {
        /**
         * Returns the result of the plus operation.
         *
         * @param other other (<code>Vec3</code>)
         * @return the resulting <code>Vec3</code> value
         */
        Vec3 plus(Vec3 other) { return new Vec3(x + other.x, y + other.y, z + other.z); }
        /**
         * Returns the result of the times operation.
         *
         * @param n n (<code>double</code>)
         * @return the resulting <code>Vec3</code> value
         */
        Vec3 times(double n) { return new Vec3(x * n, y * n, z * n); }
        /**
         * Returns the result of the dot operation.
         *
         * @param other other (<code>Vec3</code>)
         * @return the resulting <code>double</code> value
         */
        double dot(Vec3 other) { return x * other.x + y * other.y + z * other.z; }
        /**
         * Returns the result of the cross operation.
         *
         * @param o o (<code>Vec3</code>)
         * @return the resulting <code>Vec3</code> value
         */
        Vec3 cross(Vec3 o) { return new Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x); }
        /**
         * Returns the result of the unit operation.
         *
         * @return the resulting <code>Vec3</code> value
         */
        Vec3 unit() {
            double length = Math.sqrt(dot(this));
            return length < 0.000001 ? WORLD_UP : times(1.0 / length);
        }
    }

    /** Cuaternion unitario para mantener inmutables las caras del cubo. */
    private record Quaternion(double w, double x, double y, double z) {
        /** Identity stored as <code>Quaternion</code>. */
        static final Quaternion IDENTITY = new Quaternion(1, 0, 0, 0);

        /**
         * Creates a value from axis angle.
         *
         * @param axis axis (<code>Vec3</code>)
         * @param angle angle (<code>double</code>)
         * @return the resulting <code>Quaternion</code> value
         */
        static Quaternion fromAxisAngle(Vec3 axis, double angle) {
            Vec3 n = axis.unit();
            double sin = Math.sin(angle * 0.5);
            return new Quaternion(Math.cos(angle * 0.5), n.x * sin, n.y * sin, n.z * sin);
        }

        /**
         * Creates a value from to.
         *
         * @param from from (<code>Vec3</code>)
         * @param to to (<code>Vec3</code>)
         * @return the resulting <code>Quaternion</code> value
         */
        static Quaternion fromTo(Vec3 from, Vec3 to) {
            Vec3 a = from.unit();
            Vec3 b = to.unit();
            double cosine = a.dot(b);
            if (cosine > 0.999999) return IDENTITY;
            if (cosine < -0.999999) {
                Vec3 candidate = Math.abs(a.x) < 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
                return fromAxisAngle(a.cross(candidate), Math.PI);
            }
            Vec3 cross = a.cross(b);
            return new Quaternion(1 + cosine, cross.x, cross.y, cross.z).unit();
        }

        /**
         * Returns the result of the multiply operation.
         *
         * @param b b (<code>Quaternion</code>)
         * @return the resulting <code>Quaternion</code> value
         */
        Quaternion multiply(Quaternion b) {
            return new Quaternion(
                    w * b.w - x * b.x - y * b.y - z * b.z,
                    w * b.x + x * b.w + y * b.z - z * b.y,
                    w * b.y - x * b.z + y * b.w + z * b.x,
                    w * b.z + x * b.y - y * b.x + z * b.w
            );
        }

        /**
         * Returns the result of the unit operation.
         *
         * @return the resulting <code>Quaternion</code> value
         */
        Quaternion unit() {
            double length = Math.sqrt(w * w + x * x + y * y + z * z);
            return new Quaternion(w / length, x / length, y / length, z / length);
        }

        /**
         * Returns the result of the rotate operation.
         *
         * @param v v (<code>Vec3</code>)
         * @return the resulting <code>Vec3</code> value
         */
        Vec3 rotate(Vec3 v) {
            Vec3 axis = new Vec3(x, y, z);
            Vec3 twice = axis.cross(v).times(2);
            return v.plus(twice.times(w)).plus(axis.cross(twice));
        }

        /**
         * Returns the result of the slerp operation.
         *
         * @param from from (<code>Quaternion</code>)
         * @param to to (<code>Quaternion</code>)
         * @param amount amount (<code>double</code>)
         * @return the resulting <code>Quaternion</code> value
         */
        static Quaternion slerp(Quaternion from, Quaternion to, double amount) {
            double t = clamp(amount);
            double dot = from.w * to.w + from.x * to.x + from.y * to.y + from.z * to.z;
            if (dot < 0) {
                dot = -dot;
                to = new Quaternion(-to.w, -to.x, -to.y, -to.z);
            }
            if (dot > 0.9995) {
                return new Quaternion(
                        from.w + (to.w - from.w) * t,
                        from.x + (to.x - from.x) * t,
                        from.y + (to.y - from.y) * t,
                        from.z + (to.z - from.z) * t
                ).unit();
            }
            double angle = Math.acos(Math.min(1, dot));
            double sin = Math.sin(angle);
            double a = Math.sin((1 - t) * angle) / sin;
            double b = Math.sin(t * angle) / sin;
            return new Quaternion(from.w * a + to.w * b, from.x * a + to.x * b,
                    from.y * a + to.y * b, from.z * a + to.z * b).unit();
        }
    }
}
