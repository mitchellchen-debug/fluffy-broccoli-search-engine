package views;

import javax.swing.JPanel;
import javax.swing.JProgressBar;
import models.Query;

import controllers.SearchService;
import java.util.List;
import javax.swing.SwingWorker;
import models.SearchResult;

/** Placeholder (P5 replaces it): progress, Cancel, result drop-down and viewer for one search. */
/** Displays progress for one search **/
public class SearchTab extends JPanel {

    private final Query query;
    private final JProgressBar progressBar = new JProgressBar(0, 100);
    private SwingWorker<List<SearchResult>, Void> searchWorker;
    
    public SearchTab(Query query) {
        this.query = query;
        progressBar.setStringPainted(true);
        add(progressBar);
    }
    
    private void updateProgress(int percent) {
        progressBar.setValue(percent);
    }
    
    public void startSearch(SearchService searchService) {
        searchWorker = new SwingWorker<List<SearchResult>, Void>() {
            @Override
            protected List<SearchResult> doInBackground() {
                return searchService.search(query, this::setProgress, this::isCancelled);
            }
        };

        searchWorker.addPropertyChangeListener(event -> {
            if ("progress".equals(event.getPropertyName())) {
                updateProgress((Integer) event.getNewValue());
            }
        });

        searchWorker.execute();
    }
    
    public Query getQuery() {
        return query;
    }
}
