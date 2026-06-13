package com.filerepo.view;

import com.filerepo.model.FileNode;

import javax.swing.*;
import javax.swing.tree.DefaultTreeCellRenderer;
import java.awt.*;

/**
 * VIEW (sub-component): Custom renderer that colours tree nodes.
 */
public class FileTreeCellRenderer extends DefaultTreeCellRenderer {

    private static final Color FOLDER_COLOR = new Color(0xEF9F27);
    private static final Color TEXT_NORMAL  = new Color(0x1F2328);

    @Override
    public Component getTreeCellRendererComponent(
            JTree tree, Object value, boolean selected,
            boolean expanded, boolean leaf, int row, boolean hasFocus) {

        super.getTreeCellRendererComponent(tree, value, selected, expanded, leaf, row, hasFocus);

        if (value instanceof FileTreeModel.FileTreeAdapter adapter) {
            FileNode node = adapter.getFileNode();
            setText(node.getName());
            setForeground(selected ? Color.WHITE : (node.isDirectory() ? FOLDER_COLOR : TEXT_NORMAL));
            setFont(getFont().deriveFont(node.isDirectory() ? Font.BOLD : Font.PLAIN));
        }
        return this;
    }
}
