package rotpa.core.nav;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import rotpa.contracts.speech.SpeechPipeline;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;

// The mouse-button keys: a control with onClick takes every button and
// modifier; one without falls back to activate (plain left) and secondary
// (plain right). onFocus runs when focus lands, by key or by the game.
class ClickTest {
    private final List<String> calls = new ArrayList<String>();

    private AccessScreen screen(final boolean withClick) {
        return new AccessScreen() {
            @Override
            public String key() {
                return "s";
            }

            @Override
            public boolean isActive() {
                return true;
            }

            @Override
            public void build(GraphBuilder b) {
                for (final String name : Arrays.asList("a", "b")) {
                    NodeVtable vt = new NodeVtable();
                    vt.announcements = Arrays.asList(NodeAnnouncement.of(name));
                    vt.onActivate = () -> calls.add("activate " + name);
                    vt.onSecondary = () -> calls.add("secondary " + name);
                    vt.onFocus = () -> calls.add("focus " + name);
                    if (withClick) {
                        vt.onClick = (button, mods) -> calls.add("click " + name + " " + button + " " + mods);
                    }
                    b.addItem(ControlId.structural(name), vt);
                }
            }
        };
    }

    private GraphNavigator attached(boolean withClick) {
        GraphNavigator nav = new GraphNavigator(new SpeechPipeline());
        nav.attach(screen(withClick));
        nav.ensureFocus();
        return nav;
    }

    @Test
    void onClickTakesEveryButtonAndModifier() {
        GraphNavigator nav = attached(true);
        assertTrue(nav.click(1, 0));
        assertTrue(nav.click(2, 128));
        assertTrue(nav.click(3, 64));
        assertEquals(Arrays.asList("focus a", "click a 1 0", "click a 2 128", "click a 3 64"), calls);
        assertTrue(nav.wouldClick(2, 0));
    }

    @Test
    void withoutOnClickPlainLeftActivatesAndPlainRightIsSecondary() {
        GraphNavigator nav = attached(false);
        nav.click(1, 0);
        nav.click(3, 0);
        nav.click(1, 128); // Ctrl+Enter: nothing to send it to
        assertEquals(Arrays.asList("focus a", "activate a", "secondary a"), calls);
        assertTrue(nav.wouldClick(1, 0));
        assertFalse(nav.wouldClick(2, 0));
        assertFalse(nav.wouldClick(1, 128));
    }

    @Test
    void focusLandingRunsOnFocus() {
        GraphNavigator nav = attached(false);
        nav.onAction(NavAction.DOWN);
        nav.ensureFocus();
        assertEquals(Arrays.asList("focus a", "focus b"), calls);
    }
}
