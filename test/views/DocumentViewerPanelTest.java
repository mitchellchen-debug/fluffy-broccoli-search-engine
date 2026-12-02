package views;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.awt.GraphicsEnvironment;
import javax.swing.SwingUtilities;
import models.Document;
import models.Query;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DocumentViewerPanelTest {

    private DocumentViewerPanel panel;

    @BeforeEach
    void setUp() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless(), "needs a display");
        SwingUtilities.invokeAndWait(() -> panel = new DocumentViewerPanel());
    }

    private void waitForGui() throws Exception {
        SwingUtilities.invokeAndWait(() -> { });
    }

    @Test
    void loadsDocumentAndShowsItsMatchCount() throws Exception {
        Document document = new Document("Notes", "Computer notes. COMPUTER again.");

        SwingUtilities.invokeAndWait(() -> panel.showDocument(document, new Query("computer")));
        waitForGui();
        Thread.sleep(100);
        waitForGui();

        assertEquals(document, panel.getDisplayedDocument());
        assertEquals(2, panel.getMatchCount());
        assertEquals(1, panel.getCurrentMatch());
        assertEquals(2, panel.getTextArea().getHighlighter().getHighlights().length);
    }

    @Test
    void navigationWrapsInBothDirections() throws Exception {
        Document document = new Document("Notes", "x computer y computer z");

        SwingUtilities.invokeAndWait(() -> panel.showDocument(document, new Query("computer")));
        Thread.sleep(100);
        waitForGui();

        assertEquals(1, panel.getCurrentMatch());
        SwingUtilities.invokeAndWait(() -> panel.getPreviousButton().doClick());
        assertEquals(2, panel.getCurrentMatch());
        SwingUtilities.invokeAndWait(() -> panel.getNextButton().doClick());
        assertEquals(1, panel.getCurrentMatch());
    }

    @Test
    void noMatchesDisableNavigation() throws Exception {
        Document document = new Document("Notes", "Nothing matches.");

        SwingUtilities.invokeAndWait(() -> panel.showDocument(document, new Query("computer")));
        Thread.sleep(100);
        waitForGui();

        assertEquals(0, panel.getMatchCount());
        assertEquals(0, panel.getCurrentMatch());
        assertFalse(panel.getPreviousButton().isEnabled());
        assertFalse(panel.getNextButton().isEnabled());
    }

    @Test
    void newestSelectionWinsWhenDocumentsAreLoadedQuickly() throws Exception {
        Document first = new Document("A", "computer ".repeat(5000));
        Document second = new Document("B", "computer");

        SwingUtilities.invokeAndWait(() -> {
            panel.showDocument(first, new Query("computer"));
            panel.showDocument(second, new Query("computer"));
        });
        Thread.sleep(150);
        waitForGui();

        assertNotNull(panel.getDisplayedDocument());
        assertEquals("B", panel.getDisplayedDocument().getTitle());
        assertEquals(1, panel.getMatchCount());
    }
}
