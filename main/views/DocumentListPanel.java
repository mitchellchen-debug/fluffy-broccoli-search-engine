package views;

import controllers.ImportService;
import controllers.ImportTracker;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.function.Predicate;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import models.DocumentStore;

/** The left side of the main frame: all documents in a table, running imports, and a Delete button. */
public class DocumentListPanel extends JPanel {

    private final DocumentStore store;
    private final DocumentTableModel tableModel = new DocumentTableModel();
    private final JButton deleteButton = new JButton("Delete");
    private final ImportProgressPanel progressPanel;
    private Predicate<List<String>> deleteConfirmer = titles -> DeleteConfirmDialog.confirm(this, titles);

    /**
     * Stopgap for MainFrame, which does not share a tracker yet. This panel gets its own, so
     * it shows no progress until MainFrame passes the tracker that File > Import uses.
     */
    public DocumentListPanel(DocumentStore store) {
        this(store, new ImportTracker(new ImportService(store)));
    }

    public DocumentListPanel(DocumentStore store, ImportTracker tracker) {
        super(new BorderLayout());
        this.store = store;
        this.progressPanel = new ImportProgressPanel(tracker);
        new ImportFailureNotifier(tracker, text ->
                JOptionPane.showMessageDialog(this, text, "Import failed", JOptionPane.ERROR_MESSAGE));
        add(new JScrollPane(createTable()), BorderLayout.CENTER);
        add(createSouth(), BorderLayout.SOUTH);
        // The store may call this from a background thread; Swing must only be touched on the GUI thread.
        store.addListener(() -> SwingUtilities.invokeLater(this::refresh));
        refresh();
    }

    private JTable createTable() {
        JTable table = new JTable(tableModel);
        table.getColumnModel().getColumn(DocumentTableModel.TITLE_COLUMN).setPreferredWidth(120);
        table.getColumnModel().getColumn(DocumentTableModel.PREVIEW_COLUMN).setPreferredWidth(300);
        table.getColumnModel().getColumn(DocumentTableModel.DELETE_COLUMN).setPreferredWidth(50);
        return table;
    }

    /** Running imports on top, the Delete button underneath. */
    private JPanel createSouth() {
        JPanel south = new JPanel(new BorderLayout());
        south.add(progressPanel, BorderLayout.NORTH);
        south.add(createButtonBar(), BorderLayout.CENTER);
        return south;
    }

    private JPanel createButtonBar() {
        deleteButton.addActionListener(e -> deleteChecked());
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bar.add(deleteButton);
        return bar;
    }

    private void refresh() {
        tableModel.setDocuments(store.getAll());
    }

    /** Asks for confirmation, then deletes the checked documents in the background. */
    private void deleteChecked() {
        List<String> titles = tableModel.getCheckedTitles();
        if (titles.isEmpty() || !deleteConfirmer.test(titles)) {
            return;
        }
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws IOException {
                store.delete(titles);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    JOptionPane.showMessageDialog(DocumentListPanel.this,
                            "Could not delete: " + e.getCause().getMessage(),
                            "Delete failed", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    /** The titles currently shown, top to bottom. */
    public List<String> getTitles() {
        List<String> titles = new ArrayList<>();
        for (int row = 0; row < tableModel.getRowCount(); row++) {
            titles.add((String) tableModel.getValueAt(row, DocumentTableModel.TITLE_COLUMN));
        }
        return titles;
    }

    DocumentTableModel getTableModel() {
        return tableModel;
    }

    JButton getDeleteButton() {
        return deleteButton;
    }

    ImportProgressPanel getProgressPanel() {
        return progressPanel;
    }

    /** Lets tests answer the confirmation without a popup. */
    void setDeleteConfirmer(Predicate<List<String>> deleteConfirmer) {
        this.deleteConfirmer = deleteConfirmer;
    }
}