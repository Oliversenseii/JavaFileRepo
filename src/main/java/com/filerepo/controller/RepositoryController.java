package com.filerepo.controller;

import com.filerepo.model.FileNode;
import com.filerepo.model.Repository;
import com.filerepo.persistence.RepositoryStore;
import com.filerepo.service.ZipService;

import javax.swing.*;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;

/**
 * CONTROLLER: The single bridge between Model and View.
 *
 * Responsibilities:
 *   - Owns the Repository (model) instance
 *   - Executes all user actions (create folder, upload, delete, rename, zip)
 *   - Calls RepositoryStore to auto-save after every mutation
 *   - Notifies the View via a simple callback (onRepoChanged)
 *
 * The View never touches the Model directly.
 */
public class RepositoryController {

    private Repository repo;
    private FileNode   currentDir;

    private final ZipService zipService = new ZipService();

    /** View registers this callback; controller calls it after every state change. */
    private Consumer<ChangeEvent> onRepoChanged;

    public enum ChangeEvent { FULL_REFRESH, TABLE_ONLY }

    // ── Lifecycle ─────────────────────────────────────────────────────────

    public RepositoryController() {
        loadOrCreateRepo();
    }

    public void setOnRepoChanged(Consumer<ChangeEvent> callback) {
        this.onRepoChanged = callback;
    }

    // ── Query API (View reads these) ──────────────────────────────────────

    public Repository getRepo()       { return repo; }
    public FileNode   getCurrentDir() { return currentDir; }

    public List<FileNode> getCurrentChildren() {
        return currentDir.getChildrenSorted();
    }

    public String getBreadcrumb() {
        if (currentDir == repo.getRoot()) return "root";
        return "root / " + currentDir.getFullPath().replace("/", " / ");
    }

    public String getStatusText() {
        return String.format("  Files: %d   Folders: %d   Size: %s",
                repo.countFiles(),
                repo.countDirectories(),
                ZipService.formatSize(repo.totalSize()));
    }

    // ── Navigation ────────────────────────────────────────────────────────

    public void navigateTo(FileNode dir) {
        if (dir != null && dir.isDirectory()) {
            currentDir = dir;
            notify(ChangeEvent.TABLE_ONLY);
        }
    }

    // ── Actions ───────────────────────────────────────────────────────────

    /**
     * Create a new folder (or nested path like "src/main/java") under currentDir.
     * Returns an error message string on failure, or null on success.
     */
    public String createFolder(String rawPath) {
        if (rawPath == null || rawPath.isBlank()) return "Folder name cannot be empty.";
        String[] parts = rawPath.replace("\\", "/").split("/");
        FileNode node = currentDir;
        for (String part : parts) {
            if (part.isBlank()) continue;
            FileNode existing = node.getChild(part);
            if (existing == null) {
                FileNode newDir = new FileNode(part, node);
                node.addChild(newDir);
                node = newDir;
            } else if (existing.isDirectory()) {
                node = existing;
            } else {
                return "'" + part + "' already exists as a file.";
            }
        }
        saveAndNotify(ChangeEvent.FULL_REFRESH);
        return null;
    }

    /** Add one or more real files to currentDir. */
    public void uploadFiles(File[] files) {
        for (File f : files) {
            currentDir.addChild(new FileNode(f.getName(), f, currentDir));
        }
        saveAndNotify(ChangeEvent.FULL_REFRESH);
    }

    /** Mirror a real directory into currentDir. */
    public void uploadFolder(File dir) {
        repo.addDirectory(currentDir, dir);
        saveAndNotify(ChangeEvent.FULL_REFRESH);
    }

    /**
     * Delete a node from currentDir.
     * Returns false if node was not found.
     */
    public boolean deleteNode(FileNode node) {
        boolean removed = currentDir.removeChild(node.getName());
        if (removed) {
            // If we just deleted currentDir (shouldn't happen, but guard)
            if (!isAncestorOfCurrent(repo.getRoot())) {
                currentDir = repo.getRoot();
            }
            saveAndNotify(ChangeEvent.FULL_REFRESH);
        }
        return removed;
    }

    /**
     * Delete a folder from the sidebar (may not equal currentDir).
     */
    public void deleteFolder(FileNode folder) {
        if (folder == repo.getRoot()) return;
        if (folder.getParent() != null) {
            folder.getParent().removeChild(folder.getName());
        }
        // If currentDir was inside the deleted folder, navigate up
        if (!isAncestorOfCurrent(repo.getRoot())) {
            currentDir = repo.getRoot();
        }
        saveAndNotify(ChangeEvent.FULL_REFRESH);
    }

    /**
     * Rename a node.
     * Returns an error string on conflict, or null on success.
     */
    public String renameNode(FileNode node, String newName) {
        if (newName == null || newName.isBlank()) return "Name cannot be empty.";
        if (newName.equals(node.getName()))        return null; // no-op
        if (currentDir.getChild(newName) != null)  return "'" + newName + "' already exists.";
        currentDir.removeChild(node.getName());
        node.setName(newName);
        currentDir.addChild(node);
        saveAndNotify(ChangeEvent.FULL_REFRESH);
        return null;
    }

    /**
     * Create a ZIP of the entire repository in a background thread.
     * Calls successCallback on the EDT when done.
     */
    public void downloadZip(File destination, Runnable onSuccess, Consumer<Exception> onError) {
        SwingWorker<Void, Void> worker = new SwingWorker<>() {
            Exception err;
            @Override protected Void doInBackground() {
                try { zipService.zipRepository(repo, destination); }
                catch (IOException e) { err = e; }
                return null;
            }
            @Override protected void done() {
                if (err != null) onError.accept(err);
                else             onSuccess.run();
            }
        };
        worker.execute();
    }

    // ── Persistence ───────────────────────────────────────────────────────

    /** Save immediately (call on app shutdown too). */
    public void saveNow() {
        try { RepositoryStore.save(repo); }
        catch (IOException e) { System.err.println("Auto-save failed: " + e.getMessage()); }
    }

    public String getSavePath() { return RepositoryStore.getSavePath(); }

    // ── Private helpers ───────────────────────────────────────────────────

    private void loadOrCreateRepo() {
        try {
            Repository loaded = RepositoryStore.load();
            if (loaded != null) {
                repo = loaded;
            } else {
                repo = new Repository("MyProject");
            }
        } catch (IOException e) {
            System.err.println("Could not load saved state: " + e.getMessage());
            repo = new Repository("MyProject");
        }
        currentDir = repo.getRoot();
    }

    private void saveAndNotify(ChangeEvent event) {
        saveNow();
        notify(event);
    }

    private void notify(ChangeEvent event) {
        if (onRepoChanged != null) onRepoChanged.accept(event);
    }

    /** Check that currentDir is still reachable from rootNode. */
    private boolean isAncestorOfCurrent(FileNode root) {
        FileNode c = currentDir;
        while (c != null) {
            if (c == root) return true;
            c = c.getParent();
        }
        return false;
    }
}
