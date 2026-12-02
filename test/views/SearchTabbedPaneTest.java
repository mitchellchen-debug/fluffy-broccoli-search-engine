package views;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import controllers.SearchService;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import models.InMemoryDocumentStore;
import models.Query;
import models.SearchResult;
import org.junit.jupiter.api.Test;

import java.awt.BorderLayout;
import javax.swing.JComboBox;

class SearchTabbedPaneTest {

    @Test
    void closingTabRemovesItAndInterruptsItsSearch() throws Exception {
        CountDownLatch searchStarted = new CountDownLatch(1);
        CountDownLatch searchInterrupted = new CountDownLatch(1);
        CountDownLatch releaseSearch = new CountDownLatch(1);

        SearchService service = new SearchService(new InMemoryDocumentStore()) {
            @Override
            public List<SearchResult> search(
                    Query query, IntConsumer progress, BooleanSupplier cancelled) {
                searchStarted.countDown();
                try {
                    releaseSearch.await();
                } catch (InterruptedException e) {
                    searchInterrupted.countDown();
                    Thread.currentThread().interrupt();
                }
                return List.of();
            }
        };

        try {
            SearchTabbedPane[] tabs = new SearchTabbedPane[1];

            SwingUtilities.invokeAndWait(() -> {
                tabs[0] = new SearchTabbedPane(service);
                tabs[0].openSearch(new Query("computer"));
            });

            assertTrue(searchStarted.await(5, TimeUnit.SECONDS),
                    "The search worker should start");

            SwingUtilities.invokeAndWait(() -> {
                JPanel header = (JPanel) tabs[0].getTabComponentAt(0);
                JButton closeButton = (JButton) header.getComponent(1);
                closeButton.doClick();
                assertEquals(0, tabs[0].getTabCount());
            });

            assertTrue(searchInterrupted.await(5, TimeUnit.SECONDS),
                    "Closing the tab should interrupt its search");
        } finally {
            releaseSearch.countDown();
            service.shutdown();
        }
    }
    @Test
void dropDownShowsOnlySortedMatchesWithNoInitialSelection() throws Exception {
    InMemoryDocumentStore store = new InMemoryDocumentStore();
    store.put("Zebra", "My computer is on.");
    store.put("Banana", "I like fruit.");
    store.put("Apple", "I use a COMPUTER for class.");

    SearchService service = new SearchService(store);
    CountDownLatch resultsReady = new CountDownLatch(1);
    JComboBox<?>[] dropDown = new JComboBox<?>[1];

    try {
        SwingUtilities.invokeAndWait(() -> {
            SearchTab tab = new SearchTab(new Query("computer"));

            BorderLayout tabLayout = (BorderLayout) tab.getLayout();
            JPanel controls = (JPanel) tabLayout.getLayoutComponent(BorderLayout.NORTH);
            BorderLayout controlsLayout = (BorderLayout) controls.getLayout();
            dropDown[0] = (JComboBox<?>) controlsLayout.getLayoutComponent(BorderLayout.CENTER);

            dropDown[0].addPropertyChangeListener("enabled", event -> {
                if (Boolean.TRUE.equals(event.getNewValue())) {
                    resultsReady.countDown();
                }
            });

            tab.startSearch(service);
        });

        assertTrue(resultsReady.await(5, TimeUnit.SECONDS),
                "The results drop-down should become enabled");

        SwingUtilities.invokeAndWait(() -> {
            JComboBox<?> results = dropDown[0];

            assertEquals(2, results.getItemCount());
            assertEquals("Apple", ((SearchResult) results.getItemAt(0)).document().getTitle());
            assertEquals("Zebra", ((SearchResult) results.getItemAt(1)).document().getTitle());
            assertEquals(-1, results.getSelectedIndex());
        });
    } finally {
        service.shutdown();
    }
}
}