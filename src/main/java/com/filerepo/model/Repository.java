package com.filerepo.model;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * MODEL: Top-level domain object.
 * Holds the virtual file tree and exposes aggregate queries.
 * No UI, no persistence logic — pure domain.
 */
public class Repository {

    private String   name;
    private final FileNode root;

    public Repository(String name) {
        this.name = name;
        this.root = new FileNode("root", null);
    }

    // ── Navigation ────────────────────────────────────────────────────────

    /**
     * Navigate to path (e.g. "src/main/java"), creating directories as needed.
     * Returns the deepest node, or null on collision with an existing file.
     */
    public FileNode mkdirs(String path) {
        if (path == null || path.isBlank()) return root;
        String[] parts = path.replace("\\", "/").split("/");
        FileNode current = root;
        for (String part : parts) {
            if (part.isBlank()) continue;
            FileNode child = current.getChild(part);
            if (child == null) {
                child = new FileNode(part, current);
                current.addChild(child);
            } else if (!child.isDirectory()) {
                return null;   // path collision with a file
            }
            current = child;
        }
        return current;
    }

    /** Navigate to an existing path. Returns null if not found. */
    public FileNode navigate(String path) {
        if (path == null || path.isBlank()) return root;
        String[] parts = path.replace("\\", "/").split("/");
        FileNode current = root;
        for (String part : parts) {
            if (part.isBlank()) continue;
            current = current.getChild(part);
            if (current == null) return null;
        }
        return current;
    }

    // ── Mutation helpers ──────────────────────────────────────────────────

    /** Add (or replace) a single real file into a directory node. */
    public FileNode addFile(FileNode directory, File file) {
        if (!directory.isDirectory()) return null;
        FileNode node = new FileNode(file.getName(), file, directory);
        directory.addChild(node);
        return node;
    }

    /** Recursively mirror a real folder into the tree under parent. */
    public void addDirectory(FileNode parent, File dir) {
        if (!dir.isDirectory()) return;
        FileNode dirNode = new FileNode(dir.getName(), parent);
        parent.addChild(dirNode);
        File[] entries = dir.listFiles();
        if (entries == null) return;
        for (File entry : entries) {
            if (entry.isDirectory()) addDirectory(dirNode, entry);
            else dirNode.addChild(new FileNode(entry.getName(), entry, dirNode));
        }
    }

    // ── Aggregate queries ─────────────────────────────────────────────────

    public int countFiles()       { return countFiles(root); }
    public int countDirectories() { return countDirs(root) - 1; }   // exclude root
    public long totalSize()        { return totalSize(root); }

    public List<FileNode> getAllFiles() {
        List<FileNode> files = new ArrayList<>();
        collectFiles(root, files);
        return files;
    }

    // ── Private helpers ───────────────────────────────────────────────────

    private int countFiles(FileNode node) {
        int count = 0;
        for (FileNode child : node.getChildren().values()) {
            if (child.isFile()) count++;
            else                count += countFiles(child);
        }
        return count;
    }

    private int countDirs(FileNode node) {
        int count = node.isDirectory() ? 1 : 0;
        for (FileNode child : node.getChildren().values())
            if (child.isDirectory()) count += countDirs(child);
        return count;
    }

    private long totalSize(FileNode node) {
        long size = 0;
        for (FileNode child : node.getChildren().values()) {
            if (child.isFile()) size += child.getSize();
            else                size += totalSize(child);
        }
        return size;
    }

    private void collectFiles(FileNode node, List<FileNode> out) {
        for (FileNode child : node.getChildren().values()) {
            if (child.isFile()) out.add(child);
            else                collectFiles(child, out);
        }
    }

    // ── Getters / setters ─────────────────────────────────────────────────

    public FileNode getRoot() { return root; }
    public String   getName() { return name; }
    public void     setName(String name) { this.name = name; }
}
