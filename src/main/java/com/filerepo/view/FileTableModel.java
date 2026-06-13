package com.filerepo.view;

import com.filerepo.model.FileNode;
import com.filerepo.service.ZipService;

import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;

/**
 * VIEW (sub-component): Swing TableModel for the file listing panel.
 */
public class FileTableModel extends AbstractTableModel {

    private static final String[] COLUMNS = { "Name", "Type", "Size" };

    private List<FileNode> items = new ArrayList<>();

    public void setItems(List<FileNode> items) {
        this.items = items;
        fireTableDataChanged();
    }

    public FileNode getNodeAt(int row) {
        return items.get(row);
    }

    @Override public int    getRowCount()    { return items.size(); }
    @Override public int    getColumnCount() { return COLUMNS.length; }
    @Override public String getColumnName(int col) { return COLUMNS[col]; }
    @Override public boolean isCellEditable(int r, int c) { return false; }

    @Override
    public Object getValueAt(int row, int col) {
        FileNode n = items.get(row);
        return switch (col) {
            case 0 -> n.getName();
            case 1 -> n.isDirectory() ? "Folder" : fileType(n.getName());
            case 2 -> n.isDirectory() ? "" : ZipService.formatSize(n.getSize());
            default -> "";
        };
    }

    private String fileType(String name) {
        int dot = name.lastIndexOf('.');
        return dot >= 0 ? name.substring(dot + 1).toUpperCase() + " File" : "File";
    }
}
