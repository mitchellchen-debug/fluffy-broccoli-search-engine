package views;

import controllers.SearchService;
import java.awt.BorderLayout;
import java.util.List;
import java.util.concurrent.ExecutionException;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingWorker;
import models.Query;
import models.SearchResult;

/** Displays progress and matching documents for one search. */
public class SearchTab extends JPanel {

    private final Query query;
    private final JProgressBar progressBar = new JProgressBar(0, 100);
    private final JButton cancelButton = new JButton("Cancel");
    private final JComboBox<SearchResult> resultsBox = new JComboBox<>();
    private final JLabel statusLabel = new JLabel(" ");
    private final DocumentViewerPanel viewer = new DocumentViewerPanel();

    private SwingWorker<List<SearchResult>, Void> searchWorker;
    private boolean searchCancelled;

    public SearchTab(Query query) {
        super(new BorderLayout());
        this.query = query;
        progressBar.setStringPainted(true);

        resultsBox.setEnabled(false);
        resultsBox.addActionListener(event -> {
            SearchResult result = (SearchResult) resultsBox.getSelectedItem();
            if (result != null) {
                viewer.showDocument(result.document(), query);
            }
        });
        resultsBox.setRenderer((list, result, index, selected, hasFocus) -> {
            String text = "Select a matching document";
            if (result != null) {
                String snippet = result.snippet().replace('\r', ' ').replace('\n', ' ');
                text = result.document().getTitle() + " — " + snippet;
            }

            JLabel label = new JLabel(text);
            label.setOpaque(true);
            label.setBackground(selected ? list.getSelectionBackground() : list.getBackground());
            label.setForeground(selected ? list.getSelectionForeground() : list.getForeground());
            return label;
        });

        // Put Cancel beside the progress bar.
        cancelButton.setEnabled(false);
        cancelButton.addActionListener(event -> cancelSearch());

        JPanel progressRow = new JPanel(new BorderLayout());
        progressRow.add(progressBar, BorderLayout.CENTER);
        progressRow.add(cancelButton, BorderLayout.EAST);

        JPanel controls = new JPanel(new BorderLayout());
        controls.add(progressRow, BorderLayout.NORTH);
        controls.add(resultsBox, BorderLayout.CENTER);
        controls.add(statusLabel, BorderLayout.SOUTH);
        add(controls, BorderLayout.NORTH);
        add(viewer, BorderLayout.CENTER);
    }

    private void updateProgress(int percent) {
        progressBar.setValue(percent);
    }

    public void startSearch(SearchService searchService) {
        statusLabel.setText("Searching...");
        cancelButton.setEnabled(true);

        searchWorker = new SwingWorker<List<SearchResult>, Void>() {
            @Override
            protected List<SearchResult> doInBackground() {
                return searchService.search(query, this::setProgress, this::isCancelled);
            }

            @Override
            protected void done() {
                cancelButton.setEnabled(false);
                if (searchCancelled || isCancelled()) {
                    return;
                }

                try {
                    showResults(get());
                } catch (InterruptedException e) {
                    statusLabel.setText("Search interrupted.");
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    statusLabel.setText("Search failed: " + e.getCause());
                }
            }
        };

        searchWorker.addPropertyChangeListener(event -> {
            if (!searchCancelled && "progress".equals(event.getPropertyName())) {
                updateProgress((Integer) event.getNewValue());
            }
        });

        searchWorker.execute();
    }

    // Both the Cancel button and the tab's close button use this method.
    public void cancelSearch() {
        searchCancelled = true;
        cancelButton.setEnabled(false);
        statusLabel.setText("Search cancelled.");
        if (searchWorker != null) {
            searchWorker.cancel(true);
        }
    }

    private void showResults(List<SearchResult> results) {
        resultsBox.removeAllItems();
        for (SearchResult result : results) {
            resultsBox.addItem(result);
        }

        resultsBox.setSelectedIndex(-1);
        resultsBox.setEnabled(!results.isEmpty());
        statusLabel.setText(results.isEmpty()
                ? "No matching documents."
                : "Matching documents: " + results.size());
    }

    public Query getQuery() {
        return query;
    }

    public DocumentViewerPanel getViewer() {
        return viewer;
    }
}
