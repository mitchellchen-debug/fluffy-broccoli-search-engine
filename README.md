# fluffy-broccoli-search-engine

A local search engine: a Java Swing app that imports plain-text documents and searches them by
exact phrase, ignoring case. One window: the document list on the left, one tab per search on the
right. The design document is in [design/README.md](design/README.md).

## Requirements

- **JDK 17 or newer** (`java -version` to check).
- **Windows:** run the scripts from **Git Bash** (installed with Git for Windows). In VS Code,
  pick **Git Bash** from the terminal drop-down. Typing `bash` in PowerShell starts WSL instead,
  which usually has no Java. From PowerShell, use `& "C:\Program Files\Git\bin\bash.exe" build/run.sh`.
  **macOS / Linux:** any terminal.

No other installs: the JUnit jar is in `build/lib/`.

## Build, test and run

Run these from the repo folder:

| Command | What it does |
|---|---|
| `bash build/build.sh` | Compiles `main/` into `out/classes`. |
| `bash build/test.sh` | Builds, compiles `test/` and runs every JUnit test. Ends with a summary of how many tests passed and failed (`[ N tests successful ]` / `[ 0 tests failed ]`). |
| `bash build/run.sh` | Builds and starts the app. |
| `bash build/run.sh --slow` | Demo mode: each document takes about 1.5 s to search, so the progress bar and Cancel can be shown live. |
| `bash build/demo-docs.sh` | Makes the demo documents in `out/demo-docs`. Add `--preload` (with the app closed) to also put the "already there" documents into the app. |

Imported documents are saved in `~/.local-search-engine` (on Windows,
`C:\Users\<you>\.local-search-engine`), so they are still there the next time the app opens.
Delete that folder to start with no documents.

To run only some tests, pass JUnit selectors to `test.sh`:

```bash
bash build/test.sh --select-class controllers.PhraseMatcherTest
bash build/test.sh --select-package controllers
```

`test.sh` exits with a non-zero code if anything fails to compile or any test fails. GitHub
runs the tests on every pull request.

## IntelliJ setup

1. **File > Open** and pick the repo folder.
2. Right-click `main` > **Mark Directory as > Sources Root**.
3. Right-click `test` > **Mark Directory as > Test Sources Root**.
4. Open any test file, click the red `@Test`, press **Alt+Enter** > **Add JUnit 5 to classpath**.

## Repo layout

```
design/        design document (GitHub Markdown)
main/
  app/         App.java: starts the program
  models/      data classes: Document, Query, SearchResult, document stores
  controllers/ business logic, no Swing code: import, search, matching, snippets
  views/       Swing UI
test/          JUnit tests, same packages as main/
build/         build.sh, test.sh, run.sh and the JUnit jar (build/lib/)
```
