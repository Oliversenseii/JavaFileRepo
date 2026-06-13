package com.filerepo.model;

import java.io.File;
import java.util.*;

/**
 * MODEL: Represents a single node (file or folder) in the virtual repository tree.
 * Pure data class — no UI, no I/O.
 */
public class FileNode {

    public enum NodeType { FILE, DIRECTORY }

    private String     name;
    private NodeType   type;
    private File       sourceFile;   // null for virtual folders
    private long       size;
    private final Map<String, FileNode> children = new LinkedHashMap<>();
    private FileNode   parent;

    // ── Constructors ──────────────────────────────────────────────────────

    /** Virtual directory node */
    public FileNode(String name, FileNode parent) {
        this.name   = name;
        this.type   = NodeType.DIRECTORY;
        this.parent = parent;
        this.size   = 0;
    }

    /** File node backed by a real file on disk */
    public FileNode(String name, File sourceFile, FileNode parent) {
        this.name       = name;
        this.type       = NodeType.FILE;
        this.sourceFile = sourceFile;
        this.size       = sourceFile != null ? sourceFile.length() : 0;
        this.parent     = parent;
    }

    // ── Tree mutation ─────────────────────────────────────────────────────

    public boolean addChild(FileNode child) {
        if (this.type != NodeType.DIRECTORY) return false;
        children.put(child.getName(), child);
        child.setParent(this);
        return true;
    }

    public boolean removeChild(String name) {
        return children.remove(name) != null;
    }

    public FileNode getChild(String name) {
        return children.get(name);
    }

    /** Returns children sorted: folders first (alpha), then files (alpha). */
    public List<FileNode> getChildrenSorted() {
        List<FileNode> dirs  = new ArrayList<>();
        List<FileNode> files = new ArrayList<>();
        for (FileNode n : children.values()) {
            if (n.isDirectory()) dirs.add(n);
            else                 files.add(n);
        }
        Comparator<FileNode> alpha = Comparator.comparing(FileNode::getName, String.CASE_INSENSITIVE_ORDER);
        dirs.sort(alpha);
        files.sort(alpha);
        List<FileNode> sorted = new ArrayList<>();
        sorted.addAll(dirs);
        sorted.addAll(files);
        return sorted;
    }

    // ── Queries ───────────────────────────────────────────────────────────

    public boolean isDirectory() { return type == NodeType.DIRECTORY; }
    public boolean isFile()      { return type == NodeType.FILE; }

    /** Full path from root's immediate children, e.g. "src/main/java" */
    public String getFullPath() {
        if (parent == null || parent.getParent() == null) return name;
        return parent.getFullPath() + "/" + name;
    }

    // ── Getters / setters ─────────────────────────────────────────────────

    public String   getName()       { return name; }
    public void     setName(String name) { this.name = name; }

    public NodeType getType()       { return type; }
    public File     getSourceFile() { return sourceFile; }
    public void     setSourceFile(File f) { this.sourceFile = f; this.size = f != null ? f.length() : 0; }
    public long     getSize()       { return size; }
    public void     setSize(long size) { this.size = size; }

    public FileNode getParent()     { return parent; }
    public void     setParent(FileNode parent) { this.parent = parent; }

    public Map<String, FileNode> getChildren()  { return Collections.unmodifiableMap(children); }
    public int                   getChildCount() { return children.size(); }

    @Override
    public String toString() { return name; }
}
