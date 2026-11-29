package rotpa.host;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * The mod's log on disk: rotp-access.log beside the agent jar (for a player,
 * the game's mods\rotp-access folder), so a failure in a launch with no
 * console (the launch4j EXE) is still on record. Each launch starts the file
 * afresh; the previous launch's log is kept as rotp-access.log.1.
 */
final class LogFile {
    private final Writer out;
    private static LogFile current;

    private LogFile(Writer out) {
        this.out = out;
    }

    /** The launch's log file, opened at agent start; null when it could not be opened. */
    static LogFile current() {
        return current;
    }

    /** The log beside the agent jar, or null when it cannot be written (said on stderr). */
    static LogFile open() {
        try {
            File jar = new File(LogFile.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            File dir = jar.getParentFile();
            File log = new File(dir, "rotp-access.log");
            File previous = new File(dir, "rotp-access.log.1");
            if (log.isFile()) {
                previous.delete();
                log.renameTo(previous);
            }
            Writer w = new OutputStreamWriter(new FileOutputStream(log, false), StandardCharsets.UTF_8);
            w.write("ROTP Access log, started " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date())
                    + System.lineSeparator());
            w.flush();
            current = new LogFile(w);
            return current;
        } catch (Exception e) {
            System.err.println("[rotp-access] ERROR: cannot open the log file beside the agent jar: " + e);
            return null;
        }
    }

    synchronized void write(String line) {
        try {
            out.write(line);
            out.write(System.lineSeparator());
            out.flush();
        } catch (IOException e) {
            System.err.println("[rotp-access] ERROR: writing the log file failed: " + e);
        }
    }
}
