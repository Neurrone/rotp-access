package rotpa.core.input;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The mod's own keys, in registration order (which is the key help's order
 * within a group). A key press resolves to the action whose chord matches
 * its modifiers exactly (a named key beats the digits family): Alt+Up is the
 * section jump, Up the plain move, and Shift+Up only what binds it. No match = not ours; the press falls through to
 * the game.
 *
 * <p>Contexts may share a chord: the arrows move the map cursor on the map and
 * the focus in a list. Two actions may bind the same chord when at least one
 * of them states its context ({@link InputAction#when}); a press then goes to
 * the first such scoped action whose context holds, else to the unscoped one.
 * Two unscoped actions on one chord are a conflict.</p>
 */
public final class InputRegistry {
    private final List<InputAction> actions = new ArrayList<InputAction>();

    public InputAction register(InputAction action) {
        for (InputAction existing : actions) {
            if (existing.id.equals(action.id)) {
                throw new IllegalArgumentException("input action registered twice: " + action.id);
            }
            if (action.hasCondition() || existing.hasCondition()) {
                continue; // scoped: the context decides at the press
            }
            for (KeyChord mine : action.allChords()) {
                for (KeyChord theirs : existing.allChords()) {
                    if (mine.sameChord(theirs)) {
                        throw new IllegalArgumentException(
                                "chord of " + action.id + " is already bound to " + existing.id);
                    }
                }
            }
        }
        actions.add(action);
        return action;
    }

    /** The action with this id, or null. */
    public InputAction find(String id) {
        for (InputAction action : actions) {
            if (action.id.equals(id)) {
                return action;
            }
        }
        return null;
    }

    public List<InputAction> actions() {
        return Collections.unmodifiableList(actions);
    }

    /** digit: the pressed key's digit index (0 for "1"), or -1 for a non-digit key. */
    public InputAction match(int keycode, int digit, boolean shift, boolean ctrl, boolean alt) {
        int bestScore = -1;
        List<InputAction> tied = new ArrayList<InputAction>();
        for (InputAction action : actions) {
            for (KeyChord chord : action.allChords()) {
                if (!chord.matches(keycode, digit, shift, ctrl, alt)) {
                    continue;
                }
                if (chord.specificity() > bestScore) {
                    bestScore = chord.specificity();
                    tied.clear();
                }
                if (chord.specificity() == bestScore && !tied.contains(action)) {
                    tied.add(action);
                }
            }
        }
        if (tied.size() <= 1) {
            return tied.isEmpty() ? null : tied.get(0);
        }
        // A shared chord: the first scoped action whose context holds, else the
        // unscoped one, else the first (unavailable: the press yields to the game).
        InputAction unscoped = null;
        for (InputAction action : tied) {
            if (!action.hasCondition()) {
                if (unscoped == null) {
                    unscoped = action;
                }
            } else if (action.isAvailable()) {
                return action;
            }
        }
        return unscoped != null ? unscoped : tied.get(0);
    }
}
