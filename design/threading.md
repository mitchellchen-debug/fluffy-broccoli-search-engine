# Search Tab Threading

## How the app stays responsive

Each search tab uses a `SwingWorker` to search in the background.
This lets the user keep using the app and start another search.
Swing's UI thread updates the progress bar and shows the results.

## What happens if a user cancels or closes a tab?

Both Cancel and the tab's × button ask the worker to stop.
The × button also removes the tab.

A search might finish just as the user clicks Cancel or ×.
The tab records that it was cancelled and checks that flag
before showing any more progress or results.

## How we tested it

Our JUnit test closes a tab while its search is running.
It checks that the tab disappears and the worker is interrupted.