package controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import models.InMemoryDocumentStore;
import models.Query;
import models.SearchResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class SearchServiceTest {

    private static final Query Q = new Query("needle phrase");

    private final InMemoryDocumentStore store = new InMemoryDocumentStore();
    private final SearchService service = new SearchService(store, 4);

    @AfterEach
    void tearDown() {
        service.shutdown();
    }

    private static List<String> titles(List<SearchResult> results) {
        return results.stream().map(r -> r.document().getTitle()).toList();
    }

    /** Puts {@code count} documents of random lowercase text; every 3rd one contains "needle phrase". */
    private void fill(int count, int size) {
        Random random = new Random(42);
        for (int i = 0; i < count; i++) {
            char[] text = new char[size];
            for (int c = 0; c < size; c++) {
                int r = random.nextInt(27);
                text[c] = r == 26 ? ' ' : (char) ('a' + r);
            }
            if (i % 3 == 0) {
                "needle phrase".getChars(0, 13, text, (i * 37) % (size - 13));
            }
            store.put(String.format("doc-%03d", i), new String(text));
        }
    }

    @Test
    void returnsOnlyMatchingDocumentsSortedByTitleWithFirstSnippet() {
        store.put("b-doc", "see Computer Algorithms here");
        store.put("A-doc", "the computer algorithm, again computer algorithm");
        store.put("c-doc", "nothing");

        List<SearchResult> results = service.search(new Query("computer algorithm"));

        assertEquals(List.of("A-doc", "b-doc"), titles(results));
        assertEquals(4, results.get(0).firstMatchIndex());
        assertEquals("see Computer Algorithms here", results.get(1).snippet());
    }

    @Test
    void parallelSearchMatchesSingleThreadSearch() {
        fill(300, 2_000);
        SearchService single = new SearchService(store, 1);
        try {
            List<SearchResult> expected = single.search(Q);
            assertEquals(100, expected.size());
            assertEquals(expected, service.search(Q));
        } finally {
            single.shutdown();
        }
    }

    @Test
    void progressStartsAt0EndsAt100AndNeverGoesDown() {
        fill(50, 1_000);
        List<Integer> values = new ArrayList<>();

        service.search(Q, values::add, () -> false);

        assertEquals(0, values.get(0));
        assertEquals(100, values.get(values.size() - 1));
        for (int i = 1; i < values.size(); i++) {
            assertTrue(values.get(i) >= values.get(i - 1), "progress went down: " + values);
        }
    }

    /** P5 calls search() from a SwingWorker, so progress must never arrive on a pool thread. */
    @Test
    void progressIsReportedOnTheCallingThread() {
        fill(50, 1_000);
        Thread caller = Thread.currentThread();
        List<Thread> threads = new ArrayList<>();

        service.search(Q, p -> threads.add(Thread.currentThread()), () -> false);

        assertTrue(threads.stream().allMatch(t -> t == caller), "progress came from " + threads);
    }

    @Test
    void emptyStoreGivesNoResultsAndFullProgress() {
        List<Integer> values = new ArrayList<>();

        List<SearchResult> results = service.search(Q, values::add, () -> false);

        assertTrue(results.isEmpty());
        assertEquals(List.of(0, 100), values);
    }

    @Test
    void alreadyCancelledThrows() {
        store.put("a", "needle phrase");
        assertThrows(CancellationException.class, () -> service.search(Q, p -> { }, () -> true));
    }

    @Test
    void cancellingDuringSearchStopsWithin2Seconds() {
        fill(200, 200_000);
        AtomicBoolean cancel = new AtomicBoolean();
        long start = System.nanoTime();

        assertThrows(CancellationException.class, () -> service.search(Q, p -> {
            if (p > 0) {
                cancel.set(true);
            }
        }, cancel::get));

        long ms = (System.nanoTime() - start) / 1_000_000;
        assertTrue(ms < 2_000, "cancel took " + ms + " ms");
    }

    /** Closing a tab cancels its SwingWorker with an interrupt; that must stop the search too. */
    @Test
    void interruptingTheCallerCancels() {
        fill(200, 20_000);

        assertThrows(CancellationException.class, () -> service.search(Q, p -> {
            if (p > 0) {
                Thread.currentThread().interrupt();
            }
        }, () -> false));

        assertTrue(Thread.interrupted(), "interrupt flag should be kept");
    }

    @Test
    void serviceStillWorksAfterACancelledSearch() {
        fill(30, 1_000);
        assertThrows(CancellationException.class, () -> service.search(Q, p -> { }, () -> true));

        assertEquals(10, service.search(Q).size());
    }

    /** Race condition (guide section 8): a search runs while documents are imported and deleted. */
    @Test
    void storeChangesDuringSearchDoNotBreakIt() throws Exception {
        fill(100, 1_000);
        AtomicBoolean stop = new AtomicBoolean();
        AtomicReference<Throwable> writerError = new AtomicReference<>();
        Thread writer = new Thread(() -> {
            try {
                for (int i = 0; !stop.get(); i++) {
                    store.put("tmp-" + i, "a needle phrase here");
                    store.delete(List.of("tmp-" + i));
                }
            } catch (Throwable t) {
                writerError.set(t);
            }
        });
        writer.start();
        try {
            for (int i = 0; i < 30; i++) {
                for (SearchResult result : service.search(Q)) {
                    assertTrue(result.snippet().toLowerCase().contains("needle phrase"), result.snippet());
                }
            }
        } finally {
            stop.set(true);
            writer.join();
        }
        assertNull(writerError.get());
    }

    /** Demo mode (run.sh --slow): slow enough to click Cancel, and Cancel still stops it quickly. */
    @Test
    void demoModeIsSlowEnoughToCancelLive() {
        System.setProperty(SearchService.DEMO_DELAY_PROPERTY, "2000");
        SearchService slow;
        try {
            slow = new SearchService(store, 2);
        } finally {
            System.clearProperty(SearchService.DEMO_DELAY_PROPERTY);
        }
        try {
            fill(10, 100);
            long start = System.nanoTime();
            assertThrows(CancellationException.class,
                    () -> slow.search(Q, p -> { }, () -> System.nanoTime() - start > 300_000_000L));
            long millis = (System.nanoTime() - start) / 1_000_000;
            assertTrue(millis < 1000, "cancel took " + millis + " ms");
        } finally {
            slow.shutdown();
        }
    }

    /** Clarification: the search is always on the content of the document, never on the title. */
    @Test
    void titleIsNeverSearched() {
        store.put("Computer Algorithms", "a book about cooking");
        store.put("Notes", "lecture on computer algorithms");

        List<SearchResult> results = service.search(new Query("computer algorithms"));

        assertEquals(List.of("Notes"), titles(results));
    }

    /** Clarification: multiple searches. Several searches at once each get their own correct results. */
    @Test
    void severalSearchesAtTheSameTimeEachGetTheirOwnResults() throws Exception {
        for (int i = 0; i < 60; i++) {
            store.put(String.format("doc-%02d", i), "filler " + "word" + (i % 3) + " filler");
        }
        List<Thread> threads = new ArrayList<>();
        AtomicReference<Throwable> error = new AtomicReference<>();
        for (int round = 0; round < 5; round++) {
            for (int k = 0; k < 3; k++) {
                String phrase = "word" + k;
                Thread t = new Thread(() -> {
                    try {
                        List<SearchResult> results = service.search(new Query(phrase));
                        assertEquals(20, results.size(), phrase);
                        for (SearchResult r : results) {
                            assertTrue(r.document().getText().contains(phrase), phrase);
                        }
                    } catch (Throwable e) {
                        error.compareAndSet(null, e);
                    }
                });
                threads.add(t);
                t.start();
            }
        }
        for (Thread t : threads) {
            t.join();
        }
        assertNull(error.get());
    }
}
