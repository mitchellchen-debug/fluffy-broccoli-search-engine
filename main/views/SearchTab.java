package views;

import javax.swing.JPanel;
import javax.swing.JProgressBar;
import models.Query;

import controllers.SearchService;
import java.util.List;
import javax.swing.SwingWorker;
import models.SearchResult;

import java.awt.BorderLayout;
import java.util.concurrent.ExecutionException;
import javax.swing.JComboBox;
import javax.swing.JLabel;

// progress, cancel, result drop-down and viewer for one search. 
// Displays progress for one search 
public class SearchTab extends JPanel {

    private final Query query;
    private final JProgressBar progressBar = new JProgressBar(0, 100);
    private SwingWorker<List<SearchResult>, Void> searchWorker;
    
    private final JComboBox<SearchResult> resultsBox = new JComboBox<>();
    private final JLabel statusLabel = new JLabel(" ");
    
    public SearchTab(Query query) {
        super(new BorderLayout());
        this.query = query;
        progressBar.setStringPainted(true);

        //display each result as a title 
        resultsBox.setEnabled(false);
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

        //=group the progress bar, results, and status at the top.
        JPanel controls = new JPanel(new BorderLayout());
        controls.add(progressBar, BorderLayout.NORTH);
        controls.add(resultsBox, BorderLayout.CENTER);
        controls.add(statusLabel, BorderLayout.SOUTH);
        add(controls, BorderLayout.NORTH);
    }
    
    private void updateProgress(int percent) {
        progressBar.setValue(percent);
    }
    
    public void startSearch(SearchService searchService) {
        statusLabel.setText("Searching...");
        searchWorker = new SwingWorker<List<SearchResult>, Void>() {
            @Override
            protected List<SearchResult> doInBackground() {
                return searchService.search(query, this::setProgress, this::isCancelled);
            }        
            @Override
            protected void done() {
                if (isCancelled()) {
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
            if ("progress".equals(event.getPropertyName())) {
                updateProgress((Integer) event.getNewValue());
            }
        });

        searchWorker.execute();
    }

    // put the matches in the drop-down in the order SearchService returned them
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
}
