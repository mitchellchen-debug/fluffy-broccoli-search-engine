package views;

import controllers.ImportTracker;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;

/** One row per running import: its title, a 0-100% progress bar and a small x button that cancels it. */
public class ImportProgressPanel extends JPanel {

    /** The row for one import. */
    private static final class Row extends JPanel {

        final String title;
        final JProgressBar bar = new JProgressBar(0, 100);
        final JButton cancelButton = new JButton("x");

        Row(String title) {
            super(new BorderLayout(6, 0));
            this.title = title;
            bar.setStringPainted(true);
            cancelButton.setMargin(new Insets(0, 6, 0, 6));
            cancelButton.setToolTipText("Cancel this import");
            add(new JLabel(title), BorderLayout.WEST);
            add(bar, BorderLayout.CENTER);
            add(cancelButton, BorderLayout.EAST);
        }
    }

    private final ImportTracker tracker;
    private final Map<String, Row> rows = new HashMap<>(); // GUI thread only

    public ImportProgressPanel(ImportTracker tracker) {
        super(new GridLayout(0, 1, 0, 2));
        this.tracker = tracker;
        // The tracker may call this from a background thread; Swing must only be touched on the GUI thread.
        tracker.addChangeListener(() -> SwingUtilities.invokeLater(this::refresh));
        refresh();
    }

    /**
     * Brings the rows in line with the tracker. Rows that are still running are updated in place,
     * so a click on an x button is never lost to a rebuild. The tracker lists imports sorted by
     * title, and rows are only ever added or removed, so inserting at the list index keeps the order.
     */
    private void refresh() {
        List<ImportTracker.Progress> running = tracker.getRunning();
        Set<String> runningTitles = running.stream()
                .map(ImportTracker.Progress::title)
                .collect(Collectors.toSet());

        List<String> ended = rows.keySet().stream().filter(title -> !runningTitles.contains(title)).toList();
        for (String title : ended) {
            remove(rows.remove(title));
        }
        for (int i = 0; i < running.size(); i++) {
            ImportTracker.Progress progress = running.get(i);
            Row row = rows.get(progress.title());
            if (row == null) {
                row = createRow(progress.title());
                rows.put(progress.title(), row);
                add(row, i);
            }
            row.bar.setValue(progress.percent());
        }
        revalidate();
        repaint();
    }

    private Row createRow(String title) {
        Row row = new Row(title);
        row.cancelButton.addActionListener(e -> {
            row.cancelButton.setEnabled(false); // the import takes a moment to stop
            tracker.cancel(title);
        });
        return row;
    }

    /** The titles of the rows shown, top to bottom. */
    List<String> getTitles() {
        List<String> titles = new ArrayList<>();
        for (Component row : getComponents()) {
            titles.add(((Row) row).title);
        }
        return titles;
    }

    JProgressBar getBar(String title) {
        return rows.get(title).bar;
    }

    JButton getCancelButton(String title) {
        return rows.get(title).cancelButton;
    }
}