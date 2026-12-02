package views;

import controllers.MatchNavigator;
import controllers.PhraseMatcher;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Rectangle;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingWorker;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.Highlighter;
import models.Document;
import models.Query;

/** Displays one immutable document and lets the user navigate through its matches. */
public class DocumentViewerPanel extends JPanel {

    private static final Color MATCH_COLOR = new Color(255, 235, 120);
    private static final Color CURRENT_MATCH_COLOR = new Color(255, 170, 70);

    private final JLabel titleLabel = new JLabel("No document selected");
    private final JLabel matchLabel = new JLabel("Match 0 of 0");
    private final JTextArea textArea = new JTextArea();
    private final JButton previousButton = new JButton("Previous");
    private final JButton nextButton = new JButton("Next");
    private final JButton downloadButton = new JButton("Download");

    private MatchNavigator navigator = new MatchNavigator(new int[0]);
    private int[] matchPositions = new int[0];
    private Document displayedDocument;
    private Query displayedQuery;
    private int loadRequest;
    private SwingWorker<LoadedDocument, Void> loadWorker;

    public DocumentViewerPanel() {
        super(new BorderLayout(5, 5));
        setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));

        textArea.setEditable(false);
        textArea.setLineWrap(false);
        textArea.setWrapStyleWord(false);

        JPanel header = new JPanel(new BorderLayout());
        header.add(titleLabel, BorderLayout.WEST);

        previousButton.setEnabled(false);
        nextButton.setEnabled(false);
        downloadButton.setEnabled(false);

        previousButton.addActionListener(event -> movePrevious());
        nextButton.addActionListener(event -> moveNext());
        downloadButton.addActionListener(event -> {
            if (displayedDocument != null) {
                DownloadDialog.show(this, displayedDocument);
            }
        });

        JPanel buttonBar = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttonBar.add(previousButton);
        buttonBar.add(nextButton);
        buttonBar.add(downloadButton);

        JPanel south = new JPanel(new BorderLayout());
        south.add(matchLabel, BorderLayout.WEST);
        south.add(buttonBar, BorderLayout.EAST);

        add(header, BorderLayout.NORTH);
        add(new JScrollPane(textArea), BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);
    }

    /** Starts loading the selected document. Only the newest request may update the panel. */
    public void showDocument(Document document, Query query) {
        if (document == null || query == null) {
            throw new NullPointerException("document and query are required");
        }

        int request = ++loadRequest;
        if (loadWorker != null) {
            loadWorker.cancel(true);
        }

        displayedDocument = null;
        displayedQuery = null;
        titleLabel.setText("Loading: " + document.getTitle());
        matchLabel.setText("Match 0 of 0");
        textArea.setText("");
        clearHighlights();
        setNavigationEnabled(false);
        downloadButton.setEnabled(false);

        loadWorker = new SwingWorker<>() {
            @Override
            protected LoadedDocument doInBackground() {
                int[] matches = PhraseMatcher.findAll(document, query);
                return new LoadedDocument(document, query, matches);
            }

            @Override
            protected void done() {
                if (request != loadRequest || isCancelled()) {
                    return;
                }

                try {
                    apply(get());
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    titleLabel.setText("Document load interrupted");
                } catch (ExecutionException error) {
                    titleLabel.setText("Could not load document");
                }
            }
        };
        loadWorker.execute();
    }

    public void clear() {
        ++loadRequest;
        if (loadWorker != null) {
            loadWorker.cancel(true);
        }
        displayedDocument = null;
        displayedQuery = null;
        navigator = new MatchNavigator(new int[0]);
        matchPositions = new int[0];
        titleLabel.setText("No document selected");
        matchLabel.setText("Match 0 of 0");
        textArea.setText("");
        clearHighlights();
        setNavigationEnabled(false);
        downloadButton.setEnabled(false);
    }

    private void apply(LoadedDocument loaded) {
        displayedDocument = loaded.document();
        displayedQuery = loaded.query();
        navigator = new MatchNavigator(loaded.matches());
        matchPositions = loaded.matches();
        titleLabel.setText(loaded.document().getTitle());
        textArea.setText(loaded.document().getText());
        textArea.setCaretPosition(0);
        downloadButton.setEnabled(true);

        if (navigator.count() > 0) {
            navigator.next();
        }
        updateHighlightsAndStatus();
    }

    private void moveNext() {
        navigator.next();
        updateHighlightsAndStatus();
    }

    private void movePrevious() {
        navigator.previous();
        updateHighlightsAndStatus();
    }

    private void updateHighlightsAndStatus() {
        clearHighlights();
        if (displayedDocument == null || displayedQuery == null || navigator.count() == 0) {
            matchLabel.setText("Match 0 of 0");
            setNavigationEnabled(false);
            return;
        }

        int phraseLength = displayedQuery.getPhrase().length();
        int active = navigator.currentIndex();
        Highlighter highlighter = textArea.getHighlighter();
        for (int index = 0; index < navigator.count(); index++) {
            int start = getMatchPosition(index);
            int end = Math.min(textArea.getDocument().getLength(), start + phraseLength);
            try {
                Color color = index == active ? CURRENT_MATCH_COLOR : MATCH_COLOR;
                highlighter.addHighlight(
                        start,
                        end,
                        new DefaultHighlighter.DefaultHighlightPainter(color));
            } catch (BadLocationException ignored) {
                // Match positions come from the same text, so this should not occur.
            }
        }

        matchLabel.setText("Match " + (active + 1) + " of " + navigator.count());
        setNavigationEnabled(true);
        int position = navigator.currentPosition();
        textArea.setCaretPosition(position);
        try {
            var location = textArea.modelToView2D(position);
            if (location != null) {
                Rectangle rectangle = location.getBounds();
                textArea.scrollRectToVisible(rectangle);
            }
        } catch (BadLocationException ignored) {
            // The position came from the same text, so this should not occur.
        }
    }

    // Reads the position straight from the array. Stepping the navigator to each match instead
    // made drawing n highlights take n * n steps (10 s with 65,000 matches in 5 MB).
    private int getMatchPosition(int index) {
        return matchPositions[index];
    }

    private void clearHighlights() {
        textArea.getHighlighter().removeAllHighlights();
    }

    private void setNavigationEnabled(boolean enabled) {
        previousButton.setEnabled(enabled);
        nextButton.setEnabled(enabled);
    }

    public Document getDisplayedDocument() {
        return displayedDocument;
    }

    public int getMatchCount() {
        return navigator.count();
    }

    /** Returns the one-based active match number, or 0 when there are no matches. */
    public int getCurrentMatch() {
        return navigator.currentIndex() < 0 ? 0 : navigator.currentIndex() + 1;
    }

    JTextArea getTextArea() {
        return textArea;
    }

    JButton getPreviousButton() {
        return previousButton;
    }

    JButton getNextButton() {
        return nextButton;
    }

    private record LoadedDocument(Document document, Query query, int[] matches) {
    }
}
