package com.filerepo.util;

import java.awt.*;

/**
 * UTIL: Stateless helpers for file-type display logic.
 */
public class FileTypeUtil {

    public static Color getIconColor(String fileName) {
        return switch (getExtension(fileName)) {
            case "java", "class" -> new Color(0xE24B4A);
            case "jar"           -> new Color(0xD85A30);
            case "xml", "pom"    -> new Color(0x1D9E75);
            case "json"          -> new Color(0xEF9F27);
            case "yml", "yaml"   -> new Color(0xEF9F27);
            case "properties"    -> new Color(0x888780);
            case "md"            -> new Color(0x378ADD);
            case "txt"           -> new Color(0x888780);
            case "gradle"        -> new Color(0x1D9E75);
            case "html", "htm"   -> new Color(0xD85A30);
            case "css"           -> new Color(0x378ADD);
            case "js"            -> new Color(0xEF9F27);
            case "png", "jpg", "jpeg", "gif" -> new Color(0x7F77DD);
            default              -> new Color(0xAAAAAA);
        };
    }

    public static String getExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot >= 0 ? fileName.substring(dot + 1).toLowerCase() : "";
    }

    public static String formatSize(long bytes) {
        if (bytes < 1024)        return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        return                          String.format("%.2f MB", bytes / (1024.0 * 1024));
    }
}
