# November 9 Project Adjustment

The original plan opened a separate window to read each document.
The updated plan uses one main window. The document list stays on the
left, and search tabs appear on the right.

Each search opens a closable tab named after the search phrase. The
search runs in the background so the user can keep using the app.
The tab shows progress and a drop-down of matching documents sorted
by title. The updated design places the document viewer below that
drop-down.

This means building the search tabs, the progress and
cancellation controls, and the results drop-down.