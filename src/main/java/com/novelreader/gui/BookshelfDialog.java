package com.novelreader.gui;

import com.novelreader.manager.BookshelfManager;
import com.novelreader.manager.NovelDownloadManager;
import com.novelreader.model.NovelInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import java.awt.*;
import java.awt.event.*;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 书架对话框，用于显示和管理书架上的小说
 */
public class BookshelfDialog extends JDialog {
    private static final Logger logger = LoggerFactory.getLogger(BookshelfDialog.class);
    private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("yyyy-MM-dd HH:mm");
    
    private final BookshelfManager bookshelfManager;
    private final NovelDownloadManager downloadManager;
    
    private JList<String> novelList;
    private DefaultListModel<String> novelListModel;
    private JTextArea novelInfoTextArea;
    private JButton removeButton;
    private JButton downloadTxtButton;
    private JButton downloadAppleButton;
    private JButton refreshButton;
    private JButton closeButton;
    private JButton cancelDownloadButton;
    
    private NovelInfo selectedNovel;
    private JProgressBar downloadProgressBar;
    private JLabel downloadStatusLabel;
    private AtomicBoolean isDownloading;
    private String currentDownloadNovelUrl;
    private String saveDirectory;
    
    public BookshelfDialog(JFrame parent, BookshelfManager bookshelfManager, NovelDownloadManager downloadManager) {
        super(parent, "我的书架", true);
        this.bookshelfManager = bookshelfManager;
        this.downloadManager = downloadManager;
        
        // 初始化下载状态标志
        this.isDownloading = new AtomicBoolean(false);
        this.currentDownloadNovelUrl = null;
        this.saveDirectory = null;
        
        initUI();
        loadBookshelf();
        
        // 异步检查小说更新
        checkForUpdates();
        
        // 窗口关闭时不自动取消下载，允许后台继续下载
    }
    
    private void initUI() {
        setSize(800, 600);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLocationRelativeTo(getParent());
        
        // 创建主面板
        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBorder(new EmptyBorder(10, 10, 10, 10));
        
        // 创建内容区域
        JPanel contentPanel = new JPanel(new GridLayout(1, 2, 10, 0));
        
        // 小说列表
        novelListModel = new DefaultListModel<>();
        novelList = new JList<>(novelListModel);
        novelList.setFont(new Font("宋体", Font.PLAIN, 14));
        novelList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        novelList.addListSelectionListener(new ListSelectionListener() {
            @Override
            public void valueChanged(ListSelectionEvent e) {
                if (!e.getValueIsAdjusting()) {
                    updateNovelInfo();
                }
            }
        });
        
        // 添加双击打开小说
        novelList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    openSelectedNovel();
                }
            }
        });
        
        JScrollPane novelScrollPane = new JScrollPane(novelList);
        novelScrollPane.setBorder(BorderFactory.createTitledBorder("小说列表"));
        
        // 小说信息和操作区域
        JPanel infoPanel = new JPanel(new BorderLayout());
        
        novelInfoTextArea = new JTextArea();
        novelInfoTextArea.setFont(new Font("宋体", Font.PLAIN, 14));
        novelInfoTextArea.setLineWrap(true);
        novelInfoTextArea.setWrapStyleWord(true);
        novelInfoTextArea.setEditable(false);
        
        JScrollPane infoScrollPane = new JScrollPane(novelInfoTextArea);
        infoScrollPane.setBorder(BorderFactory.createTitledBorder("小说信息"));
        
        // 操作按钮面板
        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
        
        removeButton = new JButton("移除");
        removeButton.addActionListener(e -> removeSelectedNovel());
        removeButton.setEnabled(false);
        
        downloadTxtButton = new JButton("下载TXT");
        downloadTxtButton.addActionListener(e -> downloadAsTxt());
        downloadTxtButton.setEnabled(false);
        
        downloadAppleButton = new JButton("下载苹果格式");
        downloadAppleButton.addActionListener(e -> downloadAsAppleText());
        downloadAppleButton.setEnabled(false);
        
        cancelDownloadButton = new JButton("取消下载");
        cancelDownloadButton.addActionListener(e -> cancelCurrentDownload());
        cancelDownloadButton.setEnabled(false);
        
        actionPanel.add(removeButton);
        actionPanel.add(downloadTxtButton);
        actionPanel.add(downloadAppleButton);
        actionPanel.add(cancelDownloadButton);
        
        // 下载进度面板
        JPanel progressPanel = new JPanel(new BorderLayout());
        progressPanel.setBorder(new EmptyBorder(5, 5, 5, 5));
        
        downloadProgressBar = new JProgressBar(0, 100);
        downloadProgressBar.setStringPainted(true);
        downloadProgressBar.setVisible(false);
        
        downloadStatusLabel = new JLabel("");
        downloadStatusLabel.setHorizontalAlignment(SwingConstants.LEFT);
        
        progressPanel.add(downloadStatusLabel, BorderLayout.NORTH);
        progressPanel.add(downloadProgressBar, BorderLayout.CENTER);
        
        infoPanel.add(infoScrollPane, BorderLayout.CENTER);
        infoPanel.add(actionPanel, BorderLayout.SOUTH);
        infoPanel.add(progressPanel, BorderLayout.NORTH);
        
        contentPanel.add(novelScrollPane);
        contentPanel.add(infoPanel);
        
        // 底部按钮面板
        JPanel bottomPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        
        refreshButton = new JButton("刷新");
        refreshButton.addActionListener(e -> loadBookshelf());
        
        closeButton = new JButton("关闭");
        closeButton.addActionListener(e -> dispose());
        
        bottomPanel.add(refreshButton);
        bottomPanel.add(closeButton);
        
        // 组装主面板
        mainPanel.add(contentPanel, BorderLayout.CENTER);
        mainPanel.add(bottomPanel, BorderLayout.SOUTH);
        
        setContentPane(mainPanel);
    }
    
    /**
     * 加载书架上的小说
     */
    private void loadBookshelf() {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        
        try {
            List<NovelInfo> novels = bookshelfManager.getAllNovels();
            novelListModel.clear();
            
            for (NovelInfo novel : novels) {
                String displayText = novel.getTitle();
                if (novel.isHasNewChapter()) {
                    displayText += " [有更新]";
                }
                novelListModel.addElement(displayText);
            }
            
            // 清空选中状态和信息显示
            novelList.clearSelection();
            selectedNovel = null;
            novelInfoTextArea.setText("");
            updateButtonStates();
        } catch (Exception e) {
            logger.error("加载书架失败: {}", e.getMessage());
            JOptionPane.showMessageDialog(this, "加载书架失败: " + e.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
    }
    
    /**
     * 更新小说信息显示
     */
    private void updateNovelInfo() {
        int selectedIndex = novelList.getSelectedIndex();
        if (selectedIndex == -1) {
            selectedNovel = null;
            novelInfoTextArea.setText("");
            updateButtonStates();
            return;
        }
        
        List<NovelInfo> novels = bookshelfManager.getAllNovels();
        if (selectedIndex >= 0 && selectedIndex < novels.size()) {
            selectedNovel = novels.get(selectedIndex);
            
            StringBuilder infoBuilder = new StringBuilder();
            infoBuilder.append("书名：").append(selectedNovel.getTitle()).append("\n\n");
            infoBuilder.append("作者：").append(selectedNovel.getAuthor() != null ? selectedNovel.getAuthor() : "未知").append("\n\n");
            infoBuilder.append("最新章节：").append(selectedNovel.getLastChapter() != null ? selectedNovel.getLastChapter() : "未知").append("\n\n");
            infoBuilder.append("更新时间：").append(selectedNovel.getUpdateTime() != null ? 
                    DATE_FORMAT.format(java.sql.Timestamp.valueOf(selectedNovel.getUpdateTime())) : "未知").append("\n\n");
            infoBuilder.append("添加时间：").append(DATE_FORMAT.format(java.sql.Timestamp.valueOf(selectedNovel.getAddTime()))).append("\n\n");
            infoBuilder.append("来源：").append(selectedNovel.getSourceUrl()).append("\n\n");
            
            if (selectedNovel.getDescription() != null && !selectedNovel.getDescription().isEmpty()) {
                infoBuilder.append("简介：\n").append(selectedNovel.getDescription());
            }
            
            novelInfoTextArea.setText(infoBuilder.toString());
            novelInfoTextArea.setCaretPosition(0);
        } else {
            selectedNovel = null;
            novelInfoTextArea.setText("");
        }
        
        updateButtonStates();
    }
    
    /**
     * 更新按钮状态
     */
    private void updateButtonStates() {
        boolean hasSelection = selectedNovel != null;
        removeButton.setEnabled(hasSelection);
        downloadTxtButton.setEnabled(hasSelection);
        downloadAppleButton.setEnabled(hasSelection);
    }
    
    /**
     * 打开选中的小说
     */
    private void openSelectedNovel() {
        if (selectedNovel != null) {
            // 清除更新标记
            selectedNovel.setHasNewChapter(false);
            bookshelfManager.addToBookshelf(selectedNovel); // 保存更新后的状态
            dispose(); // 关闭对话框，主界面会处理打开小说
        }
    }
    
    /**
     * 移除选中的小说
     */
    private void removeSelectedNovel() {
        if (selectedNovel == null) {
            return;
        }
        
        int confirm = JOptionPane.showConfirmDialog(this, 
                "确定要从书架移除《" + selectedNovel.getTitle() + "》吗？", 
                "确认移除", JOptionPane.YES_NO_OPTION);
        
        if (confirm == JOptionPane.YES_OPTION) {
            bookshelfManager.removeFromBookshelf(selectedNovel.getSourceUrl());
            loadBookshelf(); // 重新加载书架
            JOptionPane.showMessageDialog(this, "已从书架移除", "提示", JOptionPane.INFORMATION_MESSAGE);
        }
    }
    
    /**
     * 选择保存目录
     */
    private String selectSaveDirectory() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        fileChooser.setDialogTitle("选择保存目录");
        
        // 如果之前有选择过目录，则设置为默认目录
        if (saveDirectory != null && !saveDirectory.isEmpty()) {
            File savedDir = new File(saveDirectory);
            if (savedDir.exists() && savedDir.isDirectory()) {
                fileChooser.setCurrentDirectory(savedDir);
            }
        }
        
        int result = fileChooser.showSaveDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            saveDirectory = fileChooser.getSelectedFile().getAbsolutePath();
            return saveDirectory;
        }
        return null;
    }
    
    /**
     * 取消当前下载任务
     */
    private void cancelCurrentDownload() {
        if (isDownloading.get() && currentDownloadNovelUrl != null) {
            logger.info("取消下载任务: {}", currentDownloadNovelUrl);
            downloadManager.cancelDownload(currentDownloadNovelUrl);
            
            // 重置下载状态
            isDownloading.set(false);
            currentDownloadNovelUrl = null;
            
            // 隐藏下载进度并恢复按钮状态
            hideDownloadProgress();
            
            JOptionPane.showMessageDialog(this, "下载已取消", "提示", JOptionPane.INFORMATION_MESSAGE);
        }
    }
    
    /**
     * 下载为TXT格式
     */
    private void downloadAsTxt() {
        if (selectedNovel == null) {
            return;
        }
        
        // 选择保存目录
        String saveDir = selectSaveDirectory();
        if (saveDir == null) {
            return; // 用户取消选择
        }
        
        // 让用户输入自定义文件名
        String defaultFileName = selectedNovel.getTitle() + ".txt";
        String fileName = JOptionPane.showInputDialog(this, 
                "请输入文件名：", 
                "自定义文件名", 
                JOptionPane.PLAIN_MESSAGE);
        
        // 如果用户取消或未输入文件名，则使用默认文件名
        if (fileName == null) {
            return; // 用户取消
        }
        if (fileName.trim().isEmpty()) {
            fileName = defaultFileName;
        } else if (!fileName.endsWith(".txt")) {
            fileName += ".txt";
        }
        
        // 构建完整的文件路径
        String fullFilePath = saveDir + File.separator + fileName;
        
        showDownloadProgress();
        currentDownloadNovelUrl = selectedNovel.getSourceUrl();
        isDownloading.set(true);
        downloadManager.downloadAsTxt(selectedNovel, fullFilePath, new NovelDownloadManager.DownloadCallback() {
            @Override
            public void onProgress(int current, int total, int progress) {
                SwingUtilities.invokeLater(() -> {
                    downloadProgressBar.setValue(progress);
                    downloadStatusLabel.setText(String.format("正在下载：%s (第%d章/共%d章)", 
                            selectedNovel.getTitle(), current, total));
                });
            }
            
            @Override
            public void onComplete(String filePath) {
                SwingUtilities.invokeLater(() -> {
                    hideDownloadProgress();
                    // 只提供一个按钮来查看文件位置
                    JOptionPane.showOptionDialog(BookshelfDialog.this, 
                            "下载完成！文件保存至：" + filePath, 
                            "下载完成", 
                            JOptionPane.DEFAULT_OPTION, 
                            JOptionPane.INFORMATION_MESSAGE, 
                            null, 
                            new String[]{"查看文件"}, 
                            "查看文件");
                    
                    try {
                        // 打开文件所在的文件夹
                        File file = new File(filePath);
                        Desktop.getDesktop().open(file.getParentFile());
                    } catch (Exception e) {
                        logger.error("打开文件夹失败: {}", e.getMessage());
                    }
                });
            }
            
            @Override
            public void onError(String errorMessage) {
                SwingUtilities.invokeLater(() -> {
                    hideDownloadProgress();
                    JOptionPane.showMessageDialog(BookshelfDialog.this, 
                            "下载失败: " + errorMessage, "错误", JOptionPane.ERROR_MESSAGE);
                });
            }
        });
    }
    
    /**
     * 下载为苹果文本格式
     */
    private void downloadAsAppleText() {
        if (selectedNovel == null) {
            return;
        }
        
        // 选择保存目录
        String saveDir = selectSaveDirectory();
        if (saveDir == null) {
            return; // 用户取消选择
        }
        
        // 让用户输入自定义文件名
        String defaultFileName = selectedNovel.getTitle() + "_apple.txt";
        String fileName = JOptionPane.showInputDialog(this, 
                "请输入文件名：", 
                "自定义文件名", 
                JOptionPane.PLAIN_MESSAGE);
        
        // 如果用户取消或未输入文件名，则使用默认文件名
        if (fileName == null) {
            return; // 用户取消
        }
        if (fileName.trim().isEmpty()) {
            fileName = defaultFileName;
        } else if (!fileName.endsWith(".txt")) {
            fileName += ".txt";
        }
        
        // 构建完整的文件路径
        String fullFilePath = saveDir + File.separator + fileName;
        
        showDownloadProgress();
        currentDownloadNovelUrl = selectedNovel.getSourceUrl();
        isDownloading.set(true);
        downloadManager.downloadAsAppleText(selectedNovel, fullFilePath, new NovelDownloadManager.DownloadCallback() {
            @Override
            public void onProgress(int current, int total, int progress) {
                SwingUtilities.invokeLater(() -> {
                    downloadProgressBar.setValue(progress);
                    downloadStatusLabel.setText(String.format("正在下载：%s (第%d章/共%d章)", 
                            selectedNovel.getTitle(), current, total));
                });
            }
            
            @Override
            public void onComplete(String filePath) {
                SwingUtilities.invokeLater(() -> {
                    hideDownloadProgress();
                    // 只提供一个按钮来查看文件位置
                    JOptionPane.showOptionDialog(BookshelfDialog.this, 
                            "下载完成！文件保存至：" + filePath, 
                            "下载完成", 
                            JOptionPane.DEFAULT_OPTION, 
                            JOptionPane.INFORMATION_MESSAGE, 
                            null, 
                            new String[]{"查看文件"}, 
                            "查看文件");
                    
                    try {
                        // 打开文件所在的文件夹
                        File file = new File(filePath);
                        Desktop.getDesktop().open(file.getParentFile());
                    } catch (Exception e) {
                        logger.error("打开文件夹失败: {}", e.getMessage());
                    }
                });
            }
            
            @Override
            public void onError(String errorMessage) {
                SwingUtilities.invokeLater(() -> {
                    hideDownloadProgress();
                    JOptionPane.showMessageDialog(BookshelfDialog.this, 
                            "下载失败: " + errorMessage, "错误", JOptionPane.ERROR_MESSAGE);
                });
            }
        });
    }
    
    /**
     * 显示下载进度
     */
    private void showDownloadProgress() {
        downloadProgressBar.setValue(0);
        downloadProgressBar.setVisible(true);
        downloadStatusLabel.setText("准备下载...");
        
        // 禁用操作按钮
        removeButton.setEnabled(false);
        downloadTxtButton.setEnabled(false);
        downloadAppleButton.setEnabled(false);
        refreshButton.setEnabled(false);
        closeButton.setEnabled(false);
        
        // 启用取消下载按钮
        cancelDownloadButton.setEnabled(true);
    }
    
    /**
     * 隐藏下载进度，但保留下载状态，允许后台继续下载
     */
    private void hideDownloadProgress() {
        downloadProgressBar.setVisible(false);
        downloadStatusLabel.setText("");
        
        // 恢复按钮状态
        updateButtonStates();
        refreshButton.setEnabled(true);
        closeButton.setEnabled(true);
        cancelDownloadButton.setEnabled(false);
    }
    
    /**
     * 异步检查小说更新
     */
    private void checkForUpdates() {
        // 启动后台线程检查更新
        bookshelfManager.checkForUpdates();
    }
    
    /**
     * 获取选中的小说
     * @return 选中的小说信息
     */
    public NovelInfo getSelectedNovel() {
        return selectedNovel;
    }
}