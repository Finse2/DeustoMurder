package ui.match;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.Point;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Represents the player movement animator.
 */
public final class PlayerMovementAnimator {

    /** Frame delay stored as <code>int</code>. */
    private static final int FRAME_DELAY = 16;
    /** Step duration stored as <code>int</code>. */
    private static final int STEP_DURATION = 140;

    /** Timer stored as <code>Timer</code>. */
    private final Timer timer;

    /** Path stored as <code>List&lt;Point&gt;</code>. */
    private List<Point> path = List.of();

    /** Current step stored as <code>int</code>. */
    private int currentStep;
    /** Step start time stored as <code>long</code>. */
    private long stepStartTime;

    /** Running stored as <code>boolean</code>. */
    private boolean running;

    /** On position changed stored as <code>Consumer&lt;Point2D.Double&gt;</code>. */
    private Consumer<Point2D.Double> onPositionChanged;
    /** On finished stored as <code>Runnable</code>. */
    private Runnable onFinished;

    /**
     * Creates a new <code>PlayerMovementAnimator</code>.
     * Updates <code>timer</code>.
     */
    public PlayerMovementAnimator() {

        timer = ui.settings.AnimationFrameRate.timer(event -> updateAnimation());
    }

    // START ANIMATION

    /**
     * Performs the animate operation.
     *
     * @param path path (<code>List&lt;Point&gt;</code>)
     * @param onPositionChanged on position changed (<code>Consumer&lt;Point2D.Double&gt;</code>)
     * @param onFinished on finished (<code>Runnable</code>)
     */
    public void animate(
            List<Point> path,
            Consumer<Point2D.Double> onPositionChanged,
            Runnable onFinished
    ) {

        // El temporizador Swing solicita actualizaciones aproximadamente cada
        // dieciséis milisegundos.
        // La duración de cada tramo es de ciento cuarenta milisegundos.
        // animate comprueba el hilo de eventos antes de iniciar cambios de la
        // animación.
        // Si la llamada procede de otro hilo, se vuelve a programar en el hilo
        // de eventos mediante invokeLater.
        // Las actualizaciones visuales se realizan en el Event Dispatch Thread de Swing.
        // Si la petición llega desde otro hilo, se reenvía antes de iniciar la animación.
        if (!SwingUtilities.isEventDispatchThread()) {

            SwingUtilities.invokeLater(() ->
                    animate(path, onPositionChanged, onFinished)
            );

            return;
        }

        stop();

        // Antes de iniciar un recorrido se detiene el que pudiera estar
        // activo.
        // Se copian los puntos individualmente porque Point es mutable.
        // Los callbacks se guardan junto con el nuevo recorrido.
        // Un camino con menos de dos puntos finaliza sin interpolar ningún
        // tramo.
        // En caso contrario se publica primero la posición de origen y se
        // inicia el temporizador.
        // Se toma una copia de la ruta y de sus puntos, ya que Point es mutable.
        // Los cambios externos en el camino no alterarán los segmentos de esta animación.
        this.path = new ArrayList<>();

        for (Point point : path) {
            this.path.add(new Point(point));
        }

        this.onPositionChanged = onPositionChanged;
        this.onFinished = onFinished;

        currentStep = 0;

        if (this.path.size() < 2) {

            finish();

            return;
        }

        Point origin = this.path.getFirst();

        running = true;

        stepStartTime = System.nanoTime();

        onPositionChanged.accept(
                new Point2D.Double(origin.x, origin.y)
        );

        timer.start();
    }

    // UPDATE ANIMATION

    /**
     * Updates the animation.
     */
    private void updateAnimation() {

        if (!running) return;

        if (currentStep >= path.size() - 1) {

            finish();

            return;
        }

        Point origin = path.get(currentStep);

        Point destination = path.get(currentStep + 1);

        // El índice currentStep identifica el tramo entre dos puntos
        // consecutivos.
        // La diferencia de nanoTime se convierte de nanosegundos a
        // milisegundos.
        // Dividir por STEP_DURATION obtiene la fracción de recorrido
        // completada.
        // Math.min limita el valor a uno cuando la actualización llega con
        // retraso.
        // El progreso se calcula con el tiempo real transcurrido desde el inicio del segmento.
        // No depende de que el temporizador entregue todos los fotogramas a intervalos idénticos.
        double elapsed =
                (System.nanoTime() - stepStartTime)
                        / 1_000_000.0;

        double progress = Math.min(
                1.0,
                elapsed / STEP_DURATION
        );

        // La interpolación calcula las coordenadas horizontal y vertical entre
        // origen y destino.
        // Point2D.Double permite conservar posiciones intermedias no enteras.
        // El callback de posición recibe una nueva coordenada si está
        // registrado.
        // Al completar un tramo se aumenta el índice y se reinicia su
        // referencia temporal.
        // La interpolación suavizada modifica la velocidad a lo largo de cada tramo.
        // Las coordenadas decimales permiten representar posiciones intermedias entre casillas.
        double smoothProgress = ease(progress);

        double x = origin.x
                + (destination.x - origin.x)
                * smoothProgress;

        double y = origin.y
                + (destination.y - origin.y)
                * smoothProgress;

        if (onPositionChanged != null) {

            onPositionChanged.accept(
                    new Point2D.Double(x, y)
            );
        }

        if (progress >= 1.0) {

            currentStep++;

            stepStartTime = System.nanoTime();

            if (currentStep >= path.size() - 1) {
                finish();
            }
        }
    }

    // SMOOTH STEP

    /**
     * Returns the result of the ease operation.
     *
     * @param progress progress (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private double ease(double progress) {

        // La función smoothstep tiene pendiente nula en los extremos del
        // intervalo.
        // Esto suaviza la salida y la llegada respecto a una interpolación
        // lineal.
        // La posición final sigue correspondiendo al destino cuando el
        // progreso alcanza uno.
        // La función smoothstep tiene pendiente nula en ambos extremos del intervalo.
        // Esto produce una aceleración y una desaceleración gradual en cada segmento.
        return progress * progress
                * (3.0 - 2.0 * progress);
    }

    // FINISH ANIMATION

    /**
     * Finishes the value or state handled by this method.
     */
    private void finish() {

        timer.stop();

        running = false;

        // finish detiene el temporizador y desactiva el indicador running.
        // Se guardan temporalmente las referencias necesarias para notificar
        // la finalización y se liberan los callbacks antes de invocarla. stop
        // cancela el recorrido sin ejecutar el callback de finalización y
        // limpia sus referencias. isRunning expone si la animación sigue
        // activa.
        // Se guarda el callback y se limpian las referencias antes de ejecutarlo.
        // Así, el callback puede iniciar otra animación sin que esta limpieza borre su estado.
        Runnable callback = onFinished;

        onFinished = null;
        onPositionChanged = null;

        if (callback != null) {
            callback.run();
        }
    }

    // CANCEL ANIMATION

    /**
     * Stops the value or state handled by this method.
     */
    public void stop() {

        timer.stop();

        running = false;

        currentStep = 0;

        path = List.of();

        onFinished = null;
        onPositionChanged = null;
    }

    /**
     * Reports whether running applies.
     * Reads <code>running</code>.
     *
     * @return whether running applies
     */
    public boolean isRunning() {

        return running;
    }
}