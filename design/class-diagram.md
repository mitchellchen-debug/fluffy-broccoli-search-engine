# Class Diagram

Owner: P1. Classes marked *planned* are not written yet; their owners add details when their
branch is merged.

```mermaid
classDiagram
    class Document {
        +Comparator~Document~ BY_TITLE$
        +Document(String title, String text)
        +getTitle() String
        +getText() String
        +getLowerText() String
    }
    class Query {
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
        +findByTitle(String title) Optional~Document~
        +getAll() List~Document~
        +delete(Collection~String~ titles)
        +addListener(StoreListener listener)
        +removeListener(StoreListener listener)
    }
    class StoreListener {
        <<interface>>
        +storeChanged()
    }
    class InMemoryDocumentStore
    class FileDocumentStore

    class ImportService
    class PhraseMatcher
    class SnippetBuilder
    class SearchService
    class MatchNavigator
    class ExportService

    class App
    class MainFrame {
        +MainFrame(DocumentStore store)
    }
    class DocumentListPanel
    class ImportDialog
    class SearchTabbedPane {
        +openSearch(Query query) SearchTab
    }
    class SearchTab
    class DocumentViewerPanel

    InMemoryDocumentStore ..|> DocumentStore
    FileDocumentStore ..|> DocumentStore
    DocumentStore --> StoreListener : notifies
    DocumentStore --> Document : one per title
    SearchResult --> Document

    ImportService --> DocumentStore
    SearchService --> DocumentStore
    SearchService --> PhraseMatcher
    SearchService --> SnippetBuilder
    SearchService ..> SearchResult : creates
    MatchNavigator ..> PhraseMatcher
    ExportService ..> Document

    App ..> MainFrame : creates
    App ..> FileDocumentStore : creates
    MainFrame *-- DocumentListPanel : left
    MainFrame *-- SearchTabbedPane : right
    MainFrame ..> ImportDialog : File > Import
    DocumentListPanel --> DocumentStore : listens
    SearchTabbedPane *-- SearchTab
    SearchTab *-- DocumentViewerPanel
```
