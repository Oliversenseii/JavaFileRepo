package com.filerepo.persistence;

import com.filerepo.model.FileNode;
import com.filerepo.model.Repository;

import java.io.*;
import java.nio.file.*;

/**
 * PERSISTENCE: Saves and loads the Repository to/from a JSON file
 * stored in the user's home directory.
 *
 * Why a hand-rolled JSON writer?
 *   No external dependencies needed — pom.xml stays minimal.
 *   Format is simple enough that the standard library is sufficient.
 *
 * Save location: ~/JavaFileRepo/repo-state.json
 */
public class RepositoryStore {

    private static final String SAVE_DIR  = System.getProperty("user.home") + File.separator + "JavaFileRepo";
    private static final String SAVE_FILE = SAVE_DIR + File.separator + "repo-state.json";

    // ── Public API ────────────────────────────────────────────────────────

    /** Persist the current repository to disk. */
    public static void save(Repository repo) throws IOException {
        Files.createDirectories(Paths.get(SAVE_DIR));
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(SAVE_FILE))) {
            bw.write(toJson(repo));
        }
    }

    /**
     * Load the repository from disk.
     * Returns null if no save file exists yet (first run).
     */
    public static Repository load() throws IOException {
        File f = new File(SAVE_FILE);
        if (!f.exists()) return null;
        String json = new String(Files.readAllBytes(f.toPath()));
        return fromJson(json);
    }

    /** Returns true if a saved state file exists. */
    public static boolean hasSavedState() {
        return new File(SAVE_FILE).exists();
    }

    /** Delete the save file (used by "New Repository" action). */
    public static void deleteSave() {
        new File(SAVE_FILE).delete();
    }

    public static String getSavePath() { return SAVE_FILE; }

    // ── JSON serialization ────────────────────────────────────────────────

    private static String toJson(Repository repo) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"name\": ").append(jsonStr(repo.getName())).append(",\n");
        sb.append("  \"root\": ");
        nodeToJson(repo.getRoot(), sb, 2);
        sb.append("\n}");
        return sb.toString();
    }

    private static void nodeToJson(FileNode node, StringBuilder sb, int indent) {
        String pad  = " ".repeat(indent);
        String pad2 = " ".repeat(indent + 2);

        sb.append("{\n");
        sb.append(pad2).append("\"name\": ").append(jsonStr(node.getName())).append(",\n");
        sb.append(pad2).append("\"type\": ").append(jsonStr(node.isDirectory() ? "DIRECTORY" : "FILE")).append(",\n");

        if (node.isFile()) {
            String path = node.getSourceFile() != null ? node.getSourceFile().getAbsolutePath() : "";
            sb.append(pad2).append("\"path\": ").append(jsonStr(path)).append(",\n");
            sb.append(pad2).append("\"size\": ").append(node.getSize()).append(",\n");
        }

        sb.append(pad2).append("\"children\": [");
        var kids = node.getChildrenSorted();
        if (kids.isEmpty()) {
            sb.append("]");
        } else {
            sb.append("\n");
            for (int i = 0; i < kids.size(); i++) {
                sb.append(pad2).append("  ");
                nodeToJson(kids.get(i), sb, indent + 4);
                if (i < kids.size() - 1) sb.append(",");
                sb.append("\n");
            }
            sb.append(pad2).append("]");
        }
        sb.append("\n").append(pad).append("}");
    }

    private static String jsonStr(String s) {
        if (s == null) return "\"\"";
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
    }

    // ── JSON deserialization ──────────────────────────────────────────────

    private static Repository fromJson(String json) {
        JsonReader r = new JsonReader(json.trim());
        r.expect('{');
        String repoName = "MyProject";

        while (r.peek() != '}') {
            String key = r.readString();
            r.expect(':');
            if ("name".equals(key)) {
                repoName = r.readString();
            } else if ("root".equals(key)) {
                // read root node below
                break;
            } else {
                r.skipValue();
            }
            if (r.peek() == ',') r.consume();
        }

        Repository repo = new Repository(repoName);
        // We've consumed up to "root":, now read the root node object
        // and populate repo.getRoot() in-place
        readNodeInto(r, repo.getRoot());

        return repo;
    }

    /** Read a JSON node object into an existing FileNode (for root) or create new ones. */
    private static void readNodeInto(JsonReader r, FileNode target) {
        r.expect('{');
        String name     = target.getName();
        String type     = "DIRECTORY";
        String path     = "";
        long   size     = 0;

        while (r.peek() != '}') {
            String key = r.readString();
            r.expect(':');
            switch (key) {
                case "name"     -> name = r.readString();
                case "type"     -> type = r.readString();
                case "path"     -> path = r.readString();
                case "size"     -> size = r.readLong();
                case "children" -> {
                    r.expect('[');
                    while (r.peek() != ']') {
                        FileNode child = readChildNode(r, target);
                        if (child != null) target.addChild(child);
                        if (r.peek() == ',') r.consume();
                    }
                    r.expect(']');
                }
                default -> r.skipValue();
            }
            if (r.peek() == ',') r.consume();
        }
        r.expect('}');
    }

    private static FileNode readChildNode(JsonReader r, FileNode parent) {
        r.expect('{');
        String name = "";
        String type = "DIRECTORY";
        String path = "";
        long   size = 0;
        java.util.List<Object[]> childData = new java.util.ArrayList<>(); // deferred

        while (r.peek() != '}') {
            String key = r.readString();
            r.expect(':');
            switch (key) {
                case "name" -> name = r.readString();
                case "type" -> type = r.readString();
                case "path" -> path = r.readString();
                case "size" -> size = r.readLong();
                case "children" -> {
                    // collect raw JSON for children — parse after node is built
                    childData.add(new Object[]{ r.extractArray() });
                }
                default -> r.skipValue();
            }
            if (r.peek() == ',') r.consume();
        }
        r.expect('}');

        FileNode node;
        if ("FILE".equals(type)) {
            File srcFile = path.isEmpty() ? null : new File(path);
            node = new FileNode(name, srcFile, parent);
            node.setSize(size);
        } else {
            node = new FileNode(name, parent);
        }

        // Parse children JSON we deferred
        for (Object[] arr : childData) {
            String childrenJson = (String) arr[0];
            JsonReader cr = new JsonReader(childrenJson);
            cr.expect('[');
            while (cr.peek() != ']') {
                FileNode child = readChildNode(cr, node);
                if (child != null) node.addChild(child);
                if (cr.peek() == ',') cr.consume();
            }
        }

        return node;
    }

    // ── Minimal JSON reader ───────────────────────────────────────────────

    private static class JsonReader {
        private final String src;
        private int pos = 0;

        JsonReader(String src) { this.src = src; }

        char peek() {
            skipWs();
            return pos < src.length() ? src.charAt(pos) : '\0';
        }

        void consume() { pos++; }

        void expect(char c) {
            skipWs();
            if (pos >= src.length() || src.charAt(pos) != c)
                throw new IllegalStateException("Expected '" + c + "' at " + pos + " but got '" + (pos < src.length() ? src.charAt(pos) : "EOF") + "'");
            pos++;
        }

        String readString() {
            skipWs();
            if (src.charAt(pos) != '"') throw new IllegalStateException("Expected '\"' at " + pos);
            pos++; // skip opening quote
            StringBuilder sb = new StringBuilder();
            while (pos < src.length()) {
                char c = src.charAt(pos++);
                if (c == '"') break;
                if (c == '\\') {
                    char esc = src.charAt(pos++);
                    switch (esc) {
                        case 'n' -> sb.append('\n');
                        case 't' -> sb.append('\t');
                        case '\\' -> sb.append('\\');
                        case '"'  -> sb.append('"');
                        default   -> sb.append(esc);
                    }
                } else {
                    sb.append(c);
                }
            }
            return sb.toString();
        }

        long readLong() {
            skipWs();
            StringBuilder sb = new StringBuilder();
            while (pos < src.length() && (Character.isDigit(src.charAt(pos)) || src.charAt(pos) == '-'))
                sb.append(src.charAt(pos++));
            return sb.length() == 0 ? 0 : Long.parseLong(sb.toString());
        }

        void skipValue() {
            skipWs();
            char c = src.charAt(pos);
            if (c == '"')      { readString(); return; }
            if (c == '{')      { skipObject(); return; }
            if (c == '[')      { skipArray();  return; }
            // number / true / false / null
            while (pos < src.length() && ",}]".indexOf(src.charAt(pos)) < 0) pos++;
        }

        void skipObject() {
            expect('{');
            while (peek() != '}') { skipValue(); if (peek() == ':') { consume(); skipValue(); } if (peek() == ',') consume(); }
            expect('}');
        }

        void skipArray() {
            expect('[');
            while (peek() != ']') { skipValue(); if (peek() == ',') consume(); }
            expect(']');
        }

        /** Extract the raw JSON text of the next array (including brackets). */
        String extractArray() {
            skipWs();
            int start = pos;
            skipArray();
            return src.substring(start, pos);
        }

        private void skipWs() {
            while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) pos++;
        }
    }
}
