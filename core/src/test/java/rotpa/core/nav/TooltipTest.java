package rotpa.core.nav;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import rotpa.contracts.speech.SpeechPipeline;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;

// A control's tooltip is read after its readout when focus lands on it and
// tooltips are read; never what the readout said already; nothing when off.
class TooltipTest {
    private final List<String> spoken = new ArrayList<String>();

    @AfterEach
    void restore() {
        GraphNavigator.readTooltips = () -> true;
    }

    private GraphNavigator attached() {
        SpeechPipeline pipeline = new SpeechPipeline();
        pipeline.setTap((text, interrupt, source) -> spoken.add(text));
        GraphNavigator nav = new GraphNavigator(pipeline);
        nav.attach(new AccessScreen() {
            @Override
            public String key() {
                return "t";
            }

            @Override
            public boolean isActive() {
                return true;
            }

            @Override
            public void build(GraphBuilder b) {
                NodeVtable a = new NodeVtable();
                a.announcements = Arrays.asList(NodeAnnouncement.of("Backup"),
                        NodeAnnouncement.kinded(() -> "Saves a backup every few turns", AnnouncementKinds.TOOLTIP));
                a.tooltip = () -> Arrays.asList("Saves a backup every few turns", "Default value: 5");
                b.addItem(ControlId.structural("a"), a);
                NodeVtable c = new NodeVtable();
                c.announcements = Arrays.asList(NodeAnnouncement.of("Scanner"));
                c.details = () -> Arrays.asList("Scanner", "Shows nearby ships");
                b.addItem(ControlId.structural("c"), c);
            }
        });
        nav.ensureFocus();
        return nav;
    }

    @Test
    void theTooltipFollowsTheReadoutWithoutRepeatingIt() {
        GraphNavigator nav = attached();
        assertEquals(Arrays.asList("Backup, Saves a backup every few turns", "Default value: 5"), spoken);
        spoken.clear();
        nav.onAction(NavAction.DOWN);
        nav.ensureFocus();
        // No tooltip of its own: its details, the repeat of its label left out.
        assertEquals(Arrays.asList("Scanner", "Shows nearby ships"), spoken);
    }

    @Test
    void theUsageHintComesAfterTheTooltipInSpeechAndInTheBuffer() {
        SpeechPipeline pipeline = new SpeechPipeline();
        pipeline.setTap((text, interrupt, source) -> spoken.add(text));
        GraphNavigator nav = new GraphNavigator(pipeline);
        nav.attach(new AccessScreen() {
            @Override
            public String key() {
                return "h";
            }

            @Override
            public boolean isActive() {
                return true;
            }

            @Override
            public void build(GraphBuilder b) {
                NodeVtable a = new NodeVtable();
                a.announcements = Arrays.asList(NodeAnnouncement.of("Flag"),
                        NodeAnnouncement.kinded(() -> "Backslash: previous colour", AnnouncementKinds.HINT));
                a.tooltip = () -> Arrays.asList("Marks the system on the map");
                a.details = () -> Arrays.asList("Backslash: previous colour");
                b.addItem(ControlId.structural("a"), a);
            }
        });
        nav.ensureFocus();
        assertEquals(Arrays.asList("Flag", "Marks the system on the map", "Backslash: previous colour"), spoken);
        assertEquals(Arrays.asList("Flag", "Marks the system on the map", "Backslash: previous colour"),
                rotpa.core.buffers.NodeLines.lines(nav.focusedNode()));
    }

    @Test
    void tooltipsOffReadsTheReadoutOnly() {
        GraphNavigator.readTooltips = () -> false;
        attached();
        assertEquals(Arrays.asList("Backup, Saves a backup every few turns"), spoken);
    }
}
