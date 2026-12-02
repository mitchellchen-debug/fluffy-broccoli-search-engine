package controllers;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;

/**
 * Starts imports through a {@link FileImporter} and remembers which are still running and how
 * far along they are. There is at most one running import per title. Thread-safe: the importer
 * may report progress from any thread, and so may the listeners' callers.
 */
public class ImportTracker {

    /** How far a running import is, from 0 to 100. */
    public record Progress(String title, int percent) {
    }

    private static final class Entry {
        FileImporter.Job job;
        int percent;
    }

    private final FileImporter importer;
    private final Map<String, Entry> running = new LinkedHashMap<>(); // guarded by "this"
    private final List<Runnable> changeListeners = new CopyOnWriteArrayList<>();
    private final List<BiConsumer<String, String>> failureListeners = new CopyOnWriteArrayList<>();

    public ImportTracker(FileImporter importer) {
        this.importer = importer;
    }

    /** Starts importing {@code file} and returns at once. Throws if that title is already importing. */
    public void start(Path file, String title) {
        String key = title.trim();
        synchronized (this) {
            if (running.containsKey(key)) {
                throw new IllegalStateException("Already importing: " + key);
            }
            Entry entry = new Entry();
            running.put(key, entry); // before start(), in case the importer reports back at once
            entry.job = importer.start(file, key, new EntryListener(key, entry));
        }
        fireChanged();
    }

    /** Cancels the running import with this title. Does nothing if there is none. */
    public void cancel(String title) {
        FileImporter.Job job = null;
        synchronized (this) {
            Entry entry = running.get(title.trim());
            if (entry != null) {
                job = entry.job;
            }
        }
        if (job != null) {
            job.cancel(); // outside the lock: cancelling may wait for the importer's thread
        }
    }

    public synchronized boolean isImporting(String title) {
        return running.containsKey(title.trim());
    }

    /** A snapshot of the running imports, sorted by title. */
    public synchronized List<Progress> getRunning() {
        List<Progress> snapshot = new ArrayList<>();
        running.forEach((title, entry) -> snapshot.add(new Progress(title, entry.percent)));
        snapshot.sort(Comparator.comparing(Progress::title, String.CASE_INSENSITIVE_ORDER));
        return snapshot;
    }

    /** Told whenever an import starts, moves on or ends. May be called on a background thread. */
    public void addChangeListener(Runnable listener) {
        changeListeners.add(listener);
    }

    /** Told the title and message of an import that failed. May be called on a background thread. */
    public void addFailureListener(BiConsumer<String, String> listener) {
        failureListeners.add(listener);
    }

    private void fireChanged() {
        changeListeners.forEach(Runnable::run);
    }

    /** Receives one import's reports. Reports from an import that is no longer in the map are ignored. */
    private final class EntryListener implements FileImporter.Listener {

        private final String title;
        private final Entry entry;

        EntryListener(String title, Entry entry) {
            this.title = title;
            this.entry = entry;
        }

        @Override
        public void progress(int percent) {
            synchronized (ImportTracker.this) {
                if (running.get(title) != entry) {
                    return;
                }
                entry.percent = Math.max(0, Math.min(100, percent));
            }
            fireChanged();
        }

        @Override
        public void finished() {
            end();
        }

        @Override
        public void cancelled() {
            end();
        }

        @Override
        public void failed(String message) {
            if (end()) {
                failureListeners.forEach(listener -> listener.accept(title, message));
            }
        }

        private boolean end() {
            boolean removed;
            synchronized (ImportTracker.this) {
                removed = running.remove(title, entry);
            }
            if (removed) {
                fireChanged();
            }
            return removed;
        }
    }
}