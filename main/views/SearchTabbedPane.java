package views;

import controllers.SearchService;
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
        setSelectedComponent(tab);
        tab.startSearch(searchService);
        return tab;
    }
}
