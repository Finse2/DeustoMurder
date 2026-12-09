package game.history;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Represents the game history writer thread.
 * Extends <code>Thread</code>.
 */
public class GameHistoryWriterThread extends Thread {
    /** History stored as <code>GameHistory</code>. */
    private final GameHistory history;
    /** Destination stored as <code>Path</code>. */
    private final Path destination;
    // El escritor recibe el historial que debe exportarse y la ruta de
    // destino.
    // Las referencias se guardan en campos finales al construir el hilo.
    // El nombre asignado permite distinguirlo de los demás hilos de la
    // aplicación.
    // El modificador volatile garantiza la visibilidad de la petición de
    // parada entre el hilo que la realiza y el que ejecuta run.
    // El indicador volatile permite que el hilo de escritura observe la petición de parada
    // realizada desde otro hilo, sin depender de una copia local del valor.
    /** Running stored as <code>boolean</code>. */
    private volatile boolean running = true;

    /**
     * Creates a new <code>GameHistoryWriterThread</code>.
     *
     * @param history history (<code>GameHistory</code>)
     * @param destination destination (<code>Path</code>)
     */
    public GameHistoryWriterThread(GameHistory history, Path destination) {
        this.history = history;
        this.destination = destination;

        setName("GameHistoryWriterThread");
    }

    /**
     * Runs the task implemented by this object.
     */
    @Override

    public void run() {
        try {
            while (running) {
                try {
                    // El ciclo periódico espera dos segundos antes de cada intento de
                    // exportación.
                    // La espera evita consultar continuamente el indicador de ejecución.
                    // Tras despertar se comprueba running de nuevo para evitar iniciar
                    // otro guardado periódico cuando se ha solicitado detenerlo.
                    // La operación de escritura delega el formato CSV en GameHistory.
                    // El historial y el destino son los mismos durante todo el ciclo.
                    // Los intervalos de exportación no dependen de la cantidad de eventos
                    // que se hayan registrado.
                    // La exportación periódica evita escribir el archivo en cada evento individual.
                    // El intervalo de espera permite agrupar cambios del historial de partida.
                    Thread.sleep(2000);
                    if (running) history.exportCSV(destination);
                } catch (InterruptedException interrupted) {
                    break;
                // Una interrupción de la espera provoca la salida del ciclo.
                // Una IOException durante una exportación periódica se comunica
                // mediante la salida de errores y permite continuar si running sigue
                // activo.
                // El bloque finally intenta guardar el historial al abandonar el
                // método run.
                // Si ese último guardado también falla, se informa con un mensaje
                // diferente al del guardado periódico.
                // Un error de escritura se registra sin cancelar automáticamente el bucle periódico.
                // La siguiente iteración puede volver a intentar guardar el historial.
                } catch (IOException error) {
                    System.err.println("Error saving history: " + error.getMessage());
                }
            }
        } finally {
            // Guardar también al cerrar; no perder los últimos eventos del turno.
            try {
                history.exportCSV(destination);
            } catch (IOException error) {
                System.err.println("Error saving final history: " + error.getMessage());
            }
        }
    }


    /**
     * Stops the writer.
     */
    public void stopWriter() {
        running = false;
        // stopWriter cambia primero el estado de ejecución para que el ciclo
        // no continúe.
        // La interrupción permite salir anticipadamente de Thread.sleep sin
        // esperar al próximo intervalo.
        // El guardado final se efectúa en el propio hilo escritor, no
        // directamente dentro de stopWriter.
        // La llamada de parada no realiza un join, por lo que no certifica por
        // sí sola que la exportación final haya terminado.
        // La interrupción permite salir de la espera sin aguardar al siguiente intervalo de exportación.
        // El bloque finally intenta guardar los últimos cambios antes de terminar el hilo.
        interrupt();
    }
}
