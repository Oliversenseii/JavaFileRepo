package com.filerepo.view;

import com.filerepo.controller.RepositoryController;
import com.filerepo.model.FileNode;
import com.filerepo.util.FileTypeUtil;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.tree.*;
import java.awt.*;
import java.awt.datatransfer.*;
import java.awt.dnd.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;
import java.util.List;

public class MainWindow extends JFrame {

    private static final Color BG_PRIMARY   = new Color(0xFFFFFF);
    private static final Color BG_SECONDARY = new Color(0xF6F8FA);
    private static final Color BG_SIDEBAR   = new Color(0xF0F2F5);
    private static final Color BORDER_CLR   = new Color(0xD0D7DE);
    private static final Color ACCENT_BLUE  = new Color(0x0969DA);
    private static final Color TEXT_PRIMARY = new Color(0x1F2328);
    private static final Color TEXT_MUTED   = new Color(0x656D76);
    private static final Color FOLDER_CLR   = new Color(0xEF9F27);

    private final RepositoryController ctrl;

    private FileTreeModel  treeModel;
    private JTree          sideTree;
    private FileTableModel tableModel;
    private JTable         fileTable;
    private JLabel         lblPath;
    private JLabel         lblStats;
    private JScrollPane    tableScroll;
    private JPanel         centerCard;

    public MainWindow(RepositoryController controller) {
        this.ctrl = controller;
        ctrl.setOnRepoChanged(event -> {
            switch (event) {
                case FULL_REFRESH -> refreshAll();
                case TABLE_ONLY  -> refreshTable();
            }
        });
        initUI();
        refreshAll();
        showSaveInfo();
    }

    private void initUI() {
        setTitle("JavaFileRepo - Project File Repository");
        setSize(1000, 640);
        setMinimumSize(new Dimension(720, 480));
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                ctrl.saveNow();
                dispose();
                System.exit(0);
            }
        });
        setLocationRelativeTo(null);
        getContentPane().setBackground(BG_PRIMARY);
        setLayout(new BorderLayout());
        add(buildTopBar(), BorderLayout.NORTH);
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, buildSidebar(), buildMainPanel());
        split.setDividerLocation(220);
        split.setDividerSize(1);
        split.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER_CLR));
        add(split, BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);
    }

    private JPanel buildTopBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(BG_SECONDARY);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_CLR),
                new EmptyBorder(8, 14, 8, 14)));
        JLabel title = new JLabel("JavaFileRepo");
        title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
        title.setForeground(TEXT_PRIMARY);
        bar.add(title, BorderLayout.WEST);
        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        btnPanel.setOpaque(false);
        btnPanel.add(makeBtn("+ New Folder", ACCENT_BLUE,         Color.WHITE, e -> doNewFolder()));
        btnPanel.add(makeBtn("Upload Files",  new Color(0x2DA44E), Color.WHITE, e -> doUploadFiles()));
        btnPanel.add(makeBtn("Upload Folder", new Color(0x8250DF), Color.WHITE, e -> doUploadFolder()));
        btnPanel.add(makeBtn("Download ZIP",  new Color(0xCF222E), Color.WHITE, e -> doDownloadZip()));
        bar.add(btnPanel, BorderLayout.EAST);
        return bar;
    }

    private JScrollPane buildSidebar() {
        treeModel = new FileTreeModel(ctrl.getRepo().getRoot());
        sideTree  = new JTree(treeModel);
        sideTree.setRootVisible(true);
        sideTree.setShowsRootHandles(true);
        sideTree.setCellRenderer(new FileTreeCellRenderer());
        sideTree.setBackground(BG_SIDEBAR);
        sideTree.setRowHeight(24);
        sideTree.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        sideTree.setBorder(new EmptyBorder(6, 4, 6, 4));
        sideTree.addTreeSelectionListener(e -> {
            TreePath path = e.getPath();
            if (path == null) return;
            Object last = path.getLastPathComponent();
            if (last instanceof FileTreeModel.FileTreeAdapter adapter) {
                FileNode node = adapter.getFileNode();
                if (node.isDirectory()) { ctrl.navigateTo(node); refreshBreadcrumb(); }
            }
        });
        sideTree.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e)  { if (e.isPopupTrigger()) showTreePopup(e); }
            @Override public void mouseReleased(MouseEvent e) { if (e.isPopupTrigger()) showTreePopup(e); }
        });
        JScrollPane scroll = new JScrollPane(sideTree);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setPreferredSize(new Dimension(220, 0));
        return scroll;
    }

    private JPanel buildMainPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(BG_PRIMARY);
        lblPath = new JLabel();
        lblPath.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        lblPath.setForeground(TEXT_MUTED);
        lblPath.setBorder(new EmptyBorder(6, 14, 6, 14));
        JPanel pathBar = new JPanel(new BorderLayout());
        pathBar.setBackground(BG_SECONDARY);
        pathBar.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_CLR));
        pathBar.add(lblPath, BorderLayout.WEST);
        panel.add(pathBar, BorderLayout.NORTH);

        tableModel = new FileTableModel();
        fileTable  = new JTable(tableModel);
        fileTable.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        fileTable.setRowHeight(28);
        fileTable.setShowGrid(false);
        fileTable.setIntercellSpacing(new Dimension(0, 0));
        fileTable.setBackground(BG_PRIMARY);
        fileTable.setSelectionBackground(new Color(0xDDF4FF));
        fileTable.setSelectionForeground(TEXT_PRIMARY);
        fileTable.getTableHeader().setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        fileTable.getTableHeader().setBackground(BG_SECONDARY);
        fileTable.getTableHeader().setForeground(TEXT_MUTED);
        fileTable.getTableHeader().setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_CLR));
        fileTable.getColumnModel().getColumn(0).setPreferredWidth(340);
        fileTable.getColumnModel().getColumn(1).setPreferredWidth(160);
        fileTable.getColumnModel().getColumn(2).setPreferredWidth(90);
        fileTable.getColumnModel().getColumn(0).setCellRenderer(new NameCellRenderer());

        fileTable.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int row = fileTable.rowAtPoint(e.getPoint());
                if (row < 0) return;
                FileNode node = tableModel.getNodeAt(row);
                if (e.getClickCount() == 2) {
                    if (node.isDirectory()) {
                        ctrl.navigateTo(node); refreshBreadcrumb(); selectTreeNode(node);
                    } else {
                        showFileModal(node);
                    }
                }
                if (e.getButton() == MouseEvent.BUTTON3) showTablePopup(e);
            }
            @Override public void mousePressed(MouseEvent e)  { if (e.isPopupTrigger()) showTablePopup(e); }
            @Override public void mouseReleased(MouseEvent e) { if (e.isPopupTrigger()) showTablePopup(e); }
        });

        tableScroll = new JScrollPane(fileTable);
        tableScroll.setBorder(BorderFactory.createEmptyBorder());
        centerCard = new JPanel(new CardLayout());
        centerCard.add(tableScroll, "table");
        centerCard.add(buildDropHint(), "hint");
        panel.add(centerCard, BorderLayout.CENTER);
        new DropTarget(centerCard, DnDConstants.ACTION_COPY, new DropTargetAdapter() {
            @Override public void drop(DropTargetDropEvent e) { handleDrop(e); }
        });
        return panel;
    }

    // ── FILE VIEWER MODAL ─────────────────────────────────────────────────

    private void showFileModal(FileNode node) {
        JDialog dialog = new JDialog(this, node.getName(), true);
        dialog.setSize(800, 560);
        dialog.setLocationRelativeTo(this);
        dialog.setLayout(new BorderLayout());

        // Header
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(BG_SECONDARY);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_CLR),
                new EmptyBorder(10, 14, 10, 14)));

        JLabel nameLabel = new JLabel(node.getName());
        nameLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        nameLabel.setForeground(TEXT_PRIMARY);
        header.add(nameLabel, BorderLayout.WEST);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btnRow.setOpaque(false);
        JButton copyBtn = makeBtn("Copy Content", ACCENT_BLUE, Color.WHITE, null);
        JButton dlBtn   = makeBtn("Download File", new Color(0x2DA44E), Color.WHITE, null);
        JButton closeBtn = makeBtn("Close", new Color(0x888780), Color.WHITE, e -> dialog.dispose());
        btnRow.add(copyBtn);
        btnRow.add(dlBtn);
        btnRow.add(closeBtn);
        header.add(btnRow, BorderLayout.EAST);
        dialog.add(header, BorderLayout.NORTH);

        // Content area
        boolean isText = isTextFile(node.getName());
        String content = isText ? readFileContent(node) : null;

        if (isText) {
            JTextArea area = new JTextArea(content);
            area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
            area.setEditable(false);
            area.setBackground(BG_PRIMARY);
            area.setForeground(TEXT_PRIMARY);
            area.setBorder(new EmptyBorder(12, 14, 12, 14));
            area.setLineWrap(true);
            area.setWrapStyleWord(true);
            JScrollPane sp = new JScrollPane(area);
            sp.setBorder(BorderFactory.createEmptyBorder());
            dialog.add(sp, BorderLayout.CENTER);

            copyBtn.addActionListener(e -> {
                Toolkit.getDefaultToolkit().getSystemClipboard()
                        .setContents(new StringSelection(content), null);
                JOptionPane.showMessageDialog(dialog, "Copied to clipboard!", "Copied", JOptionPane.INFORMATION_MESSAGE);
            });
        } else {
            // Binary / image file — show info panel
            JPanel infoPanel = new JPanel();
            infoPanel.setLayout(new BoxLayout(infoPanel, BoxLayout.Y_AXIS));
            infoPanel.setBackground(BG_PRIMARY);
            infoPanel.setBorder(new EmptyBorder(40, 20, 40, 20));

            String ext = FileTypeUtil.getExtension(node.getName()).toUpperCase();
            JLabel iconLbl = new JLabel("[" + (ext.isEmpty() ? "FILE" : ext) + "]");
            iconLbl.setFont(new Font(Font.MONOSPACED, Font.BOLD, 36));
            iconLbl.setForeground(FileTypeUtil.getIconColor(node.getName()));
            iconLbl.setAlignmentX(CENTER_ALIGNMENT);

            JLabel sizeLbl = new JLabel("Size: " + FileTypeUtil.formatSize(node.getSize()));
            sizeLbl.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
            sizeLbl.setForeground(TEXT_MUTED);
            sizeLbl.setAlignmentX(CENTER_ALIGNMENT);

            JLabel noteLbl = new JLabel("Binary file — use Download to open it.");
            noteLbl.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
            noteLbl.setForeground(TEXT_MUTED);
            noteLbl.setAlignmentX(CENTER_ALIGNMENT);

            infoPanel.add(Box.createVerticalGlue());
            infoPanel.add(iconLbl);
            infoPanel.add(Box.createVerticalStrut(12));
            infoPanel.add(sizeLbl);
            infoPanel.add(Box.createVerticalStrut(6));
            infoPanel.add(noteLbl);
            infoPanel.add(Box.createVerticalGlue());
            dialog.add(infoPanel, BorderLayout.CENTER);

            copyBtn.setEnabled(false);
        }

        // Download button — works for all file types
        dlBtn.addActionListener(e -> {
            if (node.getSourceFile() == null || !node.getSourceFile().exists()) {
                JOptionPane.showMessageDialog(dialog, "Original file not found on disk.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            JFileChooser fc = new JFileChooser();
            fc.setSelectedFile(new File(node.getName()));
            fc.setDialogTitle("Save File As");
            if (fc.showSaveDialog(dialog) == JFileChooser.APPROVE_OPTION) {
                try {
                    Files.copy(node.getSourceFile().toPath(), fc.getSelectedFile().toPath(),
                            StandardCopyOption.REPLACE_EXISTING);
                    JOptionPane.showMessageDialog(dialog, "Saved to:\n" + fc.getSelectedFile().getAbsolutePath(),
                            "Download Complete", JOptionPane.INFORMATION_MESSAGE);
                } catch (IOException ex) {
                    JOptionPane.showMessageDialog(dialog, "Error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        });

        // Status bar in modal
        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(BG_SECONDARY);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER_CLR),
                new EmptyBorder(4, 14, 4, 14)));
        String pathStr = node.getSourceFile() != null ? node.getSourceFile().getAbsolutePath() : node.getName();
        JLabel pathLbl = new JLabel(pathStr);
        pathLbl.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        pathLbl.setForeground(TEXT_MUTED);
        footer.add(pathLbl, BorderLayout.WEST);
        dialog.add(footer, BorderLayout.SOUTH);

        dialog.setVisible(true);
    }

    private boolean isTextFile(String name) {
        String ext = FileTypeUtil.getExtension(name);
        return switch (ext) {
            case "java","js","ts","html","htm","css","xml","json","yaml","yml",
                 "md","txt","properties","gradle","bat","sh","py","cpp","c","h",
                 "cs","rb","php","sql","kt","swift","rs","go","pom","log","ini",
                 "cfg","toml","env","csv","tsv","r","pl","lua","dart","vb","asm" -> true;
            default -> false;
        };
    }

    private String readFileContent(FileNode node) {
        if (node.getSourceFile() == null || !node.getSourceFile().exists())
            return "(File not found on disk)";
        try {
            return new String(Files.readAllBytes(node.getSourceFile().toPath()));
        } catch (IOException e) {
            return "(Cannot read file: " + e.getMessage() + ")";
        }
    }

    // ── Drop hint ─────────────────────────────────────────────────────────

    private JPanel buildDropHint() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(BG_PRIMARY);
        p.setBorder(new EmptyBorder(60, 20, 60, 20));
        JLabel icon  = new JLabel("[ Drop Files Here ]");
        icon.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 20));
        icon.setForeground(ACCENT_BLUE);
        icon.setAlignmentX(CENTER_ALIGNMENT);
        JLabel title = new JLabel("Drag & drop files or folders here");
        title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
        title.setForeground(TEXT_PRIMARY);
        title.setAlignmentX(CENTER_ALIGNMENT);
        JLabel sub = new JLabel("or use the Upload buttons above");
        sub.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        sub.setForeground(TEXT_MUTED);
        sub.setAlignmentX(CENTER_ALIGNMENT);
        p.add(Box.createVerticalGlue());
        p.add(icon); p.add(Box.createVerticalStrut(12));
        p.add(title); p.add(Box.createVerticalStrut(6));
        p.add(sub); p.add(Box.createVerticalGlue());
        return p;
    }

    private JPanel buildStatusBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(BG_SECONDARY);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER_CLR),
                new EmptyBorder(4, 4, 4, 4)));
        lblStats = new JLabel();
        lblStats.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        lblStats.setForeground(TEXT_MUTED);
        bar.add(lblStats, BorderLayout.WEST);
        JLabel saveLbl = new JLabel("Auto-saved  ");
        saveLbl.setFont(new Font(Font.SANS_SERIF, Font.ITALIC, 11));
        saveLbl.setForeground(new Color(0x2DA44E));
        bar.add(saveLbl, BorderLayout.EAST);
        return bar;
    }

    // ── Actions ───────────────────────────────────────────────────────────

    private void doNewFolder() {
        String name = JOptionPane.showInputDialog(this,
                "Folder name (use / for sub-paths, e.g. src/main/java):",
                "New Folder", JOptionPane.PLAIN_MESSAGE);
        if (name == null || name.isBlank()) return;
        String err = ctrl.createFolder(name);
        if (err != null) JOptionPane.showMessageDialog(this, err, "Error", JOptionPane.ERROR_MESSAGE);
    }

    private void doUploadFiles() {
        JFileChooser fc = new JFileChooser();
        fc.setMultiSelectionEnabled(true);
        fc.setDialogTitle("Select Files to Upload");
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION)
            ctrl.uploadFiles(fc.getSelectedFiles());
    }

    private void doUploadFolder() {
        JFileChooser fc = new JFileChooser();
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        fc.setDialogTitle("Select Folder to Upload");
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION)
            ctrl.uploadFolder(fc.getSelectedFile());
    }

    private void doDownloadZip() {
        if (ctrl.getRepo().countFiles() == 0) {
            JOptionPane.showMessageDialog(this, "No files yet!\nUpload some files first.",
                    "Nothing to ZIP", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File(ctrl.getRepo().getName() + ".zip"));
        fc.setDialogTitle("Save ZIP As");
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File dest = fc.getSelectedFile();
        if (!dest.getName().toLowerCase().endsWith(".zip"))
            dest = new File(dest.getAbsolutePath() + ".zip");
        final File finalDest = dest;
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        ctrl.downloadZip(finalDest,
            () -> { setCursor(Cursor.getDefaultCursor());
                    JOptionPane.showMessageDialog(this, "ZIP saved to:\n" + finalDest.getAbsolutePath(),
                            "Download Complete", JOptionPane.INFORMATION_MESSAGE); },
            err -> { setCursor(Cursor.getDefaultCursor());
                     JOptionPane.showMessageDialog(this, "Error:\n" + err.getMessage(),
                            "Error", JOptionPane.ERROR_MESSAGE); });
    }

    private void doDeleteSelected() {
        int row = fileTable.getSelectedRow();
        if (row < 0) return;
        FileNode node = tableModel.getNodeAt(row);
        int c = JOptionPane.showConfirmDialog(this, "Delete \"" + node.getName() + "\"?",
                "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (c == JOptionPane.YES_OPTION) ctrl.deleteNode(node);
    }

    private void doRenameSelected() {
        int row = fileTable.getSelectedRow();
        if (row < 0) return;
        FileNode node = tableModel.getNodeAt(row);
        String newName = JOptionPane.showInputDialog(this,
                "Rename \"" + node.getName() + "\" to:", node.getName());
        if (newName == null) return;
        String err = ctrl.renameNode(node, newName);
        if (err != null) JOptionPane.showMessageDialog(this, err, "Error", JOptionPane.ERROR_MESSAGE);
    }

    @SuppressWarnings("unchecked")
    private void handleDrop(DropTargetDropEvent e) {
        try {
            e.acceptDrop(DnDConstants.ACTION_COPY);
            List<File> files = (List<File>) e.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
            File[] onlyFiles = files.stream().filter(File::isFile).toArray(File[]::new);
            if (onlyFiles.length > 0) ctrl.uploadFiles(onlyFiles);
            files.stream().filter(File::isDirectory).forEach(d -> ctrl.uploadFolder(d));
            e.dropComplete(true);
        } catch (Exception ex) { e.dropComplete(false); }
    }

    private void showTablePopup(MouseEvent e) {
        int row = fileTable.rowAtPoint(e.getPoint());
        if (row >= 0) fileTable.setRowSelectionInterval(row, row);
        FileNode node = row >= 0 ? tableModel.getNodeAt(row) : null;
        JPopupMenu menu = new JPopupMenu();
        if (node != null && node.isFile()) {
            JMenuItem view = new JMenuItem("View File");
            view.addActionListener(ev -> showFileModal(node));
            menu.add(view);
            menu.addSeparator();
        }
        JMenuItem rename = new JMenuItem("Rename");
        JMenuItem delete = new JMenuItem("Delete");
        rename.addActionListener(ev -> doRenameSelected());
        delete.addActionListener(ev -> doDeleteSelected());
        menu.add(rename); menu.addSeparator(); menu.add(delete);
        menu.show(e.getComponent(), e.getX(), e.getY());
    }

    private void showTreePopup(MouseEvent e) {
        TreePath path = sideTree.getPathForLocation(e.getX(), e.getY());
        if (path == null) return;
        sideTree.setSelectionPath(path);
        Object comp = path.getLastPathComponent();
        if (!(comp instanceof FileTreeModel.FileTreeAdapter adapter)) return;
        FileNode node = adapter.getFileNode();
        JPopupMenu menu = new JPopupMenu();
        JMenuItem newFolder = new JMenuItem("New Folder Here");
        JMenuItem delete    = new JMenuItem("Delete Folder");
        newFolder.addActionListener(ev -> { ctrl.navigateTo(node); doNewFolder(); });
        delete.addActionListener(ev -> {
            if (node == ctrl.getRepo().getRoot()) {
                JOptionPane.showMessageDialog(this, "Cannot delete root."); return;
            }
            int c = JOptionPane.showConfirmDialog(this,
                    "Delete folder \"" + node.getName() + "\" and all its contents?",
                    "Confirm", JOptionPane.YES_NO_OPTION);
            if (c == JOptionPane.YES_OPTION) ctrl.deleteFolder(node);
        });
        menu.add(newFolder); menu.addSeparator(); menu.add(delete);
        menu.show(e.getComponent(), e.getX(), e.getY());
    }

    // ── Refresh ───────────────────────────────────────────────────────────

    private void refreshAll() {
        treeModel.reload(); expandAllTree(); refreshBreadcrumb(); refreshTable(); refreshStats();
    }

    private void refreshTable() {
        List<FileNode> items = ctrl.getCurrentChildren();
        tableModel.setItems(items);
        ((CardLayout) centerCard.getLayout()).show(centerCard, items.isEmpty() ? "hint" : "table");
    }

    private void refreshBreadcrumb() { lblPath.setText(ctrl.getBreadcrumb()); }
    private void refreshStats()      { lblStats.setText(ctrl.getStatusText()); }
    private void expandAllTree()     { for (int i = 0; i < sideTree.getRowCount(); i++) sideTree.expandRow(i); }
    private void showSaveInfo()      { setTitle("JavaFileRepo  —  auto-save: " + ctrl.getSavePath()); }

    private void selectTreeNode(FileNode target) {
        selectInTree(treeModel.getRoot(), new TreePath(treeModel.getRoot()), target);
    }

    private boolean selectInTree(Object node, TreePath path, FileNode target) {
        if (node instanceof FileTreeModel.FileTreeAdapter adapter) {
            if (adapter.getFileNode() == target) { sideTree.setSelectionPath(path); return true; }
            for (int i = 0; i < adapter.getChildCount(); i++) {
                TreeNode child = adapter.getChildAt(i);
                if (selectInTree(child, path.pathByAddingChild(child), target)) return true;
            }
        }
        return false;
    }

    // ── Renderers / helpers ───────────────────────────────────────────────

    private class NameCellRenderer extends javax.swing.table.DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean selected, boolean hasFocus, int row, int col) {
            super.getTableCellRendererComponent(table, value, selected, hasFocus, row, col);
            FileNode node = tableModel.getNodeAt(row);
            setBorder(new EmptyBorder(0, 10, 0, 4));
            if (node.isDirectory()) {
                setText("[DIR]  " + node.getName());
                setForeground(selected ? TEXT_PRIMARY : FOLDER_CLR);
            } else {
                String ext = FileTypeUtil.getExtension(node.getName()).toUpperCase();
                setText("[" + (ext.isEmpty() ? "?" : ext) + "]  " + node.getName());
                setForeground(selected ? TEXT_PRIMARY : FileTypeUtil.getIconColor(node.getName()));
            }
            return this;
        }
    }

    private JButton makeBtn(String text, Color bg, Color fg, ActionListener al) {
        JButton btn = new JButton(text);
        btn.setBackground(bg); btn.setForeground(fg);
        btn.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        btn.setBorder(new EmptyBorder(6, 14, 6, 14));
        btn.setFocusPainted(false); btn.setOpaque(true);
        btn.setContentAreaFilled(true); btn.setBorderPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        if (al != null) btn.addActionListener(al);
        btn.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { btn.setBackground(bg.darker()); }
            @Override public void mouseExited(MouseEvent e)  { btn.setBackground(bg); }
        });
        return btn;
    }
}
