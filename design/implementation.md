# Implementation

Each person writes their own section: main classes, how they connect to other code, and
anything tricky.

## P1: Models, main frame, app

**Main classes.** `Document` (title, text, lowercase text), `Query` (search phrase),
`SearchResult` (document, first match index, snippet), the `DocumentStore` interface with
`InMemoryDocumentStore`, `StoreListener`, `MainFrame` and `App`.

**Coupling.** Every package uses the model classes, so changes to them must be agreed by the
group. Views only use the `DocumentStore` interface; `App` picks the implementation, so
switching to P2's `FileDocumentStore` is a one-line change.

**Tricky pieces.**

1. **Lowercase text keeps the same length.** `String.toLowerCase()` can change a string's
   length (`"İ"` becomes two characters), which would shift snippet and highlight positions.
   `Document` lowercases one character at a time instead.
2. **Listeners can run on a background thread.** An import finishes on a worker thread, so
   the store calls listeners there. Swing is not thread-safe, so `DocumentListPanel` wraps
   its update in `SwingUtilities.invokeLater`. Every view listener must do the same.
3. **`getAll()` returns a copy.** A search can loop over it while other threads import or
   delete documents.

## P2: Storage and import

## P2: Storage and import

**Main classes.** `FileDocumentStore` (the real `DocumentStore`: keeps a read-only copy of every document on disk and in memory), `ImportService` (imports a file on a background thread), `ImportTask` (the handle used to cancel one import) and `ImportListener` (the progress, done, cancelled and failed callbacks).

**Coupling.** `FileDocumentStore` implements P1's `DocumentStore` interface, so views and `SearchService` never see it directly; `App` picks it. `ImportService` also only knows the `DocumentStore` interface, so tests can use either store. The views (P4) call `ImportService.start()`, keep the returned `ImportTask` to cancel, and receive an `ImportListener`. P3's search calls `getAll()` once per search and works on that copy. Neither `models` nor `controllers` contains Swing code.

**Tricky pieces.**

1. **`put` writes the file outside the lock.** Writing to disk is slow, so `put` writes the document's file first with no lock held, so readers keep working. Then it takes the write lock, swaps the entry in the map and rewrites `index.tsv`. Because the swap happens under one lock, two imports of the same title can never leave two documents. Listeners are notified after the lock is released, so a listener that calls `getAll()` cannot deadlock.
2. **Writes are temp file plus rename.** Every file (documents and the index) is written as `name.tmp` and then renamed with an atomic move, so a crash never leaves a half-written file under the real name. At startup the store deletes leftover `.tmp` files, deletes document files that are not in the index, and drops index entries whose file is missing.
3. **`Document` has no id.** Files are named by a random id because titles can contain characters that are not allowed in file names, and `Alpha` and `alpha` would collide on Windows and macOS. The store keeps a private `Entry(id, document)` for each title, and the index file maps id to title. This is why `delete` takes titles, not ids.
4. **Titles are case-sensitive keys.** `Alpha` and `alpha` are two documents. `Document.BY_TITLE` ignores case, so the store adds a final tie-break on the exact title to keep the order stable. Titles are trimmed, and blank titles or titles containing tabs or line breaks are rejected, because the index file uses a tab and one line per document.
5. **Text is stored as ISO-8859-1.** This encoding maps each byte to exactly one character, so every byte comes back unchanged (downloads are byte-identical) and the text length equals the file size. That also keeps the character positions used by snippets and highlights correct.
6. **Cancel needs no cleanup.** `ImportService` reads the whole file into memory in 64 KB chunks, reporting progress and checking a `volatile` cancel flag after each chunk. It only calls `store.put()` after the last chunk, so a cancelled or failed import never touches the store or the disk. The flag is checked one last time right before `put`; a cancel that arrives after that is too late and the import finishes. Progress stops at 99% until `put` succeeds, then reports 100%, and it never goes down.
7. **Callbacks come from background threads.** `ImportListener` methods and `StoreListener.storeChanged()` are called on a worker thread, never the Swing thread. Views must use `SwingUtilities.invokeLater` before touching the screen. A listener that throws is ignored, so it cannot stop an import or skip the final callback.

## P3: Search and build scripts

**Main classes.**

```java
public final class PhraseMatcher {
    public static int firstMatch(Document doc, Query query);  // -1 if none
    public static int[] findAll(Document doc, Query query);   // ascending, non-overlapping
}
public final class SnippetBuilder {
    public static final int CONTEXT = 40;
    public static String build(String text, int matchStart, int matchLength);
}
public class SearchService {
    public SearchService(DocumentStore store);                // one thread per core
    public SearchService(DocumentStore store, int threads);
    public List<SearchResult> search(Query query);
    public List<SearchResult> search(Query query, IntConsumer progress, BooleanSupplier cancelled);
    public void shutdown();
}
```

**Coupling.** Matching relies on `Document.getLowerText()` and `Query.getLowerPhrase()` being
lowercased the same way and having the same length as the original text. If either changes, the
snippet and highlight positions break. P5's search tab calls
`search(query, progress, cancelled)` from a `SwingWorker`, and P6's viewer uses
`PhraseMatcher.findAll` for the highlights and "x of n". `SearchService` only depends on the
`DocumentStore` interface, so it works with both the in-memory and the file store.
**Ownership:** `App` should create **one** `SearchService` and pass it to the search tabs. Each
instance owns a thread pool that lives until `shutdown()`, so creating one per tab would leave
idle threads behind for every tab ever opened. Several tabs can search on the shared instance at
the same time.

**Tricky pieces.**

1. **Progress comes from the caller's thread, not the pool.** The calling thread waits on an
   `ExecutorCompletionService` with a 50 ms timeout. When a document finishes it reports progress
   if the whole percent went up (so at most 101 reports, however many documents), and on every
   wake-up it checks `cancelled`. The UI therefore never gets callbacks
   from several threads at once, and a Cancel is noticed within about 50 ms even while documents
   are still being matched.
2. **Order does not depend on thread timing.** Each task writes into its own slot of a
   `SearchResult[]` indexed by title order. `Future.get()` on each finished task also guarantees
   the caller sees that write (happens-before), so the array needs no locking.
3. **Two ways to cancel.** `cancelled` returning true, or an interrupt (what
   `SwingWorker.cancel(true)` does when a tab is closed), both stop the remaining tasks and throw
   `CancellationException`. On an interrupt the thread's interrupt flag is set again, so the
   caller can still see it.
4. **Build scripts on Windows and macOS.** Java on Windows separates classpath entries with `;`,
   macOS/Linux with `:`. `build/env.sh` picks the right one from `uname -s`. Source files are passed
   to `javac` through a file (`@out/main-sources.txt`) to avoid Windows command-line length limits.

## P4: Document list, delete, import UI

_To be written by P4._

## P5: Search tabs

`MainFrame` creates a `SearchService` using the app's document store
and passes it to `SearchTabbedPane`.

`SearchTabbedPane` opens and selects a new tab for each query. The
tab uses the search phrase as its title. Clicking × cancels the
search and removes the tab.

`SearchTab` uses a `SwingWorker` to run the search in the background.
When the search finishes, the tab shows matching titles and snippets
in the drop-down. The results are sorted by title, and the drop-down
starts with no document selected.

## P6: Viewer and download

_To be written by P6._
