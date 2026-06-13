package com.filerepo.service;

import com.filerepo.model.FileNode;
import com.filerepo.model.Repository;

import java.io.*;
import java.util.zip.*;

/**
 * SERVICE: ZIP creation logic.
 * No UI dependencies — called by the Controller.
 */
public class ZipService {

    /**
     * Compress the entire repository tree into a ZIP file.
     *
     * @param repo        source repository
     * @param destination target .zip file
     * @throws IOException on any I/O failure
     */
    public void zipRepository(Repository repo, File destination) throws IOException {
        try (ZipOutputStream zos = openZip(destination)) {
            writeNode(zos, repo.getRoot(), "");
        }
    }

    /**
     * Compress only a specific subtree (folder or single file).
     *
     * @param node        root of the subtree
     * @param destination target .zip file
     * @throws IOException on any I/O failure
     */
    public void zipNode(FileNode node, File destination) throws IOException {
        try (ZipOutputStream zos = openZip(destination)) {
            if (node.isDirectory()) writeNode(zos, node, "");
            else                    addFileEntry(zos, node, node.getName());
        }
    }

    // ── Private helpers ───────────────────────────────────────────────────

    private ZipOutputStream openZip(File dest) throws IOException {
        ZipOutputStream zos = new ZipOutputStream(
                new BufferedOutputStream(new FileOutputStream(dest)));
        zos.setLevel(Deflater.BEST_COMPRESSION);
        return zos;
    }

    private void writeNode(ZipOutputStream zos, FileNode node, String prefix) throws IOException {
        for (FileNode child : node.getChildrenSorted()) {
            String entryName = prefix.isEmpty() ? child.getName() : prefix + "/" + child.getName();
            if (child.isDirectory()) {
                zos.putNextEntry(new ZipEntry(entryName + "/"));
                zos.closeEntry();
                writeNode(zos, child, entryName);
            } else {
                addFileEntry(zos, child, entryName);
            }
        }
    }

    private void addFileEntry(ZipOutputStream zos, FileNode node, String entryName) throws IOException {
        if (node.getSourceFile() == null || !node.getSourceFile().exists()) return;
        ZipEntry entry = new ZipEntry(entryName);
        entry.setSize(node.getSourceFile().length());
        zos.putNextEntry(entry);
        try (BufferedInputStream bis = new BufferedInputStream(new FileInputStream(node.getSourceFile()))) {
            byte[] buf = new byte[8192];
            int read;
            while ((read = bis.read(buf)) != -1) zos.write(buf, 0, read);
        }
        zos.closeEntry();
    }

    /** Human-readable file size. */
    public static String formatSize(long bytes) {
        if (bytes < 1024)            return bytes + " B";
        if (bytes < 1024 * 1024)     return String.format("%.1f KB", bytes / 1024.0);
        return                              String.format("%.2f MB", bytes / (1024.0 * 1024));
    }
}
