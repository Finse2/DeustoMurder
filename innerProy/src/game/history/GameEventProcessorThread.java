package game.history;

import java.util.LinkedList;
import java.util.Queue;

/**
 * Represents the game event processor thread.
 * Extends <code>Thread</code>.
 */
public class GameEventProcessorThread extends Thread {
    /** Events stored as <code>Queue&lt;GameEvent&gt;</code>. */
    private final Queue<GameEvent> events;
    /** Running stored as <code>boolean</code>. */
    private boolean running = true;

    /**
     * Creates a new <code>GameEventProcessorThread</code>.
     */
    public GameEventProcessorThread() {
        events = new LinkedList<>();
        setName("GameEventProcessorThread");
    }

    // AÑADIR EVENTO

    /**
     * Adds the event.
     *
     * @param event event (<code>GameEvent</code>)
     */
    public void addEvent (GameEvent event) {
        synchronized (events) {
            // El procesador utiliza una cola LinkedList para conservar el orden de
            // incorporación de eventos.
            // El constructor asigna un nombre al hilo que facilita reconocerlo al
            // inspeccionar la ejecución.
            // El productor entrega los eventos mediante addEvent, sin ejecutar
            // directamente processEvent.
            // Las modificaciones de la cola se realizan dentro de un bloque
            // sincronizado sobre events. notifyAll avisa al hilo consumidor de que
            // puede haber trabajo pendiente.
            // El método processEvent de esta implementación escribe la
            // representación del evento en la salida estándar.
            // El productor añade el evento bajo el mismo monitor que utiliza el consumidor.
            // La notificación despierta al hilo cuando hay trabajo pendiente.
            events.add(event);
            events.notifyAll();
        }
    }

    /**
     * Processes the event.
     * Delegates to <code>System.out.println</code>.
     *
     * @param event event (<code>GameEvent</code>)
     */
    private void processEvent(GameEvent event) {

        System.out.println(
                "[EVENT PROCESSOR] " + event
        );
    }

    // DETENER HILO

    /**
     * Stops the processor.
     */
    public void stopProcessor() {

        synchronized (events) {

            running = false;

            events.notifyAll();
        }
    }

    // PROCESAR EVENTOS

    /**
     * Runs the task implemented by this object.
     */
    @Override
    public void run() {
        while (true) {
            GameEvent event;
            synchronized (events) {
                // El consumidor entra en espera únicamente mientras la cola esté vacía
                // y el estado running permita continuar. wait libera el monitor, por
                // lo que otro hilo puede incorporar eventos durante la espera.
                // La condición se comprueba con while para volver a evaluarla después
                // de cada despertar.
                // Si se produce una interrupción durante la espera, se recupera el
                // indicador de interrupción y finaliza el método run. stopProcessor
                // cambia running dentro del mismo monitor y notifica a los hilos que
                // puedan estar esperando.
                // El consumidor espera mientras la cola esté vacía y el procesamiento siga activo.
                // La espera libera el monitor para que otros hilos puedan introducir nuevos eventos.
                while(events.isEmpty() && running) {
                    try {
                        events.wait();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
                // La petición normal de parada no descarta automáticamente los eventos
                // pendientes.
                // El consumidor termina cuando running es falso y ya no queda ningún
                // elemento. poll extrae el siguiente evento de la cola mientras se
                // mantiene el monitor.
                // El procesamiento propiamente dicho se efectúa después de abandonar
                // el bloque sincronizado, evitando mantener el bloqueo durante la
                // escritura en consola.
                // El ciclo vuelve entonces a consultar el estado de la cola.
                // Esta separación permite a los productores añadir eventos mientras se
                // procesa el anterior.
                // Si el consumidor es interrumpido mientras espera, esa salida es
                // distinta de la parada normal que vacía la cola.
                // La variable running se consulta bajo el monitor de events.
                // La petición de parada no descarta los eventos que ya estaban en la cola.
                // El hilo termina cuando está detenido y no quedan eventos por procesar.
                if (!running && events.isEmpty()) {
                    return;
                }

                event = events.poll();
            }

            // Procesamos fuera del bloque synchronized

            processEvent(event);
        }
    }
}
