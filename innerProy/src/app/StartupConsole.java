package app;

import java.io.PrintStream;
import java.util.Locale;
import java.util.logging.*;

final class StartupConsole implements AutoCloseable {
    private static final Object LOCK = new Object();
    private static final PrintStream OUT = System.out;
    private static final boolean ANIMATE = Boolean.parseBoolean(System.getProperty("deusto.console.animate", "true"));
    private static final boolean VERBOSE = Boolean.getBoolean("deusto.console.verbose");
    private static final boolean UNICODE_BAR = OUT.charset().newEncoder().canEncode("\u2588\u2591");
    private static final int TOTAL_STAGES = 4, BAR_WIDTH = 32;
    private static final long FRAME_MS = 60;
    private static StartupConsole activeConsole;
    private final long startedAt = System.nanoTime();
    private final Thread animation;
    private long stageStartedAt = startedAt;
    private int completed, shown, lastWidth;
    private String stage = "Boot sequence started";
    private String lastFrame = "";
    private boolean stageActive, closed, welcomed, lineVisible;

    StartupConsole() {
        animation = new Thread(this::animate, "Deusto-Boot-Progress");
        animation.setDaemon(true);
        synchronized (LOCK) {
            activeConsole = this;
            configureLogging();
            OUT.println();
            OUT.println("  +-------------------------------------------------------------+");
            OUT.println("  | DEUSTO MURDER  /  THE DARK INVESTIGATION  /  BOOT SEQUENCE   |");
            OUT.println("  +-------------------------------------------------------------+");
            OUT.println();
            render(true);
        }
        if (ANIMATE) animation.start();
    }

    void stage(String next) {
        synchronized (LOCK) {
            if (closed || welcomed) return;
            stage = next;
            stageStartedAt = System.nanoTime();
            stageActive = true;
            render(true);
        }
    }

    void done(String message) {
        synchronized (LOCK) {
            if (closed || welcomed || completed >= TOTAL_STAGES) return;
            completed = Math.min(TOTAL_STAGES, completed + 1);
            stageActive = false;
            stage = message;
            shown = Math.max(shown, Math.min(99, confirmedProgress()));
            render(true);
        }
    }

    private int confirmedProgress() {
        return completed * 100 / TOTAL_STAGES;
    }

    private int estimateProgress() {
        int base = confirmedProgress();
        if (!ANIMATE || !stageActive || completed >= TOTAL_STAGES) return Math.min(99, base);
        int next = (completed + 1) * 100 / TOTAL_STAGES;
        double elapsed = secondsSince(stageStartedAt);
        double timeConstant = completed == 1 ? 2.4 : 0.8;
        int estimated = base + (int) ((next - base) * (1 - Math.exp(-elapsed / timeConstant)));
        return Math.min(next - 1, estimated);
    }

    private void animate() {
        while (!Thread.currentThread().isInterrupted()) {
            synchronized (LOCK) {
                if (closed || welcomed) return;
                shown = Math.max(shown, estimateProgress());
                render(false);
            }
            try {
                Thread.sleep(FRAME_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private void render(boolean force) {
        int filled = shown * BAR_WIDTH / 100;
        String bar = (UNICODE_BAR ? "\u2588" : "#").repeat(filled)
                + (UNICODE_BAR ? "\u2591" : "-").repeat(BAR_WIDTH - filled);
        String label = stage.replaceAll("[\\r\\n]", " ");
        if (label.length() > 49) label = label.substring(0, 46) + "...";
        else if (stageActive) label += "...";
        String frame = String.format(Locale.ROOT, "  [%s] %3d%%  %s", bar, shown, label);
        if (!force && frame.equals(lastFrame)) return;
        if (ANIMATE) {
            OUT.print("\r" + frame + " ".repeat(Math.max(0, lastWidth - frame.length())));
            lastWidth = frame.length();
            lineVisible = true;
        } else {
            OUT.println(frame);
        }
        lastFrame = frame;
        OUT.flush();
    }

    private void finishLine() {
        if (lineVisible) OUT.println();
        lineVisible = false;
        lastWidth = 0;
        lastFrame = "";
        OUT.flush();
    }

    private void clearLine() {
        if (!lineVisible) return;
        OUT.print("\r" + " ".repeat(lastWidth) + "\r");
        lineVisible = false;
        lastWidth = 0;
        lastFrame = "";
        OUT.flush();
    }

    private static double secondsSince(long start) {
        return (System.nanoTime() - start) / 1_000_000_000.0;
    }

    void welcome() {
        synchronized (LOCK) {
            if (closed || welcomed || completed != TOTAL_STAGES || stageActive) return;
            welcomed = true;
            animation.interrupt();
            stage = "Investigation systems online";
            shown = 100;
            render(true);
            finishLine();
            if (activeConsole == this) activeConsole = null;
            OUT.printf(Locale.ROOT, "\n  [ READY ] Initialization completed in %.2f s.%n", secondsSince(startedAt));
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
            OUT.println();
            OUT.flush();
        }
    }

    @Override public void close() {
        synchronized (LOCK) {
            if (closed) return;
            closed = true;
            animation.interrupt();
            if (!welcomed) {
                finishLine();
                OUT.printf(Locale.ROOT, "  [ STOPPED ] Boot interrupted. Completed stages: %d/%d (%d%% confirmed).%n",
                        completed, TOTAL_STAGES, confirmedProgress());
            }
            if (activeConsole == this) activeConsole = null;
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
            synchronized (LOCK) {
                StartupConsole console = activeConsole;
                if (console != null && !VERBOSE && !important) return;
                if (console != null) console.clearLine();
                PrintStream destination = important ? System.err : OUT;
                String source = record.getLoggerName();
                if (source == null) source = "DeustoMurder";
                destination.printf("  [%s] %s: %s%n", record.getLevel().getName(), source,
                        formatter.formatMessage(record));
                if (record.getThrown() != null) record.getThrown().printStackTrace(destination);
                destination.flush();
                if (console != null && ANIMATE) console.render(true);
            }
        }
        @Override public void flush() { OUT.flush(); System.err.flush(); }
        @Override public void close() { flush(); }
    }
}
