[uc1-import (1).md](https://github.com/user-attachments/files/35714287/uc1-import.1.md)
# Use Case #1: Import (load) a document

Owner: P2 (storage + import logic). The UI side (file chooser, title prompt, progress bar, x button) is P4's, see [uc3-manage.md](uc3-manage.md).

## Requirements covered

| ID | Requirement | Where|
|----|-------------|--------|
| I-2 | Document is stored properly so it can be downloaded later | FileDocumentStore.put (file on disk plus index.tsv) |
| I-4 | File can be several MB | ImportService reads in 64 KB chunks (limit 200 MB) |
| I-5 | Imported docs are immutable; a read-only copy is kept; editing the original does not change it | ImportService copies the whole file into memory, then FileDocumentStore saves its own read-only file |
| I-6 | User can re-upload a doc (same title replaces the old one) | FileDocumentStore.put swaps the entry for that title |
| I-7 | Docs are indexed by title; one title maps to one document | FileDocumentStore map keyed by title |
| I-8 | Import must not block the UI; progress shown on the left; x cancels | ImportService.start returns at once; ImportListener.onProgress; ImportTask.cancel |
| N-1, N-3 | App never freezes; handle race conditions | ImportService thread pool; FileDocumentStore write lock (see "Race conditions" below) |

## Chosen design

1. `ImportService` (controller) runs every import on a small background thread pool. `start(path, title, listener)` returns an `ImportTask` right away, so the GUI thread is never blocked.
2. The worker reads the file into memory in 64 KB chunks. After each chunk it reports progress (0-100, never going down) and checks a `volatile boolean cancelled`.
3. Nothing is written to the store or disk until the whole file has been read. So cancelling or failing can't leave a partial document or file behind.
4. After the last chunk the worker calls `DocumentStore.put(title, text)`. `FileDocumentStore` then:
   1. writes `docs/<uuid>.txt.tmp`, then renames it to `docs/<uuid>.txt` (marked read-only);
   2. takes the write lock, swaps the entry for that title in the in-memory map, and rewrites `index.tsv` (temp file + atomic rename);
   3. releases the lock, deletes the old file of a replaced document, and notifies listeners.
5. The service reports `onProgress(100)` only after the commit worked, then `onDone(document)`.
6. Exactly one of `onDone`, `onCancelled`, `onFailed` is sent per import, and it is always last.
7. Callbacks come from a background thread. `ImportService` and `FileDocumentStore` never touch Swing. P4's views wrap callbacks with `SwingUtilities.invokeLater`.

### Why this design

- **Responsiveness (N-1, G-2):** slow I/O is off the GUI thread, and the GUI gets progress events instead of waiting.
- **Single responsibility / MVC:** controllers and models have no Swing code, so we can test them with JUnit without clicking buttons.
- **Safe cancel (I-8, N-3):** the store is only touched at the very end, so cancel just means "stop reading and drop the buffer". There is no cleanup code that could fail.
- **Immutability (I-5, R-6):** the text is copied into memory and into the store's own file at import time. The original path is never read again.
- **Crash safety:** with a temp file and an atomic rename, a half-written file never has the final name. On startup we delete `*.tmp` files and any `.txt` file that isn't in the index.
- **Performance:** a 5 MB file is read in about 80 chunks and imported in tens of milliseconds on a laptop (see [goals.md](goals.md)). "Several MB" fits easily in memory.

### Same title imported again (I-6, I-7)

The store key is the trimmed, case-sensitive title. `put` replaces the existing entry inside one write-lock section. So even if two imports with the same title finish at the same time, the result is exactly one document (the one whose commit ran last) and exactly one file on disk. P4 asks the user to confirm the replacement before starting (`DocumentStore.findByTitle(title)`).

## Sequence diagram

```mermaid
sequenceDiagram
    actor User
    participant View as ImportDialog / DocumentListPanel (Swing thread)
    participant IS as ImportService
    participant W as Import worker thread
    participant FS as FileDocumentStore
    participant Disk as Disk

    User->>View: File > Import, choose file, confirm title
    View->>FS: findByTitle(title) (ask to confirm replace)
    View->>IS: start(path, title, listener)
    IS-->>View: ImportTask (returns immediately)
    IS->>W: execute(job)
    Note over View: Swing thread is free,  row with 0% bar appears

    loop each 64 KB chunk
        W->>Disk: read chunk of original file
        W->>W: check cancelled flag
        W-->>View: onProgress(p) via invokeLater
    end

    alt not cancelled
        W->>FS: put(title, text)
        FS->>Disk: write docs/id.txt.tmp, atomic rename to id.txt
        FS->>FS: write lock: replace entry for title, rewrite index.tsv
        FS->>Disk: delete old file if title was replaced
        FS-->>View: StoreListener.storeChanged() (view hops to Swing thread)
        W-->>View: onProgress(100), onDone(document)
    else user clicks x (cancel)
        User->>View: click x
        View->>IS: task.cancel()
        W->>W: sees flag, drops buffer (store and disk untouched)
        W-->>View: onCancelled()
    else read or write error
        W-->>View: onFailed(exception) (error dialog)
    end
```

## Alternatives considered

| Alternative | Why not |
|-------------|---------|
| Memory only (no disk copy) | Documents are lost on restart, which breaks "stored properly" (I-2). |
| Embedded database (SQLite/H2) | Adds a dependency and build work for a few MB of text, and is harder for teammates to read and test. |
| Titles as file names | Titles can have characters that aren't allowed in file names, and on some OSes can differ only by case. UUID names avoid both. |
| `Files.copy` of the original | No progress and no clean cancel. It could also run into charset problems with non-ASCII bytes. Reading the bytes ourselves gives an exact round trip. |
| Import on the GUI thread | Freezes the app on large files, which goes against I-8 and G-2. |
| Stream chunks straight into a `.tmp` file during the import | Works, but cancel and crash handling then need file cleanup in two places, plus a second pass to load the text into memory. Reading into memory first makes cancel trivial. The trade-off is that peak memory equals the file size (fine for several MB, capped at 200 MB). |
| `SwingWorker` inside the controller | Puts Swing in the controller layer, so it can't be tested without the GUI. Views can still wrap callbacks in `SwingWorker` or `invokeLater`. |
| Per-title lock instead of one store lock | More code and more deadlock risk. The locked part is tiny (a map swap and a small index write), so one `ReentrantReadWriteLock` is enough. |

## Race conditions handled in this use case (N-3)

| Situation | Behavior | How |
|-----------|----------|-----|
| Two imports with the same title finish together | Exactly one document with that title | `put` swaps the map entry and writes the index under one write lock |
| Search runs while documents are imported or deleted | No errors | `getAll()` returns an immutable sorted copy taken under the read lock |
| Cancel halfway | No partial document or file | The store is only touched after the last chunk |
| Cancel arrives after commit started | Import completes (`onDone`); user can delete the document | The cancel flag is last checked right before `put` |
| App closed mid-import | Next start is clean | `*.tmp` and unindexed `.txt` files are deleted at startup |
| Listener called from a worker thread | List updates on the Swing thread only | Documented in `StoreListener` / `ImportListener`; P4 uses `invokeLater` |
| Listener calls back into the store | No deadlock | Listeners are notified after the lock is released |

## Tests (JUnit, no clicking)

See `test/models/FileDocumentStoreTest.java` and `test/controllers/ImportServiceTest.java`.
They cover: reopen persistence, edit-original-after-import, same title twice (one doc, one file), 8 concurrent imports, cancel leaves nothing, cancel before the job starts, progress monotonic and ends at 100, empty file, missing file, bad listener, 5 MB byte-identical and fast, temp/orphan cleanup, snapshots during heavy concurrent changes.

## Decision: titles are case-sensitive

Each title maps to one document (I-7). We treat `Document` and `document` as two different titles.

| | Chosen: case-sensitive titles | Alternative: case-insensitive titles |
|---|---|---|
| Matches the spec | "each title maps to a single document", no mention of case | Would be an extra rule we made up |
| Re-import | Only replaces an exact title match | Would silently replace `Notes` with `notes` |
| File system | No clash, since files are named by UUID, not title | Same |
| Cost | The list can show two titles that differ only by case | Needs a case-folded key in the store |

Because two titles can differ only by case, the sort order has to be predictable. `Document.BY_TITLE` compares ignoring case first, then compares the exact titles (`Alpha`, `alpha`, `beta`). This is covered by `titlesDifferingOnlyByCaseAreTwoDocumentsInAStableOrder`.
