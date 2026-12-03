package app;


import java.io.PrintStream;
import java.util.logging.*;


final class StartupConsole implements AutoCloseable {
    private static final Object LOCK = new Object();
    private static final PrintStream OUT = System.out;
    private static final boolean ANIMATE = Boolean.parseBoolean(System.getProperty("deusto.console.animate", "true"));
    private static final boolean VERBOSE = Boolean.getBoolean("deusto.console.verbose");
    private static volatile boolean booting;
    private volatile boolean running = true;
    private volatile String stage = "Preparing application context";
    private final Thread animation;
    private boolean closed;


    StartupConsole() {
        booting = true;
        configureLogging();
        synchronized (LOCK) {
            OUT.println();
            OUT.println("  +-------------------------------------------------------------+");
            OUT.println("  | DEUSTO MURDER  /  THE DARK INVESTIGATION  /  BOOT SEQUENCE   |");
            OUT.println("  +-------------------------------------------------------------+");
            OUT.println();
        }
        animation = new Thread(this::animate, "Deusto-Boot-Console");
        animation.setDaemon(true);
        if (ANIMATE) animation.start();
    }


    void stage(String next) {
        stage = next;
        if (!ANIMATE) synchronized (LOCK) { OUT.println("  [ ... ] " + next); }
    }


    void done(String message) {
        synchronized (LOCK) {
            clearLine();
            OUT.println("  [ OK  ] " + message);
        }
    }


    private void animate() {
        String[] glyphs = {"|", "/", "-", "\\"};
        int frame = 0;
        while (running) {
            synchronized (LOCK) {
                if (!running) break;
                OUT.printf("\r  [ %s   ] %-61s", glyphs[frame++ % glyphs.length], stage + "...");
                OUT.flush();
            }
            try { Thread.sleep(125); }
            catch (InterruptedException ignored) { break; }
        }
    }


    private static void clearLine() {
        if (ANIMATE && booting) OUT.print("\r" + " ".repeat(75) + "\r");
    }


    void welcome() {
        close();
        synchronized (LOCK) {
            OUT.println();
            OUT.println("                         W E L C O M E   T O");
            OUT.println("   ____  _____ _   _ ____ _____ ___     __  __ _   _ ____  ____  _____ ____");
            OUT.println("  |  _ \\| ____| | | / ___|_   _/ _ \\   |  \\/  | | | |  _ \\|  _ \\| ____|  _ \\");
            OUT.println("  | | | |  _| | | | \\___ \\ | || | | |  | |\\/| | | | | |_) | | | |  _| | |_) |");
            OUT.println("  | |_| | |___| |_| |___) || || |_| |  | |  | | |_| |  _ <| |_| | |___|  _ <");
            OUT.println("  |____/|_____|\\___/|____/ |_| \\___/   |_|  |_|\\___/|_| \\_\\____/|_____|_| \\_\\");
            OUT.println();
            OUT.println("                  T H E   D A R K   I N V E S T I G A T I O N");
            OUT.println("                      Every secret leaves a trace.");
            OUT.println();
            OUT.println("  [ READY ] Investigation systems online.");
            OUT.println();
        }
    }


    @Override public void close() {
        synchronized (LOCK) {
            if (closed) return;
            closed = true;
            running = false;
            animation.interrupt();
            clearLine();
            booting = false;
            OUT.flush();
        }
    }


    private static void configureLogging() {
        Logger root = Logger.getLogger("");
        boolean installed = false;
        for (Handler handler : root.getHandlers()) {
            if (handler instanceof StartupHandler) installed = true;
            else if (handler instanceof ConsoleHandler) {
                root.removeHandler(handler);
                handler.close();
            }
        }
        if (!installed) root.addHandler(new StartupHandler());
    }


    private static final class StartupHandler extends Handler {
        private final SimpleFormatter formatter = new SimpleFormatter();
        StartupHandler() { setLevel(Level.ALL); }
        @Override public void publish(LogRecord record) {
            if (!isLoggable(record)) return;
            boolean important = record.getLevel().intValue() >= Level.WARNING.intValue();
            if (booting && !VERBOSE && !important) return;
            synchronized (LOCK) {
                clearLine();
                PrintStream destination = important ? System.err : OUT;
                String source = record.getLoggerName();
                if (source == null) source = "DeustoMurder";
                destination.printf("  [%s] %s: %s%n", record.getLevel().getName(), source,
                        formatter.formatMessage(record));
                if (record.getThrown() != null) record.getThrown().printStackTrace(destination);
                destination.flush();
            }
        }
        @Override public void flush() { OUT.flush(); System.err.flush(); }
        @Override public void close() { flush(); }
    }
}
