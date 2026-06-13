package com.filerepo.view;

import com.filerepo.model.FileNode;

import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreeNode;
import java.util.*;

/**
 * VIEW (sub-component): Swing TreeModel backed by FileNode.
 */
public class FileTreeModel extends DefaultTreeModel {

    private final FileNode root;

    public FileTreeModel(FileNode root) {
        super(new FileTreeAdapter(root));
        this.root = root;
    }

    /** Call after any structural change to the tree. */
    public void reload() {
        setRoot(new FileTreeAdapter(root));
    }

    // ── Adapter wraps FileNode as a TreeNode ──────────────────────────────

    static class FileTreeAdapter implements TreeNode {
        private final FileNode node;
        private final List<FileTreeAdapter> kids;

        FileTreeAdapter(FileNode node) {
            this.node = node;
            this.kids = new ArrayList<>();
            for (FileNode child : node.getChildrenSorted()) {
                if (child.isDirectory()) kids.add(new FileTreeAdapter(child));
            }
        }

        public FileNode getFileNode() { return node; }

        @Override public TreeNode getChildAt(int i)    { return kids.get(i); }
        @Override public int      getChildCount()      { return kids.size(); }
        @Override public TreeNode getParent()          { return null; }  // unused
        @Override public int      getIndex(TreeNode n) { return kids.indexOf(n); }
        @Override public boolean  getAllowsChildren()  { return true; }
        @Override public boolean  isLeaf()             { return kids.isEmpty(); }
        @Override public Enumeration<? extends TreeNode> children() { return Collections.enumeration(kids); }
        @Override public String   toString()           { return node.getName(); }
    }
}
