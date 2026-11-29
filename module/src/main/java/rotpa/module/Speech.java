package rotpa.module;

import rotpa.contracts.speech.SpeechPipeline;

/**
 * This module generation's speech pipeline, for code with no other path to it
 * (a control's feedback). Installed at module load; a reload installs the new
 * generation's.
 */
public final class Speech {
    private Speech() {
    }

    private static SpeechPipeline pipeline;

    static void install(SpeechPipeline p) {
        pipeline = p;
    }

    /** Feedback to a key press: interrupts. */
    public static void say(String text) {
        pipeline.speak(text, true);
    }

    /** Queued behind whatever is being said. */
    public static void queue(String text) {
        pipeline.speak(text, false);
    }
}
