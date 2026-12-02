# Class Diagram

Owner: P1 (Mitchell Chen).

The code is split into three packages (MVC). **Models** hold the data. **Controllers** hold the
logic and have no Swing code, so JUnit tests them directly. **Views** are the Swing screens. The
first diagram shows the whole app; the next four zoom in on one area each and show the
methods that matter.

## 1. Overview

```mermaid
---
config:
  class:
    hideEmptyMembersBox: true
---
classDiagram
    direction LR
    class App
    class MainFrame { <<view>> }
    class SearchTabbedPane { <<view>> }
    class SearchTab { <<view>> }
    class DocumentViewerPanel { <<view>> }
    class SearchService { <<controller>> }
    class ExportService { <<controller>> }
    class ImportDialog { <<view>> }
    class ImportTracker { <<controller>> }
    class ImportService { <<controller>> }
    class DocumentListPanel { <<view>> }
    class DocumentStore { <<interface>> }
    class FileDocumentStore { <<model>> }
    class Document { <<model>> }

    App --> MainFrame : creates
    MainFrame *-- SearchTabbedPane : right
    SearchTabbedPane *-- SearchTab : one per search
    SearchTab --> SearchService
    SearchTab *-- DocumentViewerPanel
    DocumentViewerPanel --> ExportService : Download
    SearchService --> DocumentStore
    MainFrame --> ImportDialog : File menu
    ImportDialog --> ImportTracker
    ImportTracker --> ImportService
    ImportService --> DocumentStore
    MainFrame *-- DocumentListPanel : left
    DocumentListPanel --> ImportTracker : shows progress
    DocumentListPanel --> DocumentStore
    App --> FileDocumentStore : opens
    FileDocumentStore ..|> DocumentStore
    DocumentStore o-- Document
```

## 2. Models

```mermaid
---
config:
  class:
    hideEmptyMembersBox: true
---
classDiagram
    direction LR
    class Document {
        -String title
        -String text
        -String lowerText
        +Document(String title, String text)
        +getTitle() String
        +getText() String
        +getLowerText() String
    }
    class Query {
        -String phrase
        -String lowerPhrase
        +Query(String phrase)
        +getPhrase() String
        +getLowerPhrase() String
    }
    class SearchResult {
        <<record>>
        Document document
        int firstMatchIndex
        String snippet
    }
    class DocumentStore {
        <<interface>>
        +put(String title, String text) Document
        +getAll() List~Document~
        +delete(Collection~String~ titles)
        +addListener(StoreListener listener)
    }
    class StoreListener {
        <<interface>>
        +storeChanged()
    }
    class FileDocumentStore
    class InMemoryDocumentStore

    FileDocumentStore ..|> DocumentStore
    InMemoryDocumentStore ..|> DocumentStore
    DocumentStore o-- Document : one per title
    DocumentStore --> StoreListener : notifies
    SearchResult --> Document
```

The app uses `FileDocumentStore`, which keeps every document as a file on disk plus a copy in
memory, so documents survive a restart. Tests use `InMemoryDocumentStore`.

## 3. Search, read and download

```mermaid
---
config:
  class:
    hideEmptyMembersBox: true
---
classDiagram
    direction TB
    class SearchTabbedPane {
        +openSearch(Query query) SearchTab
    }
    class SearchTab {
        +startSearch(SearchService service)
        +cancelSearch()
    }
    class SearchService {
        +search(Query query, IntConsumer progress, BooleanSupplier cancelled) List~SearchResult~
    }
    class PhraseMatcher {
        +firstMatch(Document doc, Query query)$ int
        +findAll(Document doc, Query query)$ int[]
    }
    class SnippetBuilder {
        +build(String text, int start, int length)$ String
    }
    class DocumentViewerPanel {
        +showDocument(Document doc, Query query)
    }
    class MatchNavigator {
        +next() int
        +previous() int
    }
    class DownloadDialog {
        +show(Component parent, Document doc)$
    }
    class ExportService {
        +export(Document doc, Path destination)
    }

    SearchTabbedPane *-- SearchTab : one per search
    SearchTab --> SearchService : runs in a SwingWorker
    SearchService ..> SnippetBuilder
    SearchService ..> PhraseMatcher
    SearchTab *-- DocumentViewerPanel
    DocumentViewerPanel ..> PhraseMatcher : findAll
    DocumentViewerPanel *-- MatchNavigator
    DocumentViewerPanel ..> DownloadDialog
    DownloadDialog ..> ExportService
```

## 4. Import a document

```mermaid
---
config:
  class:
    hideEmptyMembersBox: true
---
classDiagram
    direction TB
    class ImportDialog {
        +open()
    }
    class ImportFlow {
        +run()
    }
    class ImportPrompts {
        <<interface>>
        +askTitle(String suggested) Optional~String~
    }
    class SwingImportPrompts
    class ImportChecker {
        +check(String title) Verdict
    }
    class ImportTracker {
        +start(Path file, String title)
        +cancel(String title)
    }
    class FileImporter {
        <<interface>>
        +start(Path file, String title, Listener listener) Job
    }
    class ImportService
    class DocumentStore {
        <<interface>>
        +put(String title, String text) Document
    }

    ImportDialog ..> ImportFlow : runs
    ImportFlow --> ImportPrompts
    ImportFlow --> ImportChecker
    ImportFlow --> ImportTracker
    ImportPrompts <|.. SwingImportPrompts
    ImportTracker --> FileImporter
    ImportService ..|> FileImporter
    ImportService --> DocumentStore
```

`FileImporter` and `ImportPrompts` are interfaces so the import screens can be tested with mocks
instead of real files and popups. `ImportChecker` refuses blank titles, asks before replacing a
stored title, and refuses a title that is still importing.

## 5. Manage documents

```mermaid
---
config:
  class:
    hideEmptyMembersBox: true
---
classDiagram
    direction LR
    class DocumentListPanel {
        +getTitles() List~String~
    }
    class DocumentTableModel {
        +getCheckedTitles() List~String~
    }
    class DeleteConfirmDialog {
        +confirm(Component parent, List~String~ titles)$ boolean
    }
    class ImportProgressPanel
    class ImportTracker
    class DocumentStore {
        <<interface>>
        +delete(Collection~String~ titles)
    }

    DocumentListPanel *-- DocumentTableModel
    DocumentListPanel *-- ImportProgressPanel
    DocumentListPanel ..> DeleteConfirmDialog : Delete
    DocumentListPanel --> DocumentStore : listens, deletes
    ImportProgressPanel --> ImportTracker : listens
```

## Patterns used

| Pattern | Where | Why |
|---|---|---|
| Model-View-Controller | the three packages | Logic is tested without the GUI; each person's code stays in its own layer. |
| Observer | `StoreListener`, `ImportTracker` listeners | The list and progress bars update themselves when documents or imports change. |
| Interfaces for dependencies | `DocumentStore`, `FileImporter`, `ImportPrompts` | Views and controllers can be tested with an in-memory store and mocks. |
| Worker threads | `SwingWorker` in views, thread pools in `ImportService` and `SearchService` | Slow work never runs on the Swing thread, so the app never freezes (see [threading.md](threading.md)). |
