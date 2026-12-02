#!/usr/bin/env bash
# Makes the documents for the live demo in out/demo-docs (git-ignored).
#
#   bash build/demo-docs.sh            make the files
#   bash build/demo-docs.sh --preload  also put the files in preloaded/ into the app's store
#                                      (close the app first)
#
# import-live/  files to import during the demo, one at a time with File > Import
# preloaded/    files that should already be in the list when the demo starts
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/env.sh"

DEMO=out/demo-docs
rm -rf "$DEMO"
mkdir -p "$DEMO/import-live" "$DEMO/preloaded"

# ---------- import live ----------
# Every file starts with a "DEMO:" line, shown in the list's Preview column and at the top of the
# viewer, saying what to do with it. Hints in files that must NOT match never contain the phrase.

cat > "$DEMO/import-live/Algorithms Lecture.txt" <<'EOF'
DEMO: Search By -> computer algorithm (5 highlights here, use Next / Previous). Also try: binary search
Lecture 7: Searching and Sorting

The computer algorithm we study today is binary search. Every textbook on
Computer Algorithms covers it, usually right next to quicksort.

Randomized Computer Algorithms, such as randomized quicksort, flip a coin
to avoid the worst case.

Homework: compare two COMPUTER ALGORITHMS for sorting a list of 1,000 names.
EOF

cat > "$DEMO/import-live/Recipe v1.txt" <<'EOF'
DEMO: import this with the title Recipe, then import Recipe v2 with the same title. Search By -> pancakes
Pancakes: two cups of flour, two eggs, one cup of milk. Flip when bubbles appear.
EOF

cat > "$DEMO/import-live/Recipe v2.txt" <<'EOF'
DEMO: import with the title Recipe and say Yes to replace. Now Search By -> computer algorithm also finds Recipe
Pancakes, version 2: two cups of flour, two eggs, one cup of milk.
New: a computer algorithm (a kitchen timer) tells you exactly when to flip.
EOF

# About 5 MB: one line with "computer algorithm" every 130 lines (about 565 matches),
# and the word "data" on every line (about 73,500 matches) to show the viewer stays fast.
echo "DEMO: import this live to show the progress bar. Search By -> computer algorithm (566 matches) or data (73543 matches)" \
    > "$DEMO/import-live/Big 5MB.txt"
awk 'BEGIN {
    s[0] = "the data shows that search time grows with the size of every document\n";
    s[1] = "each data file is read once and a lowercase copy is kept in memory\n";
    s[2] = "threads split the data so several documents are searched at once\n";
    s[3] = "a snippet shows up to forty characters around the first match in data\n";
    size = 0; i = 0;
    while (size < 5000000) {
        line = s[i % 4];
        if (i % 130 == 129) line = "this paragraph explains one computer algorithm in detail with data\n";
        printf "%s", line;
        size += length(line); i++;
    }
}' >> "$DEMO/import-live/Big 5MB.txt"

# ---------- already in the list ----------

cat > "$DEMO/preloaded/Mixed Case.txt" <<'EOF'
DEMO: Search By -> CoMpUtEr aLgOrItHm typed in lowercase still finds this file (case is ignored).
Some people type like this: CoMpUtEr aLgOriThM. Case is ignored, so it still matches.
EOF

cat > "$DEMO/preloaded/Near Misses.txt" <<'EOF'
DEMO: this file must NOT show up when you search the lecture phrase. Each line below is a near miss.
Computer_Algorithm uses an underscore instead of a space.
Computer  Algorithm has two spaces in the middle.
Computing algorithms changes the first word.
computer randomized algorithms has a word in between.
Computer
Algorithm is split by a line break.
EOF

# The title contains the query but the text does not: the search never looks at titles.
cat > "$DEMO/preloaded/Computer Algorithm.txt" <<'EOF'
DEMO: the title has the search phrase but this text does not, so it must NOT show up. Titles are never searched.
Banana bread: three ripe bananas, flour, sugar, butter. Bake for an hour.
EOF

printf 'DEMO: shows the list is sorted by title, A to Z.\nZebras are the only animals with black and white stripes in this list.\n' > "$DEMO/preloaded/Zebra Facts.txt"
printf 'DEMO: shows the list is sorted by title, A to Z.\nApples float because they are about a quarter air.\n' > "$DEMO/preloaded/Apple Notes.txt"
printf 'DEMO: lowercase title, still sorted with the others (sorting ignores case).\nmeeting notes for the project.\n' > "$DEMO/preloaded/meeting notes.txt"

for i in $(seq -w 1 30); do
    printf 'DEMO: tick every Delete Me box, then click Delete. The dialog lists every title.\nDocument %s.\n' "$i" > "$DEMO/preloaded/Delete Me $i.txt"
done

echo "Demo files are in $DEMO"
echo "  import-live: $(ls "$DEMO/import-live" | wc -l | tr -d ' ') files (Big 5MB.txt is $(wc -c < "$DEMO/import-live/Big 5MB.txt" | tr -d ' ') bytes)"
echo "  preloaded:   $(ls "$DEMO/preloaded" | wc -l | tr -d ' ') files"

if [ "${1:-}" = "--preload" ]; then
    bash build/build.sh
    # Same store and folder as App, so the documents show up the next time the app opens.
    cat > "$DEMO/Preload.java" <<'EOF'
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import models.FileDocumentStore;

public class Preload {
    public static void main(String[] args) throws Exception {
        Path dataDir = Path.of(System.getProperty("user.home"), ".local-search-engine");
        FileDocumentStore store = new FileDocumentStore(dataDir);
        int count = 0;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(Path.of(args[0]), "*.txt")) {
            for (Path file : files) {
                String name = file.getFileName().toString();
                String title = name.substring(0, name.length() - 4);
                store.put(title, new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1));
                count++;
            }
        }
        System.out.println("Preloaded " + count + " documents into " + dataDir);
    }
}
EOF
    java ${PRELOAD_JAVA_OPTS:-} -cp out/classes "$DEMO/Preload.java" "$DEMO/preloaded"
fi
