# Use Case #2: Search Documents

Owner: P3. Code: `controllers/PhraseMatcher`, `controllers/SnippetBuilder`, `controllers/SearchService`.
The search tab that calls them is P5's (see [threading.md](threading.md)).

## Requirements

| ID | Requirement (short) | Where |
|---|---|---|
| S-1 | Search all documents with a query such as "Computer Algorithm" | `SearchService.search` |
| S-2 | Exact string match, ignoring case | `PhraseMatcher` |
| S-3 | The space in the middle must match exactly ("Computer_Algorithm" and two spaces do not match) | `PhraseMatcher` |
| S-4 | The phrase may be a prefix or suffix of the surrounding words ("Computer Algorithms" matches) | `PhraseMatcher` |
| S-5 | Partial words inside the phrase do not match ("Computing algorithms") | `PhraseMatcher` |
| S-7 | Snippet: up to 40 characters before and after the first match | `SnippetBuilder` |
| S-9 | A slow search runs in its tab; the app never blocks | `SearchService` runs on P5's background thread |
| S-10 | Progress 0-100% and a Cancel button in the tab | `search(query, progress, cancelled)` |
| S-11 | Results sorted by title | `SearchService` sorts with `Document.BY_TITLE` |

### Course clarifications (posted after the original spec)

| Clarification | How we meet it |
|---|---|
| The search is always on the content of the document, never on the title | `PhraseMatcher` only reads `Document.getLowerText()`. The title is only shown in the drop-down. Tested by `titleIsNeverSearched`. |
| Uploaded documents are still there after the app is closed and reopened | `App` opens P2's `FileDocumentStore` in `~/.local-search-engine`, which loads every saved document at startup. Tested by `AppTest`. |
| Other state after closing is our choice | Our choice: only documents persist. Search tabs are not reopened after a restart, because a search is quick to redo and old results could be out of date after imports or deletes. |
| Support multiple searches | Each Search By opens its own closable tab with its own progress and Cancel. Searches share one worker pool but have separate results. Tested by `severalSearchesAtTheSameTimeEachGetTheirOwnResults`. |

## Chosen design

1. **Lowercase once, then plain substring search.** `Document` keeps a lowercase copy of its text,
   made once at import, and `Query` keeps a lowercase copy of the phrase. Matching is
   `lowerText.indexOf(lowerPhrase)`. Both copies are lowercased one character at a time, so they
   have the same length as the original text. An index found in the lowercase copy is therefore also
   right in the original, which is what the snippet (S-7) and the viewer's highlights (P6) need.
2. **Several documents at a time.** `SearchService` takes a snapshot of the store (`getAll()` is a
   copy), sorts it by title, and gives each document to a fixed pool of worker threads. Each worker
   writes its result into its own slot of an array. The results therefore come out in title order
   no matter which thread finishes first, and a parallel search gives exactly the same answer as a
   single-threaded one (a unit test checks this).
3. **Progress and Cancel on the caller's thread.** `search(query, progress, cancelled)` blocks until
   it is done. The calling thread (P5's `SwingWorker`) waits for finished documents, reports
   progress whenever the whole percent goes up, and checks `cancelled` at least every 50 ms. Pool threads never call back into the
   UI, and there is no Swing code in `controllers`, so it is all testable with JUnit.
4. **Snippet.** `SnippetBuilder` takes up to 40 characters on each side of the first match from the
   original text, so the case is kept. It turns line breaks and tabs into spaces so the snippet fits
   on one line in the tab's drop-down.

**Design principles:** single responsibility (matching, snippets and scheduling are separate
classes); MVC (controllers know nothing about Swing); the snapshot makes the search immune to
concurrent imports and deletes without any locking in the search code.

### Matching decision

The spec's examples allow the phrase to run into neighbouring words: "Computer Algorithms" and
"Randomized Computer Algorithms" both match. Plain substring matching is the simplest rule that
gives exactly the spec's answers: all 5 match examples match and all 4 non-examples don't (each is
a unit test). A side effect is that "supercomputer algorithm" also matches. We accept this because
whole-word matching would break S-4 (see alternative D).

## Alternatives considered

| | Alternative | Why we did not choose it |
|---|---|---|
| A | **Regular expressions** (`Pattern.compile(Pattern.quote(q), CASE_INSENSITIVE)`) | Same results, but slower per document and easy to get wrong: forgetting `Pattern.quote` breaks queries like `C++ (fast)`. Substring search needs no escaping at all. |
| B | **Inverted word index** (word → documents) | Very fast for single words, but S-3/S-4 need exact spaces and partial words at the edges, so the index would also need positions and a check against the text. It costs extra memory and must be rebuilt on every import and delete. Our measured times (below) are already far under target without it. |
| C | **Single-threaded search** | Simpler, but about 8 times slower on our test machine (66 ms vs 8 ms for 100 MB). It is still available as `new SearchService(store, 1)` and is used as the reference in the "parallel equals single-thread" test. |
| D | **Whole-word matching** | Would reject "Computer Algorithms", which S-4 says must match. |
| E | **Progress callbacks from worker threads** | Less waiting code, but P5 would receive calls from many threads at once and would have to guard against them. Reporting from the caller's thread keeps the UI side simple. |

## Sequence diagram

```mermaid
sequenceDiagram
    actor User
    participant MF as MainFrame
    participant Tabs as SearchTabbedPane
    participant Tab as SearchTab (SwingWorker)
    participant SS as SearchService
    participant Store as DocumentStore
    participant Pool as Worker threads
    participant PM as PhraseMatcher
    participant SB as SnippetBuilder

    User->>MF: Search > Search By, types phrase
    MF->>Tabs: openSearch(new Query(phrase))
    Tabs->>Tab: new tab named after the phrase, selected
    Tab-)SS: search(query, progress, cancelled) on a background thread
    Note over MF,Tab: GUI thread is free: user can start another search (S-9)
    SS->>Store: getAll()
    Store-->>SS: snapshot (copy) of all documents
    SS->>SS: sort by title
    SS-->>Tab: progress(0)
    SS-)Pool: submit one task per document
    par worker threads, several documents at a time
        Pool->>PM: firstMatch(document, query)
        PM-->>Pool: index or -1
        opt found
            Pool->>SB: build(text, index, phrase length)
            SB-->>Pool: snippet
        end
        Note over Pool: result stored in the document's own slot
    end
    loop until every document is done (caller's thread)
        SS->>Tab: cancelled()?
        Tab-->>SS: false
        Pool--)SS: a document finished
        SS-->>Tab: progress(percent) when the percent goes up
        break user clicked Cancel or closed the tab
            SS->>Tab: cancelled()?
            Tab-->>SS: true (or the thread was interrupted)
            SS->>Pool: cancel remaining tasks
            SS--)Tab: CancellationException
            Tab->>Tab: show "Cancelled", results never applied
        end
    end
    SS-->>Tab: progress(100) and results sorted by title
    Tab->>Tab: fill drop-down with "title - snippet" (S-6, S-11)
```

## Performance

Measured by `test/controllers/SearchServiceBenchmarkTest` (run `bash build/test.sh --select-class
controllers.SearchServiceBenchmarkTest`; times printed as `[benchmark]` lines). Machine: AMD Ryzen 7
7800X3D (8 cores / 16 threads), OpenJDK 21, Windows 11. Runs vary by a few milliseconds.

| Operation | Measured | Target | Reference point |
|---|---|---|---|
| Search 100 documents of 1 MB each (100 MB) | **8-10 ms** (16 threads), 66-77 ms (1 thread) | under 1 s | Feels instant (under 0.1 s) |
| Find every match in a 5 MB document (for highlighting) | **3 ms** (500 matches) | under 1 s | Feels instant (under 0.1 s) |

The second row is only the matching part of "open a 5 MB document with highlights". Loading the
text into the viewer and drawing the highlights is P6's work and is measured separately by
`DocumentViewerPanelTest`: about 170 ms with 65,000 highlights. All numbers and reference points,
with sources, are collected in [goals.md](goals.md).

Searching is memory-speed work: each document's lowercase copy is scanned once with `indexOf`. On
a slower laptop with 4 cores, expect roughly 5-10 times these numbers, which is still well under
the targets. The tests fail if either operation takes 1 second or more.

## Race conditions handled (guide section 8)

| Situation | What happens |
|---|---|
| A search runs while documents are imported or deleted | The search works on a snapshot taken at the start, so nothing changes under it and no error can occur. Tested by `storeChangesDuringSearchDoNotBreakIt`. |
| User clicks Cancel or closes the tab during a search | `cancelled` becomes true or the worker thread is interrupted. The search stops its remaining tasks within one 50 ms check and throws `CancellationException`, so the tab never receives results. Tested by `cancellingDuringSearchStopsWithin2Seconds` and `interruptingTheCallerCancels`. |
| Several searches run at once (several tabs) | They share the worker pool. Each search has its own result array and its own progress, so they cannot mix. Tested by `severalSearchesAtTheSameTimeEachGetTheirOwnResults`. |

## Build scripts

P3 also owns `/build` (see the root [README](../README.md)):

| Script | What it does |
|---|---|
| `build/build.sh` | Compiles `main/` into `out/classes` with `javac --release 17`, so the code stays Java 17 compatible (what CI uses) even on newer JDKs. |
| `build/test.sh` | Runs `build.sh`, compiles `test/` and runs JUnit (`build/lib/junit-platform-console-standalone-1.11.4.jar`). Runs all tests, or only the JUnit selectors given as arguments. Exits non-zero on any failure. |
| `build/run.sh` | Runs `build.sh` and starts `app.App`. |
| `build/env.sh` | Shared settings: moves to the repo root and picks the classpath separator (`;` in Git Bash on Windows, `:` on macOS/Linux). |
