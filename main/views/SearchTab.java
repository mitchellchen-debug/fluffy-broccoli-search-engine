package views;

import javax.swing.JPanel;
import javax.swing.JProgressBar;
import models.Query;

/** Placeholder (P5 replaces it): progress, Cancel, result drop-down and viewer for one search. */
public class SearchTab extends JPanel {

    private final Query query;

    public SearchTab(Query query) {
        this.query = query;
        JProgressBar progressBar = new JProgressBar(0, 100);
        progressBar.setStringPainted(true);
        add(progressBar);
    }

    public Query getQuery() {
        return query;
    }
}
