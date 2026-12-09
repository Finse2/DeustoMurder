package ui.tutorial;

import java.util.prefs.Preferences;
import java.util.prefs.BackingStoreException;

/** Dedicated tutorial preferences; never touches profile or match storage. */
public final class TutorialProgressStore {
    // Los capítulos se numeran desde cero hasta nueve.
    // El progreso de finalización se almacena en un entero que reserva un
    // bit para cada capítulo.
    // MASK conserva únicamente los diez bits utilizados por el formato
    // actual.
    // El campo chapter registra la posición de lectura y completed
    // registra los capítulos terminados.
    // Ambos valores se mantienen separados para poder volver a visitar un
    // capítulo sin perder los completados.
    // Se reserva un bit por capítulo para guardar su estado de finalización en un solo entero.
    // La máscara limita el valor almacenado a los diez capítulos que maneja esta versión.
    /** Mask stored as <code>int</code>. */
    private static final int MASK=(1<<10)-1;
    /** Preferences stored as <code>Preferences</code>. */
    private final Preferences preferences;
    /** Chapter stored as <code>int</code>. */
    private int chapter, completed;
    /**
     * Creates a new <code>TutorialProgressStore</code>.
     *
     * @param persistent persistent (<code>boolean</code>)
     */
    public TutorialProgressStore(boolean persistent){this(persistent?defaultNode():null);}
    // El constructor booleano selecciona un nodo de preferencias o el
    // funcionamiento sin persistencia.
    // El nodo predeterminado se encuentra en el espacio de preferencias de
    // la clase y utiliza el nombre handbook-v1.
    // Al cargar el capítulo se limita su valor al rango permitido.
    // Los bits almacenados fuera de ese rango se eliminan con MASK.
    // Si acceder a preferencias no está permitido o el nodo no es válido,
    // se desactiva la referencia persistente.
    // El objeto puede seguir conservando el progreso durante la sesión.
    // Al recuperar el progreso se limita el índice de capítulo y se eliminan bits ajenos al formato.
    // Si las preferencias no están disponibles, el objeto sigue funcionando con su estado en memoria.
    /**
     * Creates a new <code>TutorialProgressStore</code>.
     *
     * @param node node (<code>Preferences</code>)
     */
    public TutorialProgressStore(Preferences node){Preferences p=node;try{if(p!=null){chapter=Math.max(0,Math.min(9,p.getInt("chapter",0)));completed=p.getInt("completed",0)&MASK;}}catch(SecurityException|IllegalStateException e){p=null;}preferences=p;}
    /**
     * Returns the result of the default node operation.
     *
     * @return the resulting <code>Preferences</code> value
     */
    private static Preferences defaultNode(){try{return Preferences.userNodeForPackage(TutorialProgressStore.class).node("handbook-v1");}catch(SecurityException|IllegalStateException e){return null;}}
    /**
     * Returns the result of the chapter operation.
     * Reads <code>chapter</code>.
     *
     * @return the resulting <code>int</code> value
     */
    public int chapter(){return chapter;} /**
     * Reports whether complete applies.
     *
     * @param page page (<code>int</code>)
     * @return whether complete applies
     */
    public boolean isComplete(int page){return page>=0&&page<10&&(completed&(1<<page))!=0;} /**
     * Returns the result of <code>Integer.bitCount</code>.
     *
     * @return the resulting <code>int</code> value
     */
    public int completedCount(){return Integer.bitCount(completed);}
    /**
     * Performs the visit operation.
     *
     * @param page page (<code>int</code>)
     */
    public void visit(int page){if(page<0||page>=10)throw new IllegalArgumentException("Invalid chapter");chapter=page;write();}
    // isComplete comprueba el rango antes de consultar el bit
    // correspondiente. completedCount utiliza Integer.bitCount para contar
    // los capítulos marcados. visit solo cambia el capítulo actual y
    // solicita guardar los datos. complete combina el bit mediante OR, de
    // modo que marcar dos veces el mismo capítulo no aumenta el total.
    // reset pone los dos campos a cero. write conserva ambos enteros
    // cuando existe un nodo y tolera las excepciones de acceso previstas.
    // Marcar un capítulo utiliza una operación OR para conservar los demás capítulos completados.
    // Repetir la operación sobre un capítulo ya marcado no incrementa el total.
    /**
     * Completes the value or state handled by this method.
     *
     * @param page page (<code>int</code>)
     */
    public void complete(int page){if(page<0||page>=10)throw new IllegalArgumentException("Invalid chapter");completed|=1<<page;write();}
    /**
     * Resets the value or state handled by this method.
     */
    public void reset(){chapter=completed=0;write();}
    /**
     * Writes the value or state handled by this method.
     */
    private void write(){if(preferences!=null)try{preferences.putInt("chapter",chapter);preferences.putInt("completed",completed);}catch(SecurityException|IllegalStateException ignored){}}
    // flushAsync delega el volcado de preferencias en
    // CompletableFuture.runAsync.
    // De esta forma el llamador no tiene que esperar de manera síncrona al
    // guardado. flush realiza el volcado explícito cuando dispone de
    // preferencias.
    // Las excepciones de almacenamiento, seguridad y estado se capturan en
    // esa operación.
    // El modo sin persistencia omite tanto la escritura como el volcado.
    // La sincronización explícita de las preferencias puede ejecutarse fuera del hilo de interfaz.
    // Esto evita bloquear la interacción mientras el sistema escribe el progreso persistente.
    /**
     * Performs the flush async operation.
     */
    public void flushAsync(){if(preferences!=null)java.util.concurrent.CompletableFuture.runAsync(this::flush);}
    /**
     * Performs the flush operation.
     */
    public void flush(){if(preferences!=null)try{preferences.flush();}catch(BackingStoreException|SecurityException|IllegalStateException ignored){}}
}
