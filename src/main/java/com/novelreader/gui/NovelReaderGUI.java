package com.novelreader.gui;

import com.novelreader.config.AppConfig;
import com.novelreader.core.NovelParser;
import com.novelreader.core.ParserFactory;
import com.novelreader.manager.BookshelfManager;
import com.novelreader.manager.NovelContentManager;
import com.novelreader.manager.NovelDownloadManager;
import com.novelreader.model.Chapter;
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
import java.util.List;
import javax.swing.Timer;
import com.novelreader.Main;

/**
 * 小说阅读器主界面
 */
public class NovelReaderGUI extends JFrame {
    private static final Logger logger = LoggerFactory.getLogger(NovelReaderGUI.class);
    
    private final BookshelfManager bookshelfManager;
    private final NovelContentManager contentManager;
    private final NovelDownloadManager downloadManager;
    private final AppConfig appConfig;
    
    // GUI组件
    private JTextField urlTextField;
    private JButton loadButton;
    private JButton addToBookshelfButton;
    private JButton bookshelfButton;
    private JButton settingsButton;
    private JList<String> chapterList;
    private JTextArea contentTextArea;
    private JScrollPane chapterScrollPane;
    private JScrollPane contentScrollPane;
    private JLabel statusLabel;
    
    // 当前小说相关信息
    private NovelInfo currentNovel;
    private List<Chapter> currentChapters;
    private DefaultListModel<String> chapterListModel;
    
    /**
     * 默认构造器，自动创建所需的管理器实例
     */
    public NovelReaderGUI() {
        // 初始化管理器
        this.bookshelfManager = new BookshelfManager();
        this.contentManager = new NovelContentManager();
        this.downloadManager = new NovelDownloadManager(bookshelfManager);
        this.appConfig = AppConfig.getInstance();
        
        // 初始化GUI
        initUI();
        
        // 加载最后阅读的书籍
        loadLastReadNovel();
    }
    
    /**
     * 保存最后阅读状态
     */
    private void saveLastReadState() {
        if (currentNovel != null) {
            appConfig.setLastReadNovelUrl(currentNovel.getSourceUrl());
            appConfig.saveConfig();
        }
    }
    
    /**
     * 加载最后阅读的书籍
     */
    private void loadLastReadNovel() {
        String lastReadUrl = appConfig.getLastReadNovelUrl();
        if (lastReadUrl != null && !lastReadUrl.isEmpty()) {
            // 设置URL到文本框
            urlTextField.setText(lastReadUrl);
            // 在EDT线程上异步执行自动加载，确保GUI完全初始化
            SwingUtilities.invokeLater(() -> {
                try {
                    // 确保所有组件都已正确初始化
                    if (urlTextField != null && loadButton != null) {
                        // 使用定时器延迟一小段时间再加载，确保GUI完全准备好
                        Timer timer = new Timer(500, e -> {
                            // 自动加载上次阅读的小说内容
                            loadNovel();
                        });
                        timer.setRepeats(false);
                        timer.start();
                    }
                } catch (Exception ex) {
                    logger.error("自动加载上次阅读的小说失败: {}", ex.getMessage());
                }
            });
        }
    }
    
    /**
     * 构造器，使用外部提供的管理器实例
     * @param bookshelfManager 书架管理器
     * @param contentManager 内容管理器
     * @param downloadManager 下载管理器
     */
    public NovelReaderGUI(BookshelfManager bookshelfManager, NovelContentManager contentManager, NovelDownloadManager downloadManager) {
        this.bookshelfManager = bookshelfManager;
        this.contentManager = contentManager;
        this.downloadManager = downloadManager;
        this.appConfig = AppConfig.getInstance();
        
        // 初始化GUI
        initUI();
        
        // 加载最后阅读的书籍
        loadLastReadNovel();
    }
    
    private void initUI() {
        setTitle("小说阅读与下载器");
        setSize(1024, 768);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        
        // 创建主面板
        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBorder(new EmptyBorder(10, 10, 10, 10));
        
        // 创建顶部工具栏
        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.setBorder(new EmptyBorder(5, 5, 5, 5));
        
        urlTextField = new JTextField();
        urlTextField.setToolTipText("请输入小说章节列表页URL");
        
        loadButton = new JButton("加载");
        loadButton.addActionListener(e -> loadNovel());
        
        addToBookshelfButton = new JButton("添加到书架");
        addToBookshelfButton.addActionListener(e -> addToBookshelf());
        addToBookshelfButton.setEnabled(false);

        bookshelfButton = new JButton("书架");
        bookshelfButton.addActionListener(e -> showBookshelf());

        settingsButton = new JButton("设置");
        settingsButton.addActionListener(e -> showSettings());

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttonPanel.add(loadButton);
        buttonPanel.add(addToBookshelfButton);
        buttonPanel.add(bookshelfButton);
        buttonPanel.add(settingsButton);
        
        topPanel.add(urlTextField, BorderLayout.CENTER);
        topPanel.add(buttonPanel, BorderLayout.EAST);
        
        // 创建中间内容区域
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        splitPane.setDividerSize(10);
        splitPane.setDividerLocation(256); // 设置初始分割位置，使比例接近1:4
        splitPane.setResizeWeight(0.2); // 设置调整权重为1:4

        // 章节列表
        chapterListModel = new DefaultListModel<>();
        chapterList = new JList<>(chapterListModel);
        chapterList.setFont(new Font("宋体", Font.PLAIN, 14));
        chapterList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        chapterList.addListSelectionListener(new ListSelectionListener() {
            @Override
            public void valueChanged(ListSelectionEvent e) {
                if (!e.getValueIsAdjusting()) {
                    int selectedIndex = chapterList.getSelectedIndex();
                    if (selectedIndex != -1 && currentNovel != null && currentChapters != null) {
                        loadChapterContent(selectedIndex);
                    }
                }
            }
        });

        chapterScrollPane = new JScrollPane(chapterList);
        chapterScrollPane.setBorder(BorderFactory.createTitledBorder("章节列表"));

        // 内容区域
        contentTextArea = new JTextArea();
        contentTextArea.setFont(new Font("宋体", Font.PLAIN, 16));
        contentTextArea.setLineWrap(true);
        contentTextArea.setWrapStyleWord(true);
        contentTextArea.setEditable(false);

        contentScrollPane = new JScrollPane(contentTextArea);
        contentScrollPane.setBorder(BorderFactory.createTitledBorder("章节内容"));

        // 添加鼠标滚轮监听，支持Ctrl+滚轮缩放字体
        contentScrollPane.addMouseWheelListener(e -> {
            if (e.isControlDown()) {
                Font font = contentTextArea.getFont();
                float size = font.getSize2D();
                if (e.getWheelRotation() < 0) {
                    // 放大
                    size = Math.min(size + 1, 32);
                } else {
                    // 缩小
                    size = Math.max(size - 1, 8);
                }
                contentTextArea.setFont(font.deriveFont(size));
            }
        });

        splitPane.setLeftComponent(chapterScrollPane);
        splitPane.setRightComponent(contentScrollPane);
        
        // 创建底部状态栏
        JPanel bottomPanel = new JPanel(new BorderLayout());
        statusLabel = new JLabel("就绪");
        statusLabel.setBorder(new EmptyBorder(5, 5, 5, 5));
        statusLabel.setHorizontalAlignment(SwingConstants.LEFT);
        
        // 创建主题切换按钮面板
        JPanel themeButtonsPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        themeButtonsPanel.setBorder(new EmptyBorder(5, 5, 5, 5));
        createThemeButtons(themeButtonsPanel);
        
        bottomPanel.add(statusLabel, BorderLayout.WEST);
        bottomPanel.add(themeButtonsPanel, BorderLayout.EAST);
        
        // 组装主面板
        mainPanel.add(topPanel, BorderLayout.NORTH);
        mainPanel.add(splitPane, BorderLayout.CENTER);
        mainPanel.add(bottomPanel, BorderLayout.SOUTH);
        
        setContentPane(mainPanel);
        
        // 添加键盘快捷键
        setKeyBindings();
        
        // 设置默认的小说URL或上次阅读的URL
        String lastReadUrl = appConfig.getLastReadNovelUrl();
        if (lastReadUrl != null && !lastReadUrl.isEmpty()) {
            urlTextField.setText(lastReadUrl);
        } else {
            // 默认示例URL
            urlTextField.setText("https://www.zjsw.org/read/325111/");
        }
        
        // 添加窗口关闭监听器，保存最后阅读状态
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                saveLastReadState();
            }
        });
    }
    
    private void setKeyBindings() {
        // 为内容区域添加键盘导航
        InputMap inputMap = contentTextArea.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap actionMap = contentTextArea.getActionMap();
        
        // 上一章 (Alt+左箭头)
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, InputEvent.ALT_DOWN_MASK), "prevChapter");
        actionMap.put("prevChapter", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                int currentIndex = chapterList.getSelectedIndex();
                if (currentIndex > 0) {
                    chapterList.setSelectedIndex(currentIndex - 1);
                    chapterList.ensureIndexIsVisible(currentIndex - 1);
                }
            }
        });
        
        // 下一章 (Alt+右箭头)
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, InputEvent.ALT_DOWN_MASK), "nextChapter");
        actionMap.put("nextChapter", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                int currentIndex = chapterList.getSelectedIndex();
                if (currentIndex < chapterListModel.size() - 1) {
                    chapterList.setSelectedIndex(currentIndex + 1);
                    chapterList.ensureIndexIsVisible(currentIndex + 1);
                }
            }
        });
        
        // 刷新 (F5)
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), "refresh");
        actionMap.put("refresh", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                loadNovel();
            }
        });
    }
    
    /**
     * 加载小说
     */
    private void loadNovel() {
        String url = urlTextField.getText().trim();
        if (url.isEmpty()) {
            JOptionPane.showMessageDialog(this, "请输入小说URL", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        
        // 显示加载中状态
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        statusLabel.setText("正在加载小说信息...");
        
        // 异步加载小说信息和章节列表
        new Thread(() -> {
            try {
                NovelParser parser = ParserFactory.getInstance().getParser(url);
                if (parser == null) {
                    SwingUtilities.invokeLater(() -> {
                        JOptionPane.showMessageDialog(this, "不支持的小说网站", "错误", JOptionPane.ERROR_MESSAGE);
                        statusLabel.setText("不支持的小说网站");
                        setCursor(Cursor.getDefaultCursor());
                    });
                    return;
                }
                
                // 解析小说信息
                NovelInfo novelInfo = parser.parseNovelInfo(url);
                if (novelInfo == null) {
                    SwingUtilities.invokeLater(() -> {
                        JOptionPane.showMessageDialog(this, "解析小说信息失败", "错误", JOptionPane.ERROR_MESSAGE);
                        statusLabel.setText("解析小说信息失败");
                        setCursor(Cursor.getDefaultCursor());
                    });
                    return;
                }
                
                // 解析章节列表
                List<Chapter> chapters = contentManager.loadChapters(url);
                if (chapters.isEmpty()) {
                    SwingUtilities.invokeLater(() -> {
                        JOptionPane.showMessageDialog(this, "解析章节列表失败", "错误", JOptionPane.ERROR_MESSAGE);
                        statusLabel.setText("解析章节列表失败");
                        setCursor(Cursor.getDefaultCursor());
                    });
                    return;
                }
                
                // 更新GUI
                SwingUtilities.invokeLater(() -> {
                    currentNovel = novelInfo;
                    currentChapters = chapters;
                    
                    // 更新标题
                    setTitle("小说阅读与下载器 - " + novelInfo.getTitle());
                    
                    // 更新章节列表
                    chapterListModel.clear();
                    for (Chapter chapter : chapters) {
                        chapterListModel.addElement(chapter.getTitle());
                    }
                    
                    // 检查是否有阅读进度
                    int progressIndex = bookshelfManager.getReadingProgress(url);
                    if (progressIndex >= 0 && progressIndex < chapters.size()) {
                        chapterList.setSelectedIndex(progressIndex);
                        chapterList.ensureIndexIsVisible(progressIndex);
                        loadChapterContent(progressIndex);
                    }
                    
                    // 更新按钮状态
                    addToBookshelfButton.setEnabled(true);
                    
                    // 更新状态栏
                    statusLabel.setText(String.format("已加载: %s - 作者: %s - 共%d章", 
                            novelInfo.getTitle(), novelInfo.getAuthor(), chapters.size()));
                    
                    setCursor(Cursor.getDefaultCursor());
                });
            } catch (Exception e) {
                logger.error("加载小说异常: {}", e.getMessage());
                SwingUtilities.invokeLater(() -> {
                    JOptionPane.showMessageDialog(this, "加载小说失败: " + e.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
                    statusLabel.setText("加载小说失败");
                    setCursor(Cursor.getDefaultCursor());
                });
            }
        }).start();
    }
    
    /**
     * 创建主题切换按钮
     */
    private void createThemeButtons(JPanel panel) {
        // 亮色主题按钮
        JButton lightThemeButton = createThemeButton(Color.WHITE, "light");
        lightThemeButton.setToolTipText("亮色主题");
        panel.add(lightThemeButton);
        
        // 暗色主题按钮
        JButton darkThemeButton = createThemeButton(Color.BLACK, "darknight");
        darkThemeButton.setToolTipText("暗色主题");
        panel.add(darkThemeButton);
        
        // 蓝色主题按钮
        JButton blueThemeButton = createThemeButton(Color.DARK_GRAY, "dark");
        blueThemeButton.setToolTipText("深蓝色主题");
        panel.add(blueThemeButton);
        
        // 系统默认主题按钮
        JButton systemThemeButton = createThemeButton(UIManager.getColor("Panel.background"), "system");
        systemThemeButton.setToolTipText("系统默认主题");
        panel.add(systemThemeButton);
    }
    
    /**
     * 创建单个主题按钮
     */
    private JButton createThemeButton(Color color, String themeId) {
        JButton button = new JButton();
        button.setPreferredSize(new Dimension(20, 20));
        button.setMaximumSize(new Dimension(20, 20));
        button.setMinimumSize(new Dimension(20, 20));
        button.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        button.setOpaque(true);
        button.setBackground(color);
        button.setToolTipText(themeId);
        
        // 添加点击事件
        button.addActionListener(e -> {
            try {
                // 更新配置
                appConfig.setUiDefaultTheme(themeId);
                appConfig.saveConfig();
                
                // 立即应用主题
                Main.applyThemeSettings(themeId);
                
                // 重新设置当前按钮的颜色（因为主题可能会改变按钮的背景色）
                SwingUtilities.invokeLater(() -> button.setBackground(color));
            } catch (Exception ex) {
                logger.error("切换主题失败: {}", ex.getMessage());
            }
        });
        
        return button;
    }
    
    /**
     * 加载章节内容
     */
    private void loadChapterContent(int chapterIndex) {
        if (currentNovel == null || currentChapters == null || chapterIndex < 0 || chapterIndex >= currentChapters.size()) {
            return;
        }
        
        Chapter chapter = currentChapters.get(chapterIndex);
        String chapterTitle = chapter.getTitle();
        
        // 保存当前阅读状态
        saveLastReadState();
        
        // 更新状态栏
        statusLabel.setText(String.format("正在阅读: %s - %s (第%d章/共%d章)", 
                currentNovel.getTitle(), chapterTitle, chapterIndex + 1, currentChapters.size()));
        
        // 异步加载章节内容
        new Thread(() -> {
            try {
                String content = contentManager.getChapterContent(currentNovel.getSourceUrl(), chapterIndex);
                
                SwingUtilities.invokeLater(() -> {
                    if (content != null && !content.isEmpty()) {
                        contentTextArea.setText(content);
                        contentTextArea.setCaretPosition(0); // 滚动到顶部
                        
                        // 更新阅读进度
                        bookshelfManager.updateReadingProgress(currentNovel.getSourceUrl(), chapterIndex);
                    } else {
                        contentTextArea.setText("加载章节内容失败");
                    }
                });
            } catch (Exception e) {
                logger.error("加载章节内容异常: {}", e.getMessage());
                SwingUtilities.invokeLater(() -> {
                    contentTextArea.setText("加载章节内容失败: " + e.getMessage());
                });
            }
        }).start();
    }
    
    /**
     * 添加到书架
     */
    private void addToBookshelf() {
        if (currentNovel == null) {
            JOptionPane.showMessageDialog(this, "请先加载小说", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        
        if (bookshelfManager.isInBookshelf(currentNovel.getSourceUrl())) {
            JOptionPane.showMessageDialog(this, "小说已在书架中", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        
        bookshelfManager.addToBookshelf(currentNovel);
        JOptionPane.showMessageDialog(this, "添加到书架成功", "提示", JOptionPane.INFORMATION_MESSAGE);
    }
    
    /**
     * 显示书架
     */
    private void showBookshelf() {
        BookshelfDialog dialog = new BookshelfDialog(this, bookshelfManager, downloadManager);
        dialog.setVisible(true);

        // 检查是否从书架选择了小说
        NovelInfo selectedNovel = dialog.getSelectedNovel();
        if (selectedNovel != null) {
            urlTextField.setText(selectedNovel.getSourceUrl());
            loadNovel();
        }
    }

    /**
     * 显示设置对话框
     */
    private void showSettings() {
        SettingsDialog dialog = new SettingsDialog(this, appConfig);
        dialog.setVisible(true);
    }
}