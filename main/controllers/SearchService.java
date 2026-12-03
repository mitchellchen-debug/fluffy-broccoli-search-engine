package controllers;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletionService;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import models.Document;
import models.DocumentStore;
import models.Query;
import models.SearchResult;

/**
 * Searches every document for a phrase, several documents at a time (S-1 to S-5, S-9, S-10).
 *
 * <p>{@link #search} blocks until it is done, so the caller runs it on a background thread
 * (P5 uses a SwingWorker). Progress is reported and cancellation is checked on that calling
 * thread only; the pool threads just match documents. No Swing code here.
 *
 * <p>Create <b>one</b> SearchService for the whole app (MainFrame does this) and share it with every search
 * tab: each instance owns a thread pool that lives until {@link #shutdown()}. Searches from
 * several tabs can safely run on the shared instance at the same time.
 */
public class SearchService {

    /** How often the calling thread wakes up to check for cancel while documents are matched. */
    private static final long POLL_MILLIS = 50;

    /**
     * Demo mode, off by default. Start the app with {@code -Dsearch.demoDelayMs=1500}
     * ({@code bash build/run.sh --slow}) and each document takes about that long, so the progress
     * bar and Cancel can be shown live. A real search of 100 MB takes about 10 ms.
     */
    static final String DEMO_DELAY_PROPERTY = "search.demoDelayMs";

    private final DocumentStore store;
    private final ExecutorService pool;
    private final long demoDelayMillis = Long.getLong(DEMO_DELAY_PROPERTY, 0);

    /** One search thread per processor core. */
    public SearchService(DocumentStore store) {
        this(store, Runtime.getRuntime().availableProcessors());
    }

    public SearchService(DocumentStore store, int threads) {
        this.store = Objects.requireNonNull(store, "store");
        AtomicInteger count = new AtomicInteger();
        this.pool = Executors.newFixedThreadPool(threads, task -> {
            Thread thread = new Thread(task, "search-" + count.incrementAndGet());
            thread.setDaemon(true); // never keeps the app alive after the window closes
            return thread;
        });
    }

    /** Searches with no progress reports and no way to cancel. */
    public List<SearchResult> search(Query query) {
        return search(query, percent -> { }, () -> false);
    }

    /**
     * Returns the documents containing the phrase, sorted by title, each with its first match.
     *
     * @param progress  told 0 first and 100 last, never going down, always on the calling thread
     * @param cancelled checked while searching; once it returns true the search stops
     * @throws CancellationException if cancelled, or if the calling thread is interrupted
     *                               (the interrupt flag is kept)
     */
    public List<SearchResult> search(Query query, IntConsumer progress, BooleanSupplier cancelled) {
        Objects.requireNonNull(query, "query");
        Objects.requireNonNull(progress, "progress");
        Objects.requireNonNull(cancelled, "cancelled");

        // A snapshot: imports and deletes that happen during the search cannot affect it.
        List<Document> docs = new ArrayList<>(store.getAll());
        docs.sort(Document.BY_TITLE);
        if (cancelled.getAsBoolean() || Thread.currentThread().isInterrupted()) {
            throw new CancellationException("Search cancelled");
        }
        progress.accept(0);

        // Each task writes only its own slot, so the result order is the title order,
        // whatever order the threads finish in.
        SearchResult[] results = new SearchResult[docs.size()];
        AtomicBoolean stopped = new AtomicBoolean();
        CompletionService<Void> finished = new ExecutorCompletionService<>(pool);
        List<Future<Void>> tasks = new ArrayList<>(docs.size());
        for (int i = 0; i < docs.size(); i++) {
            int index = i;
            tasks.add(finished.submit(() -> {
                if (demoDelayMillis > 0) {
                    // 0.5x to 1.5x the delay, so the progress bar moves in small steps.
                    Thread.sleep(demoDelayMillis / 2 + ThreadLocalRandom.current().nextLong(demoDelayMillis + 1));
                }
                if (!stopped.get()) {
                    results[index] = match(docs.get(index), query);
                }
                return null;
            }));
        }

        int done = 0;
        int reported = 0;
        try {
            while (done < docs.size()) {
                if (cancelled.getAsBoolean()) {
                    throw new CancellationException("Search cancelled");
                }
                Future<Void> task = finished.poll(POLL_MILLIS, TimeUnit.MILLISECONDS);
                if (task == null) {
                    continue;
                }
                task.get(); // also makes the task's write to results[] visible here
                done++;
                int percent = done * 100 / docs.size();
                if (percent > reported) {
                    reported = percent;
                    progress.accept(percent);
                }
            }
        } catch (InterruptedException e) {
            stop(stopped, tasks);
            Thread.currentThread().interrupt();
            throw new CancellationException("Search interrupted");
        } catch (ExecutionException e) {
            stop(stopped, tasks);
            throw rethrow(e.getCause());
        } catch (RuntimeException e) {
            stop(stopped, tasks);
            throw e;
        }
        if (reported < 100) {
            progress.accept(100);
        }

        List<SearchResult> matches = new ArrayList<>();
        for (SearchResult result : results) {
            if (result != null) {
                matches.add(result);
            }
        }
        return List.copyOf(matches);
    }

    /** Stops the threads; the app calls this when it exits. */
    public void shutdown() {
        pool.shutdownNow();
    }

    private static SearchResult match(Document doc, Query query) {
        int first = PhraseMatcher.firstMatch(doc, query);
        if (first < 0) {
            return null;
        }
        String snippet = SnippetBuilder.build(doc.getText(), first, query.getPhrase().length());
        return new SearchResult(doc, first, snippet);
    }

    private static void stop(AtomicBoolean stopped, List<Future<Void>> tasks) {
        stopped.set(true);
        for (Future<Void> task : tasks) {
            task.cancel(true);
        }
    }

    private static RuntimeException rethrow(Throwable cause) {
        if (cause instanceof RuntimeException runtime) {
            return runtime;
        }
        if (cause instanceof Error error) {
            throw error;
        }
        return new IllegalStateException("Search failed", cause);
    }
}
