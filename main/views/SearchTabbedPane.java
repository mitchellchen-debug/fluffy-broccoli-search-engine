package views;

import controllers.SearchService;
import java.awt.FlowLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import models.Query;

/**one tab per search, and starts its background worker */
public class SearchTabbedPane extends JTabbedPane {

    private final SearchService searchService;

    public SearchTabbedPane(SearchService searchService) {
        this.searchService = searchService;
    }
    
    public SearchTab openSearch(Query query) {
        SearchTab tab = new SearchTab(query);
        addTab(query.getPhrase(), tab);
        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        header.setOpaque(false);
        header.add(new JLabel(query.getPhrase()));

        JButton closeButton = new JButton("×");
        closeButton.getAccessibleContext().setAccessibleName("Close search tab");
        closeButton.addActionListener(event -> {
            tab.cancelSearch();
            tab.getViewer().clear(); // also stops a document that is still loading
            remove(tab);
    });

        header.add(closeButton);
        setTabComponentAt(indexOfComponent(tab), header);
        setSelectedComponent(tab);
        tab.startSearch(searchService);
    
        return tab;
    }
}
