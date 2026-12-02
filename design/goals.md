# Goals and Non-goals

Owner: P2.

## Goals

Build a local search engine that searches a set of plain-text documents by phrase, efficiently
and interactively (G-1). The GUI must never freeze (G-2, N-1): file reading, saving, searching and
loading large documents all run on background threads, so the user can always keep working.

## Expected behaviours

### Use case 1: import a document

| ID | The system shall | Owner |
|---|---|---|
| I-1 | Import a plain-text (ASCII, English) file chosen by the user | P4 |
| I-2 | Store the document so it can be downloaded later, and keep it after the app is closed and reopened | P2 |
| I-3 | Ask the user for the document's title when importing (the file name is suggested) | P4 |
| I-4 | Handle files of several megabytes | P2, P4 |
| I-5 | Keep its own read-only copy; editing the original file afterwards changes nothing | P2 |
| I-6 | Let the user import a document again; the same title replaces the old copy after asking | P2, P4 |
| I-7 | Index documents by title: one title maps to exactly one document | P2 |
| I-8 | Return control to the user immediately and show each import's progress (0-100%, with a cancel x) on the left | P4, P2 |

### Use case 2: search

| ID | The system shall | Owner |
|---|---|---|
| S-1 | Search all documents for a query such as "Computer Algorithm" | P3 |
| S-2 | Match the exact phrase, ignoring case ("CoMpUtEr aLgOriThm" matches) | P3 |
| S-3 | Match the space exactly ("Computer_Algorithm" and two spaces do not match) | P3 |
| S-4 | Allow the phrase to be part of longer words at its edges ("Randomized Computer Algorithms" matches) | P3 |
| S-5 | Not match partial words inside the phrase ("Computing algorithms" does not match) | P3 |
| S-6 | Show the matching documents in a drop-down, each with its title and a snippet (changed on Nov 9 from a two-column table) | P5 |
| S-7 | Make the snippet up to 40 characters before the first match, the match, and up to 40 after | P3 |
| S-8 | Open a new closable tab for every search, named after the search term | P5 |
| S-9 | Run a slow search inside its tab without blocking the rest of the app | P3, P5 |
| S-10 | Show the search's progress (0-100%) with a Cancel button in the tab | P3, P5 |
| S-11 | Sort the matching documents in the drop-down by title | P3, P5 |
| C-1 | Search the content of the documents only, never their titles (course clarification) | P3 |
| C-2 | Support several searches at the same time (course clarification) | P3, P5 |

### Use case 3: manage documents

| ID | The system shall | Owner |
|---|---|---|
| M-1 | List all documents in a table on the left, sorted by title | P4 |
| M-2 | Show a preview of the first (up to) 500 characters in the second column | P4 |
| M-3 | Provide a delete checkbox in the third column | P4 |
| M-4 | Provide a Delete button below the table | P4 |
| M-5 | Ask for confirmation in a dialog listing the title of every document to be deleted | P4 |
| M-6 | Keep the dialog usable for many documents by putting the titles in a scroll pane | P4 |

### Use cases 4 and 5: read and download

| ID | The system shall | Owner |
|---|---|---|
| R-1 | Show the full document chosen in the drop-down in the lower part of the same tab (no new frame after Nov 9) | P6 |
| R-3 | Show the number of matches as "Match x of n" | P6 |
| R-4 | Highlight every match with a different background colour | P6 |
| R-5 | Provide Previous and Next buttons that move between matches and wrap around | P6 |
| R-6 | Never change the document while it is being read | P6, P2 |
| D-1 | Provide a Download button in the viewer | P6 |
| D-2 | Ask the user where to save the file | P6 |
| D-3 | Save the stored copy to that location | P6 |
| D-4 | Show an error dialog with the reason if saving fails | P6 |

### The frame

| ID | The system shall | Owner |
|---|---|---|
| F-1 to F-3 | Have one main frame with a File menu (Import, Exit) and a Search menu (Search By) | P1, P5 |
| F-4 | Split the frame: the document list on the left, search tabs on the right | P1 |
| F-5, F-6 | Open use case 1 from File > Import and use case 2 from Search > Search By | P1, P4, P5 |
| F-10 | Use a single frame only; dialogs are allowed | P1 |
| N-3 | Handle race conditions, e.g. searching or deleting while imports run, cancelling a search that is finishing | All |
| N-4 | Be covered by JUnit tests | All |

## Non-goals

- **Editing documents.** Imported documents are read-only; the app never changes them.
- **Other file formats.** Only plain ASCII text. No PDF, Word or HTML. Files above 200 MB are refused.
- **Smarter search.** Exact phrase only: no fuzzy matching, word stemming, relevance ranking,
  regular expressions or AND/OR queries. Results are sorted by title, not by relevance.
- **Searching titles.** The search looks at document content only (course clarification).
- **Restoring search tabs.** Only documents persist across restarts. Open searches and their
  results are not reopened, because a search is quick to redo and old results could be out of
  date after imports or deletes (the course left this choice to us).
- **Separate windows.** No reading frames (F-7 was removed on Nov 9) and no Close button in the
  viewer (close the tab instead, F-8).
- **Several users or computers.** One user on one computer. No network, accounts or syncing.
- **A search index.** The app scans each document's text on every search. The measured speed
  below shows an index is not needed at this size, and it would cost memory and a rebuild on
  every import and delete (see uc2-search.md, alternative B).

## Performance

Measured by the JUnit benchmark tests; run `bash build/test.sh | grep benchmark` to repeat
them. Each test fails if its operation takes 1 second or more. Machine: AMD Ryzen 7 7800X3D
(8 cores / 16 threads), Java 21, Windows 11. Times vary by a few milliseconds between runs.

| Operation | Target | Measured | Reference point |
|---|---|---|---|
| Search 100 documents of 1 MB each (100 MB of text) | under 1 s | **10 ms** on 16 threads, 75 ms on 1 thread | A Google search: [__ s] |
| Find every match in a 5 MB document (for highlights) | under 1 s | **3 ms** (500 matches) | |
| Open a 5 MB document with 65,000 highlights in the viewer | under 1 s | **170 ms** | Loading a long Wikipedia article: [__ s] |
| Import a 5 MB file | under 1 s | **36 ms** | |
| Any click while work is running | responds immediately | responds immediately (all slow work is on background threads) | "Your GUI app can never freeze!" |

Tests: `SearchServiceBenchmarkTest` (search, find all), `DocumentViewerPanelTest` (viewer),
`ImportServiceTest` (import).

Reference points measured on [date] with Chrome's developer tools (F12 › Network tab, the
"Finish" time).

On a slower laptop with 4 cores, expect roughly 5 to 10 times these times, which is still far
under every target.
