package utils;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Shared application error log on top of <code>java.util.logging</code>.
 * Errors keep their full stack trace. In the game, <code>app.StartupConsole</code>
 * installs the root handler that prints them; elsewhere (tests, tools) the default
 * console handler uses the same <code>[SEVERE] source.Class: message</code> style.
 */
public final class AppLog {

    private static final String FORMAT_PROPERTY = "java.util.logging.SimpleFormatter.format";

    static {
        // Respect an explicit logging configuration; otherwise use one header line per record.
        if (System.getProperty(FORMAT_PROPERTY) == null
                && System.getProperty("java.util.logging.config.file") == null
                && System.getProperty("java.util.logging.config.class") == null) {
            System.setProperty(FORMAT_PROPERTY, "[%4$s] %3$s: %5$s%6$s%n");
        }
    }

    private AppLog() {
    }

    /**
     * Logs an error together with its stack trace.
     *
     * @param source class that reports the error (<code>Class&lt;?&gt;</code>)
     * @param message what could not be done (<code>String</code>)
     * @param failure cause of the error (<code>Throwable</code>)
     */
    public static void error(Class<?> source, String message, Throwable failure) {
        Logger.getLogger(source.getName()).log(Level.SEVERE, message, failure);
    }
}
