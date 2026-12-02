package views;

import controllers.SearchService;
import controllers.ImportService;
import controllers.ImportTracker;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JSplitPane;
import models.DocumentStore;
import models.Query;

/** The app's only frame: File and Search menus, document list on the left, search tabs on the right. */
public class MainFrame extends JFrame {

    private final DocumentListPanel documentList;
    private final SearchTabbedPane searchTabs;

    public MainFrame(DocumentStore store) {
        this(store, new ImportTracker(new ImportService(store)));
    }

    /** The document list and File > Import share this tracker, so running imports show up in the list. */
    public MainFrame(DocumentStore store, ImportTracker tracker) {
        super("Local Search Engine");
        documentList = new DocumentListPanel(store, tracker);
        searchTabs = new SearchTabbedPane(new SearchService(store));

        JMenuItem importItem = new JMenuItem("Import");
        importItem.addActionListener(e -> new ImportDialog(this, store, tracker).open());
        JMenuItem exitItem = new JMenuItem("Exit");
        exitItem.addActionListener(e -> System.exit(0));
        JMenuItem searchByItem = new JMenuItem("Search By");
        searchByItem.addActionListener(e -> searchBy());

        JMenu fileMenu = new JMenu("File");
        fileMenu.add(importItem);
        fileMenu.add(exitItem);
        JMenu searchMenu = new JMenu("Search");
        searchMenu.add(searchByItem);

        JMenuBar menuBar = new JMenuBar();
        menuBar.add(fileMenu);
        menuBar.add(searchMenu);
        setJMenuBar(menuBar);

        add(new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, documentList, searchTabs));
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1200, 750);
    }

    private void searchBy() {
        String term = JOptionPane.showInputDialog(this, "Search for:");
        if (term != null && !term.isBlank()) {
            searchTabs.openSearch(new Query(term));
        }
    }

    public DocumentListPanel getDocumentList() {
        return documentList;
    }

    public SearchTabbedPane getSearchTabs() {
        return searchTabs;
    }
}
