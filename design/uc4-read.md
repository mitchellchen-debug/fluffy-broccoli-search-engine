# Use Case 4: Read a Document

Owner: P6

## Chosen design

The selected `SearchResult` is shown in the lower part of its `SearchTab` by
`DocumentViewerPanel`. The panel uses a read-only `JTextArea` and Swing's
`Highlighter` to mark every occurrence of the query. `PhraseMatcher.findAll`
returns character positions that are valid in the original immutable document.

The viewer creates a `SwingWorker` when a document is selected. Matching and
loading occur in the background. A request number is checked when the worker
finishes, so a slower request for document A cannot replace a newer selection of
document B.

`MatchNavigator` stores the match positions and performs circular previous and
next navigation. It is independent of Swing and is unit tested separately.

## Alternative considered

`JTextPane` with styled text was considered. A `JTextPane` would allow more
formatting, but it adds unnecessary document-model overhead for large plain-text
files. A read-only `JTextArea` with a `Highlighter` is simpler and is sufficient
for the required highlights.

## Sequence diagram

```mermaid
sequenceDiagram
    actor User
    participant Tab as SearchTab
    participant Viewer as DocumentViewerPanel
    participant Worker as SwingWorker
    participant Matcher as PhraseMatcher

    User->>Tab: Select matching document
    Tab->>Viewer: showDocument(document, query)
    Viewer->>Worker: Start background load
    Worker->>Matcher: findAll(document, query)
    Matcher-->>Worker: Match positions
    Worker-->>Viewer: Apply newest request on GUI thread
    Viewer->>Viewer: Set text and highlights
    Viewer-->>User: Show document and Match x of n
    User->>Viewer: Click Previous or Next
    Viewer->>Viewer: Move circular navigator and highlight active match
```

## Immutability

The viewer only reads `Document.getText()`. Previous, next, highlighting, and
caret movement never modify the stored document.
