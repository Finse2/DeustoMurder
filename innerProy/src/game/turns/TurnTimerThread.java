package game.turns;

import game.core.Game;

import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Cuenta atrás de un único turno. Cada turno debe crear su propio temporizador.
 * Espera sin consumir CPU, admite pausa/reanudación y solo avisa una vez al expirar.
 */
public class TurnTimerThread extends Thread {

    /** Second nanos stored as <code>long</code>. */
    private static final long SECOND_NANOS = TimeUnit.SECONDS.toNanos(1);

    /** On tick stored as <code>Consumer&lt;Integer&gt;</code>. */
    private final Consumer<Integer> onTick;
    /** On expired stored as <code>Runnable</code>. */
    private final Runnable onExpired;
    /** Remaining seconds stored as <code>int</code>. */
    private int remainingSeconds;
    /** Paused stored as <code>boolean</code>. */
    private boolean paused;
    /** Stopped stored as <code>boolean</code>. */
    private boolean stopped;
    /** Next tick nanos stored as <code>long</code>. */
    private long nextTickNanos;

    /** Compatibilidad con las llamadas anteriores. */
    public TurnTimerThread(Game game, int seconds) {
        this(seconds, remaining -> {}, Objects.requireNonNull(game)::nextTurn);
    }

    /**
     * Creates a new <code>TurnTimerThread</code>.
     *
     * @param seconds seconds (<code>int</code>)
     * @param onTick on tick (<code>Consumer&lt;Integer&gt;</code>)
     * @param onExpired on expired (<code>Runnable</code>)
     */
    public TurnTimerThread(int seconds, Consumer<Integer> onTick, Runnable onExpired) {
        if (seconds <= 0) throw new IllegalArgumentException("Seconds must be positive");
        this.remainingSeconds = seconds;
        this.onTick = Objects.requireNonNull(onTick);
        this.onExpired = Objects.requireNonNull(onExpired);
        setName("TurnTimerThread");
        setDaemon(true);
    }

    /**
     * Runs the task implemented by this object.
     */
    @Override
    public void run() {
        try {
            synchronized (this) {
                if (stopped) return;
                // El constructor exige un número positivo de segundos y dos callbacks
                // no nulos.
                // El hilo se configura como daemon para que no mantenga por sí solo el
                // proceso en ejecución.
                // La primera notificación comunica el tiempo inicial antes de comenzar
                // la espera.
                // Se utiliza un reloj monotónico para medir intervalos independientemente de cambios en la hora del sistema.
                nextTickNanos = System.nanoTime() + SECOND_NANOS;
            }
            notifyTick(getRemainingSeconds());

            while (true) {
                int remaining;
                boolean expired;

                synchronized (this) {
                    // El monitor del propio hilo protege los indicadores y el tiempo
                    // restante.
                    // La espera durante una pausa libera el monitor hasta que otra
                    // operación notifique un cambio. timedWait se utiliza cuando todavía
                    // no se ha alcanzado el siguiente instante de descuento.
                    // Se vuelve a calcular el tiempo al despertar.
                    // Las operaciones que cambian el estado llaman a notifyAll para que el
                    // hilo vuelva a evaluar sus condiciones de espera.
                    // El hilo permanece esperando durante la pausa en vez de consultar continuamente el estado.
                    // La condición se vuelve a comprobar al despertar, incluso tras un despertar espontáneo.
                    while (paused && !stopped) wait();
                    if (stopped) return;

                    long timeLeft = nextTickNanos - System.nanoTime();
                    if (timeLeft > 0) {
                        TimeUnit.NANOSECONDS.timedWait(this, timeLeft);
                        continue;
                    }

                    // El reloj monotónico nanoTime evita depender de modificaciones de la
                    // hora del sistema.
                    // Si el hilo despierta tarde, se calcula cuántos segundos han
                    // transcurrido desde el instante previsto.
                    // El descuento se limita al tiempo restante y el siguiente vencimiento
                    // se actualiza según los intervalos completos.
                    // Si el hilo se despierta tarde, se contabilizan los segundos que ya han transcurrido.
                    // Así se evita acumular retraso en la cuenta atrás a causa de la planificación del sistema.
                    long passedTicks = 1 + (-timeLeft / SECOND_NANOS);
                    remainingSeconds -= (int) Math.min(passedTicks, remainingSeconds);
                    nextTickNanos += passedTicks * SECOND_NANOS;
                    remaining = remainingSeconds;
                    expired = remaining == 0;
                    if (expired) stopped = true;
                }

                // Los callbacks se ejecutan fuera del bloque sincronizado que
                // actualiza el contador.
                // Cuando llega a cero se marca el hilo como detenido antes de avisar
                // de la expiración.
                // El callback onExpired se ejecuta una vez y el método run termina.
                // Una interrupción restaura el estado de interrupción del hilo.
                // Los callbacks se ejecutan fuera del bloque sincronizado.
                // Esto evita mantener ocupado el monitor mientras se notifica a otros componentes.
                notifyTick(remaining);
                if (expired) {
                    onExpired.run();
                    return;
                }
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Notifies the tick.
     * Delegates to <code>onTick.accept</code>.
     *
     * @param seconds seconds (<code>int</code>)
     */
    private void notifyTick(int seconds) {
        onTick.accept(seconds);

    }

    /**
     * Pauses the timer.
     * Execution is synchronized on the method's monitor.
     */
    public synchronized void pauseTimer() {
        if (stopped || paused) return;
        paused = true;
        notifyAll();
    }

    /**
     * Resumes the timer.
     * Execution is synchronized on the method's monitor.
     */
    public synchronized void resumeTimer() {
        if (stopped || !paused) return;
        paused = false;
        // Al reanudar se programa un nuevo intervalo completo de un segundo.
        // Las llamadas de pausa y reanudación que no corresponden al estado
        // actual se ignoran. stopTimer marca el estado detenido, despierta las
        // esperas e interrumpe el hilo.
        // Las consultas sincronizadas exponen la pausa y el tiempo restante.
        // Al reanudar se programa un nuevo intervalo completo de un segundo.
        // El tiempo transcurrido durante la pausa no se resta del contador.
        nextTickNanos = System.nanoTime() + SECOND_NANOS;
        notifyAll();
    }

    /**
     * Stops the timer.
     * Execution is synchronized on the method's monitor.
     */
    public synchronized void stopTimer() {
        if (stopped) return;
        stopped = true;
        notifyAll();
        interrupt();
    }

    /**
     * Reports whether paused applies.
     * Reads <code>paused</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return whether paused applies
     */
    public synchronized boolean isPaused() {
        return paused;
    }

    /**
     * Returns the remaining seconds.
     * Reads <code>remainingSeconds</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the remaining seconds
     */
    public synchronized int getRemainingSeconds() {
        return remainingSeconds;
    }
}
