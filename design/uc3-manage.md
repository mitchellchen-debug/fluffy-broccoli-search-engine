# Document List and Import: P4 Overview

## Purpose
This is the left half of the application. It displays every imported document, lets the user delete documents, and shows the progress of files that are being imported.

## What the user can do
- **View all documents**, sorted by title. Each one shows a preview of its first 500 characters.
- **Import a file** by choosing it, confirming or editing its title, and watching a progress bar while it loads.
- **Cancel an import** using the small **x** button beside its progress bar.
- **Delete documents** by checking the box next to each one and clicking Delete. A confirmation dialog then lists every selected title before anything is removed.

## Key goal
**The window never freezes.** Importing and deleting run in the background, so the user can keep using the application while they work.

## Components
Built with MVC.

| Component | Purpose |
|---|---|
| Document table | Displays each document's title, a preview of its text, and a checkbox for deletion |
| Delete confirmation dialog | Shows the titles of the selected documents in a scrollable list so the user can confirm the deletion |
| Progress rows | Show one row per running import, containing the title, a progress bar, and a cancel button |
| Import tracker | Keeps a record of which imports are running and how much of each is complete |
| Import flow | Controls the order of the import steps: choose a file, choose a title, and confirm a replacement if the title already exists |

## Design choices

| Question | Chosen | Alternative |
|---|---|---|
| How to display documents | A table | A list with a checkbox in each item |
| Delete confirmation | The standard Swing dialog | A custom-built dialog |
| Where progress is shown | A separate panel below the table | Progress bars inside the table |

**Reasons:**
- **Table:** The requirements call for columns, and Swing's table already displays columns and automatically shows a checkbox for any true/false column. A list would need custom code to do both.
- **Standard dialog:** It already provides the buttons, the warning icon, and keyboard support, so a custom dialog would add code without adding anything the user can see.
- **Separate progress panel:** Putting a clickable cancel button inside a table cell requires significant custom code. An importing file also has no row in the table yet, because it has not been stored.

## Behavior to be aware of
- **Cancelling is not instant.** The cancel button asks the import to stop, and the progress row disappears once the import confirms that it has stopped. If the request arrives too late, the document is still saved.
- **One import per title at a time.** Starting an import with a title that is already importing is refused, and the user sees a message explaining why.
- **Re-importing an existing title** asks the user whether to replace the stored document.
- **Progress bar placement.** The bars appear below the table instead of beside each document.


## Sequence diagrams

### 1. Showing and refreshing the list

The list asks the store for its documents when it is created, and again every time the store says
something changed.

```mermaid
sequenceDiagram
    participant Panel as DocumentListPanel
    participant Store as DocumentStore
    participant Model as DocumentTableModel
    participant Table as JTable

    Note over Panel,Store: Startup (GUI thread)
    Panel->>Store: addListener(listener)
    Panel->>Store: getAll()
    Store-->>Panel: documents sorted by title
    Panel->>Model: setDocuments(documents)
    Model->>Model: forget checked titles of documents that are gone
    Model->>Table: fireTableDataChanged()

    Note over Store,Panel: Later, any thread changes the store
    Store->>Panel: storeChanged() (possibly a background thread)
    Panel->>Panel: SwingUtilities.invokeLater(refresh)
    Note over Panel: refresh now runs on the GUI thread
    Panel->>Store: getAll()
    Store-->>Panel: documents sorted by title
    Panel->>Model: setDocuments(documents)
    Model->>Table: fireTableDataChanged()
```

### 2. Deleting documents

The store is changed on a background thread. The list is refreshed by diagram 1, not by the delete
code.

```mermaid
sequenceDiagram
    actor User
    participant Panel as DocumentListPanel
    participant Model as DocumentTableModel
    participant Dialog as DeleteConfirmDialog
    participant Worker as SwingWorker
    participant Store as DocumentStore

    User->>Model: tick delete checkboxes
    User->>Panel: click Delete
    Panel->>Model: getCheckedTitles()
    Model-->>Panel: titles

    alt nothing is ticked
        Panel-->>User: nothing happens
    else titles selected
        Panel->>Dialog: confirm(panel, titles)
        Dialog->>User: "Delete n documents?" with scrolling list of titles
        User-->>Dialog: Yes or No

        alt user chose No
            Dialog-->>Panel: false
            Panel-->>User: nothing is deleted
        else user chose Yes
            Dialog-->>Panel: true
            Panel->>Worker: execute()
            Note over Worker,Store: background thread
            Worker->>Store: delete(titles)
            Store->>Panel: storeChanged() (diagram 1 refreshes the list)

            alt delete failed
                Worker-->>Panel: done(): ExecutionException (GUI thread)
                Panel->>User: error dialog "Could not delete"
            end
        end
    end
```

### 3. Starting an import

`ImportFlow` decides which question comes next. `ImportChecker` classifies the title, and
`ImportTracker` starts the import. The window stays usable once `start` returns, because the real
work is on the import service's threads.

```mermaid
sequenceDiagram
    actor User
    participant Frame as MainFrame
    participant Dialog as ImportDialog
    participant Flow as ImportFlow
    participant Prompts as ImportPrompts
    participant Checker as ImportChecker
    participant Tracker as ImportTracker

    User->>Frame: File > Import
    Frame->>Dialog: open()
    Dialog->>Flow: run()
    Flow->>Prompts: chooseFile()
    Prompts->>User: file chooser
    User-->>Prompts: file or cancel

    alt user cancelled
        Prompts-->>Flow: empty
        Flow-->>Dialog: return, nothing started
    else file chosen
        Prompts-->>Flow: file
        Flow->>Flow: TitleSuggester.fromFile(file)

        loop until a title is accepted or the user cancels
            Flow->>Prompts: askTitle(suggested)
            Prompts->>User: title prompt, pre-filled
            User-->>Prompts: title or cancel
            Prompts-->>Flow: title
            Flow->>Checker: check(title)
            Checker-->>Flow: verdict

            alt verdict is BLANK or ALREADY_IMPORTING
                Flow->>Prompts: showMessage(reason)
                Note over Flow: ask again, showing what the user typed
            else verdict is WILL_REPLACE
                Flow->>Prompts: confirmReplace(title)
                Note over Flow: Yes accepts the title, No asks again
            else verdict is OK
                Note over Flow: title accepted
            end
        end

        Flow->>Tracker: start(file, title)
        Note over Tracker: returns at once, see diagram 4
    end
```

### 4. Import progress and the progress row

The row appears when the import starts and disappears when the import reports back. The new
document reaches the list through the same store listener as diagram 1.

```mermaid
sequenceDiagram
    participant Tracker as ImportTracker
    participant Service as FileImporter (ImportService)
    participant Store as DocumentStore
    participant Progress as ImportProgressPanel
    participant ListPanel as DocumentListPanel

    Note over Tracker,Progress: GUI thread
    Tracker->>Tracker: record the title at 0 percent
    Tracker->>Service: start(file, title, listener)
    Service-->>Tracker: Job (returns at once)
    Tracker->>Progress: change event
    Progress->>Progress: invokeLater(refresh)
    Progress->>Tracker: getRunning()
    Progress->>Progress: add a row (title, bar, x button)

    Note over Service,Tracker: background thread, repeated while reading
    loop progress rises from 0 to 99
        Service->>Tracker: progress(percent)
        Tracker->>Progress: change event
        Progress->>Progress: invokeLater(refresh)
        Progress->>Progress: bar.setValue(percent)
    end

    Note over Service,Store: all data read, import not cancelled
    Service->>Store: put(title, text)
    Store->>ListPanel: storeChanged() (diagram 1 shows the new document)
    Service->>Tracker: progress(100)
    Service->>Tracker: finished()
    Tracker->>Tracker: remove the title
    Tracker->>Progress: change event
    Progress->>Progress: invokeLater(refresh)
    Progress->>Progress: remove the row
```

If the import fails, the service calls `failed(message)` instead of `finished()`. The tracker removes
the row the same way and also tells `ImportFailureNotifier`, which shows an error dialog on the GUI
thread. A report from an import that has already ended is ignored, so it cannot change a newer
import with the same title.

### 5. Cancelling an import

Cancelling is a request, not an instant stop. The row stays until the import reports back.

```mermaid
sequenceDiagram
    actor User
    participant Progress as ImportProgressPanel
    participant Tracker as ImportTracker
    participant Service as FileImporter (ImportService)

    User->>Progress: click x on a row
    Progress->>Progress: disable the x button
    Progress->>Tracker: cancel(title)
    Tracker->>Service: Job.cancel()
    Note over Service: only sets a flag, returns at once
    Note over Progress: the row is still shown

    Note over Service,Tracker: background thread, at the next check
    alt the import notices the flag in time
        Service->>Tracker: cancelled()
        Note over Tracker: nothing is stored
    else the cancel came too late
        Service->>Tracker: finished()
        Note over Tracker: the document is stored anyway
    end

    Tracker->>Tracker: remove the title
    Tracker->>Progress: change event
    Progress->>Progress: invokeLater(refresh)
    Progress->>Progress: remove the row
```


## State after closing the app

Uploaded documents should persist, so the user never re-uploads
after reopening the app, and that any other state after closing is our own choice. Our decisions:

| State | Kept after closing? | Reason |
|---|---|---|
| Documents | Yes | Required. Provided by the store. |
| Delete checkboxes | No | A half-made selection is quick to redo. Restoring it could also delete a document the user forgot they had ticked. |
| Running imports | No, and they are not resumed | An import stores its document only when it has read the whole file, so an interrupted import leaves nothing in the store. |
| Window size, column widths | No | Not required, and not worth the extra code. |

**How documents persist.** The list reads its rows from `DocumentStore.getAll()` when it is
created, and `ImportChecker` looks titles up with `findByTitle`. Neither knows whether the store
keeps documents in memory or on disk. Persistence is therefore the job of the store
(`FileDocumentStore`) and of `App`, which chooses which store to create. The list
code needs no change to show persisted documents, and re-importing a stored title still asks
whether to replace it.

**Alternative considered:** save the checkbox selection and the running imports on exit and restore them on start. Rejected because it adds a second thing to save and load, a restored import would have to start again from the beginning anyway, and the user would likely not benefit from these features anyways.

**Import threads on exit.** The import service's threads are daemon threads, so they do not keep the application open after the window closes. Whether a file write that is cut off leaves a partial file on disk is a storage design choice.