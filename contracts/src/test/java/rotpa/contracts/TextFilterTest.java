package rotpa.contracts;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import rotpa.contracts.speech.TextFilter;

class TextFilterTest {
    @Test
    void lineTagsBecomeLineBreaks() {
        assertEquals("Line one\nLine two", TextFilter.clean("Line one<br>Line two"));
        assertEquals("Title\nBody", TextFilter.clean("<h3>Title</h3><hr>Body"));
        assertEquals("Items:\nfirst\nsecond", TextFilter.clean("Items:<ul><li>first</li><li>second</li></ul>"));
    }

    @Test
    void inlineTagsAreDropped() {
        assertEquals("Very important text", TextFilter.clean("<b>Very</b> <i>important</i> <font color=red>text</font>"));
        assertEquals("centered", TextFilter.clean("<center>centered</center>"));
    }

    @Test
    void entitiesAreDecoded() {
        assertEquals("A & B", TextFilter.clean("A &amp; B"));
        assertEquals("tab here", TextFilter.clean("tab&emsp;here"));
        assertEquals("x < y", TextFilter.clean("x &lt; y"));
        assertEquals("é", TextFilter.clean("&#233;"));
    }

    @Test
    void proseAngleBracketsAndAmpersandsSurvive() {
        assertEquals("a < b and c > d", TextFilter.clean("a < b and c > d"));
        assertEquals("Fish & chips", TextFilter.clean("Fish & chips"));
        assertEquals("3 < 5", TextFilter.clean("3 < 5"));
    }

    @Test
    void whitespaceCollapses() {
        assertEquals("one two\nthree", TextFilter.clean("  one   two <br><br> three  "));
        assertEquals("", TextFilter.clean(null));
        assertEquals("", TextFilter.clean("<br>"));
    }

    @Test
    void substitutionTokensAreLeftForTheGame() {
        // The game replaces [my_empire] etc. before display; an unreplaced one
        // is a game-side bug the player should hear, not a tag to hide.
        assertEquals("Hello [my_empire]", TextFilter.clean("Hello [my_empire]"));
    }
}
