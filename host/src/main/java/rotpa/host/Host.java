package rotpa.host;

import java.awt.KeyboardFocusManager;
import java.awt.event.KeyEvent;

import javax.swing.SwingUtilities;
import javax.swing.Timer;

import rotpa.contracts.Dispatcher;
import rotpa.contracts.HostServices;
import rotpa.contracts.ModLog;
import rotpa.contracts.speech.SpeechPipeline;
import rotpa.contracts.util.LineLog;
import rotpa.host.dev.DevServer;

/**
 * The permanent host: owns the speech pipeline (native handle), the module
 * loader, the EDT pump and the key dispatcher, and the dev server. Everything
 * here survives a module reload; changing host code needs a game restart, so
 * keep it minimal.
 */
public final class Host implements HostServices {
    /** The pump period: how often the module ticks on the EDT. */
    private static final int PUMP_MS = 30;

    private final SpeechPipeline speech = new SpeechPipeline();
    private final LineLog speechLog = new LineLog(2000);
    private final LineLog logLog = new LineLog(2000);
    private final ModuleLoader loader = new ModuleLoader(this);
    private DevServer devServer;
    private boolean speechInitialized;
    private Timer pump;

    public void boot() {
        LogFile file = LogFile.current();
        ModLog.setSink(line -> {
            logLog.add(line);
            if (file != null) {
                file.write(line);
            }
        });
        speech.setTap((cleanText, interrupt, source) ->
                speechLog.add((interrupt ? "[interrupt] " : "[queue] ") + "[" + source + "] " + cleanText));
        if (System.getenv("ROTPA_NO_SPEECH") != null || Boolean.getBoolean("rotpa.nospeech")) {
            speech.setMuted(true);
            ModLog.info("speech muted (ROTPA_NO_SPEECH); the /speech tap still records every line");
        }
        boolean dev = "1".equals(System.getProperty("rotpa.dev")) || "1".equals(System.getenv("ROTPA_DEV"));
        if (dev) {
            devServer = new DevServer(loader, speechLog, logLog);
            devServer.start();
        }
        // Nothing touches the game, AWT focus or native speech until the
        // game's own UI exists (the end of RotPUI.init, on the main thread).
        Dispatcher.setReadyHook(() -> SwingUtilities.invokeLater(this::startOnEdt));
        ModLog.info("host booted (dev server " + (dev ? "on" : "off") + "); waiting for the game's UI");
    }

    private void startOnEdt() {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(this::dispatchKey);
        pump = new Timer(PUMP_MS, e -> Dispatcher.frame());
        pump.setCoalesce(true);
        pump.start();
        initSpeech();
        loader.reload();
        ModLog.info("pump and key dispatcher running on the EDT");
    }

    // Registered before the game's own hot-seat dispatcher, so it sees every
    // key first. Bare modifiers are never consumed: the game keeps its own
    // modifier state from them.
    private boolean dispatchKey(KeyEvent e) {
        int code = e.getKeyCode();
        if (code == KeyEvent.VK_SHIFT || code == KeyEvent.VK_CONTROL || code == KeyEvent.VK_ALT
                || code == KeyEvent.VK_ALT_GRAPH || code == KeyEvent.VK_META) {
            Dispatcher.keyEvent(e); // observed (Ctrl tap stops speech), never consumed
            return false;
        }
        return Dispatcher.keyEvent(e);
    }

    private void initSpeech() {
        if (speechInitialized) {
            return;
        }
        speechInitialized = true;
        PrismBackend backend = PrismBackend.tryCreate();
        if (backend != null) {
            speech.setBackend(backend);
        } else {
            ModLog.info("no speech backend; spoken lines reach the dev tap only");
        }
    }

    @Override
    public SpeechPipeline speech() {
        return speech;
    }

    @Override
    public int generation() {
        return loader.generation();
    }
}
