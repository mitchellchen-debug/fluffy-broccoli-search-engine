# Use Case 5: Download a Document

Owner: P6

## Chosen design

The Download button in `DocumentViewerPanel` opens `DownloadDialog`. The dialog
uses `JFileChooser` to select a destination and asks for confirmation when the
destination already exists. `ExportService` writes the immutable text from the
stored `Document` using ISO-8859-1, the same one-byte encoding used by the
storage/import layer.

The export runs in a `SwingWorker`, so saving a large document does not block the
GUI. Successful completion displays a confirmation message. Any failure is
reported in an error dialog.

## Alternative considered

Copying the original source file with `Files.copy` was considered. That is unsafe
because the original file may have been edited, moved, or deleted after import.
Exporting the stored `Document` preserves the required immutable-copy behavior.

Running the export directly from the button listener was also considered, but it
could freeze the GUI for a large file. The background worker is therefore used.

## Sequence diagram

```mermaid
sequenceDiagram
    actor User
    participant Viewer as DocumentViewerPanel
    participant Dialog as DownloadDialog
    participant Worker as SwingWorker
    participant Exporter as ExportService

    User->>Viewer: Click Download
    Viewer->>Dialog: Open download dialog
    Dialog-->>User: Ask for destination
    User->>Dialog: Confirm destination
    Dialog->>Worker: Start background export
    Worker->>Exporter: export(storedDocument, path)
    Exporter-->>Worker: Success or IOException
    Worker-->>Dialog: Complete on GUI thread
    Dialog-->>User: Success or error message
```

## Immutability

`ExportService` reads only the text held by the immutable `Document`. It never
opens or copies the user's original source file.
