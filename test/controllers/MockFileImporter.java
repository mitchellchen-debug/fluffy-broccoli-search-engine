package controllers;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** A FileImporter for tests: copies nothing, and the test decides how each import goes. */
public class MockFileImporter implements FileImporter {

    private final List<MockJob> started = new CopyOnWriteArrayList<>();

    @Override
    public Job start(Path file, String title, Listener listener) {
        MockJob job = new MockJob(file, title, listener);
        started.add(job);
        return job;
    }

    public List<MockJob> getStarted() {
        return List.copyOf(started);
    }

    public MockJob last() {
        return started.get(started.size() - 1);
    }

    /** One import started on the mock. The test calls the methods below to play out what happens to it. */
    public static class MockJob implements Job {

        private final Path file;
        private final String title;
        private final Listener listener;
        private volatile boolean cancelled;

        MockJob(Path file, String title, Listener listener) {
            this.file = file;
            this.title = title;
            this.listener = listener;
        }

        public Path getFile() {
            return file;
        }

        public String getTitle() {
            return title;
        }

        public boolean isCancelled() {
            return cancelled;
        }

        public void reportProgress(int percent) {
            listener.progress(percent);
        }

        public void finish() {
            listener.finished();
        }

        public void fail(String message) {
            listener.failed(message);
        }

        /** Like the real service, cancel only asks the import to stop. It reports back later. */
        @Override
        public void cancel() {
            cancelled = true;
        }

        /** The import notices the request and reports that it stopped. */
        public void confirmCancelled() {
            listener.cancelled();
        }
    }
}