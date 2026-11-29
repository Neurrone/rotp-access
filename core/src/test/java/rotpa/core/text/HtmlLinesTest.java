package rotpa.core.text;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.Collections;

import org.junit.jupiter.api.Test;

class HtmlLinesTest {
    @Test
    void breaksOnLineTagsAndDropsBlankLines() {
        assertEquals(Arrays.asList("Galaxy Shape", "The shape of the galaxy."),
                HtmlLines.lines("<html><b>Galaxy Shape</b><br><br>The shape of the galaxy.</html>"));
    }

    @Test
    void bareEntitiesWithoutSemicolonAreSpaces() {
        // IParam.labelFormat / defaultValueHelp write "&nbsp " and "&emsp".
        assertEquals(Collections.singletonList("Default Value: 5 (set with Middle Click)"),
                HtmlLines.lines("<b>Default Value:</b>&nbsp 5&ensp<i>(set with Middle Click)</i>"));
    }

    @Test
    void definitionListsBreakPerTerm() {
        // ParamButtonHelp.helpLine.
        assertEquals(Arrays.asList("Shift ( Apply )", "Saves and stays open."),
                HtmlLines.lines("<dl><dt>Shift&nbsp <b>( Apply )</b></dt><dd>Saves and stays open.</dd></dl>"));
    }

    @Test
    void separatorsSplitSections() {
        String sep = "<div style=\" height: 5px; font-size:0; \"></div>";
        assertEquals(Arrays.asList("Help", "Selected: Yes"), HtmlLines.lines("Help" + sep + "Selected: Yes"));
    }

    @Test
    void nullAndEmptyGiveNoLines() {
        assertEquals(Collections.emptyList(), HtmlLines.lines(null));
        assertEquals(Collections.emptyList(), HtmlLines.lines("<html></html>"));
        assertEquals("a b", HtmlLines.flat("a<br>b"));
    }
}
