package com.novelreader.gui;

import com.novelreader.config.AppConfig;
import com.novelreader.Main;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.File;
import java.io.IOException;

/**
 * 应用程序设置对话框
 */
public class SettingsDialog extends JDialog {
    private static final Logger logger = LoggerFactory.getLogger(SettingsDialog.class);
    private final AppConfig appConfig;

    // UI组件
    private JSpinner preloadCountSpinner;
    private JSpinner preloadThresholdSpinner;
    private JTextField appDataDirField;
    private JTextField defaultDownloadDirField;
    private JCheckBox rememberLastPositionCheckBox;
    private JButton saveButton;
    private JButton cancelButton;
    private JButton browseAppDataDirButton;
    private JButton browseDownloadDirButton;
    private JComboBox<Object> themeComboBox;

    public SettingsDialog(JFrame parent, AppConfig appConfig) {
        super(parent, "设置", true);
        this.appConfig = appConfig;
        initUI();
        loadCurrentSettings();
    }

    private void initUI() {
        setSize(550, 420);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLocationRelativeTo(getParent());

        // 创建主面板
        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBorder(new EmptyBorder(15, 15, 15, 15));

        // 创建设置表单面板
        JPanel formPanel = new JPanel(new GridLayout(6, 2, 10, 15));
        formPanel.setBorder(new EmptyBorder(10, 10, 10, 10));

        // 预加载章节数量设置
        formPanel.add(new JLabel("预加载章节数量:"));
        preloadCountSpinner = new JSpinner(new SpinnerNumberModel(10, 1, 50, 1));
        formPanel.add(preloadCountSpinner);

        // 触发预加载的剩余章节数设置
        formPanel.add(new JLabel("触发预加载的剩余章节数:"));
        preloadThresholdSpinner = new JSpinner(new SpinnerNumberModel(2, 1, 10, 1));
        formPanel.add(preloadThresholdSpinner);

        // 应用数据目录设置 (包含缓存)
        formPanel.add(new JLabel("应用数据目录 (包含缓存):"));
        JPanel appDataDirPanel = new JPanel(new BorderLayout(5, 0));
        appDataDirField = new JTextField();
        browseAppDataDirButton = new JButton("浏览...");
        browseAppDataDirButton.addActionListener(e -> browseAppDataDirectory());
        appDataDirPanel.add(appDataDirField, BorderLayout.CENTER);
        appDataDirPanel.add(browseAppDataDirButton, BorderLayout.EAST);
        formPanel.add(appDataDirPanel);
        
        // 默认下载目录设置
        formPanel.add(new JLabel("默认下载目录:"));
        JPanel downloadDirPanel = new JPanel(new BorderLayout(5, 0));
        defaultDownloadDirField = new JTextField();
        browseDownloadDirButton = new JButton("浏览...");
        browseDownloadDirButton.addActionListener(e -> browseDownloadDirectory());
        downloadDirPanel.add(defaultDownloadDirField, BorderLayout.CENTER);
        downloadDirPanel.add(browseDownloadDirButton, BorderLayout.EAST);
        formPanel.add(downloadDirPanel);

        // 应用主题设置
        formPanel.add(new JLabel("应用主题:"));
        // 创建一个自定义的ComboBoxModel，用于存储中文显示名称和对应的英文标识符
        DefaultComboBoxModel<Object> themeModel = new DefaultComboBoxModel<>();
        themeModel.addElement(new ThemeOption("系统默认", "system"));
        themeModel.addElement(new ThemeOption("Nimbus", "nimbus"));
        themeModel.addElement(new ThemeOption("Metal", "metal"));
        themeModel.addElement(new ThemeOption("Motif", "motif"));
        themeModel.addElement(new ThemeOption("Windows", "windows"));
        themeModel.addElement(new ThemeOption("Windows Classic", "windowsclassic"));
        themeComboBox = new JComboBox<>(themeModel);
        themeComboBox.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                if (value instanceof ThemeOption) {
                    value = ((ThemeOption) value).getDisplayName();
                }
                return super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            }
        });
        themeComboBox.setEditable(false);
        formPanel.add(themeComboBox);

        // 是否记忆最后阅读位置设置
        formPanel.add(new JLabel("记忆最后阅读位置:"));
        rememberLastPositionCheckBox = new JCheckBox();
        rememberLastPositionCheckBox.setHorizontalAlignment(SwingConstants.CENTER);
        formPanel.add(rememberLastPositionCheckBox);

        // 创建底部按钮面板
        JPanel bottomPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        saveButton = new JButton("保存");
        saveButton.addActionListener(e -> saveSettings());
        cancelButton = new JButton("取消");
        cancelButton.addActionListener(e -> dispose());
        bottomPanel.add(saveButton);
        bottomPanel.add(cancelButton);

        // 组装主面板
        mainPanel.add(formPanel, BorderLayout.CENTER);
        mainPanel.add(bottomPanel, BorderLayout.SOUTH);

        setContentPane(mainPanel);
    }

    /**
     * 加载当前设置
     */
    private void loadCurrentSettings() {
        preloadCountSpinner.setValue(appConfig.getPreloadChapterCount());
        preloadThresholdSpinner.setValue(appConfig.getPreloadTriggerThreshold());
        appDataDirField.setText(appConfig.getAppDataDir());
        defaultDownloadDirField.setText(appConfig.getDefaultDownloadDir());
        rememberLastPositionCheckBox.setSelected(appConfig.isRememberLastPosition());
        
        // 加载主题设置
        String themeId = appConfig.getUiDefaultTheme();
        if (themeId != null) {
            // 查找匹配的主题选项
            DefaultComboBoxModel<Object> model = (DefaultComboBoxModel<Object>) themeComboBox.getModel();
            for (int i = 0; i < model.getSize(); i++) {
                ThemeOption option = (ThemeOption) model.getElementAt(i);
                if (option.getId().equals(themeId)) {
                    themeComboBox.setSelectedIndex(i);
                    break;
                }
            }
        }
    }

    /**
     * 主题选项类，用于存储显示名称和唯一标识符
     */
    private static class ThemeOption {
        private final String displayName;
        private final String id;
        
        public ThemeOption(String displayName, String id) {
            this.displayName = displayName;
            this.id = id;
        }
        
        public String getDisplayName() {
            return displayName;
        }
        
        public String getId() {
            return id;
        }
    }
    
    /**
     * 浏览应用数据目录
     */
    private void browseAppDataDirectory() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        fileChooser.setAcceptAllFileFilterUsed(false);
        
        if (!appDataDirField.getText().isEmpty()) {
            fileChooser.setCurrentDirectory(new File(appDataDirField.getText()));
        }
        
        int result = fileChooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            appDataDirField.setText(fileChooser.getSelectedFile().getAbsolutePath());
        }
    }
    

    
    /**
     * 浏览下载目录
     */
    private void browseDownloadDirectory() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        fileChooser.setAcceptAllFileFilterUsed(false);
        
        if (!defaultDownloadDirField.getText().isEmpty()) {
            fileChooser.setCurrentDirectory(new File(defaultDownloadDirField.getText()));
        }
        
        int result = fileChooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            defaultDownloadDirField.setText(fileChooser.getSelectedFile().getAbsolutePath());
        }
    }

    /**
     * 保存设置
     */
    private void saveSettings() {
        try {
            // 更新配置
            appConfig.setPreloadChapterCount((Integer) preloadCountSpinner.getValue());
            appConfig.setPreloadTriggerThreshold((Integer) preloadThresholdSpinner.getValue());
            
            // 处理目录更改和数据迁移
            // 应用数据目录 (同时会设置缓存目录为其子目录)
            String appDataDir = appDataDirField.getText();
            if (!appDataDir.isEmpty()) {
                File dir = new File(appDataDir);
                if (!dir.exists() && !dir.mkdirs()) {
                    JOptionPane.showMessageDialog(this, 
                            "无法创建应用数据目录: " + appDataDir, 
                            "错误", JOptionPane.ERROR_MESSAGE);
                    return;
                }
                
                // 检查是否需要迁移数据
                if (!appDataDir.equals(appConfig.getAppDataDir())) {
                    // 先迁移应用数据
                    migrateDirectory(appConfig.getAppDataDir(), appDataDir, "应用数据");
                    
                    // 然后迁移缓存数据（如果缓存目录不在应用数据目录下）
                    String oldCacheDir = appConfig.getCacheDir();
                    String newCacheDir = appDataDir + File.separator + "cache";
                    if (oldCacheDir != null && !oldCacheDir.equals(newCacheDir)) {
                        migrateDirectory(oldCacheDir, newCacheDir, "缓存数据");
                    }
                }
                
                // 设置应用数据目录
                appConfig.setAppDataDir(appDataDir);
                // 设置缓存目录为应用数据目录下的cache子目录
                appConfig.setCacheDir(appDataDir + File.separator + "cache");
            }
            
            // 下载目录
            String downloadDir = defaultDownloadDirField.getText();
            if (!downloadDir.isEmpty()) {
                File dir = new File(downloadDir);
                if (!dir.exists() && !dir.mkdirs()) {
                    JOptionPane.showMessageDialog(this, 
                            "无法创建下载目录: " + downloadDir, 
                            "错误", JOptionPane.ERROR_MESSAGE);
                    return;
                }
                // 检查是否需要迁移下载内容
                if (!downloadDir.equals(appConfig.getDefaultDownloadDir())) {
                    migrateDirectory(appConfig.getDefaultDownloadDir(), downloadDir, "下载内容");
                }
                appConfig.setDefaultDownloadDir(downloadDir);
            }
            
            // 保存主题设置
            ThemeOption selectedTheme = (ThemeOption) themeComboBox.getSelectedItem();
            if (selectedTheme != null) {
                appConfig.setUiDefaultTheme(selectedTheme.getId());
                // 立即应用主题设置
                Main.applyThemeSettings(selectedTheme.getId());
            }
            
            appConfig.setRememberLastPosition(rememberLastPositionCheckBox.isSelected());
            
            // 保存配置到文件
            appConfig.saveConfig();
            
            logger.info("设置保存成功");
            JOptionPane.showMessageDialog(this, "设置保存成功", "提示", JOptionPane.INFORMATION_MESSAGE);
            dispose();
        } catch (Exception e) {
            logger.error("保存设置失败: {}", e.getMessage());
            JOptionPane.showMessageDialog(this, 
                    "保存设置失败: " + e.getMessage(), 
                    "错误", JOptionPane.ERROR_MESSAGE);
        }
    }
    
    /**
     * 迁移目录内容
     */
    private void migrateDirectory(String sourcePath, String targetPath, String dataType) {
        File sourceDir = new File(sourcePath);
        File targetDir = new File(targetPath);
        
        if (!sourceDir.exists() || !sourceDir.isDirectory()) {
            return; // 源目录不存在，无需迁移
        }
        
        // 询问用户是否要迁移数据
        int confirm = JOptionPane.showConfirmDialog(this, 
                "检测到" + dataType + "目录已更改，是否迁移现有数据？", 
                "数据迁移", JOptionPane.YES_NO_OPTION);
        
        if (confirm == JOptionPane.YES_OPTION) {
            try {
                copyDirectory(sourceDir, targetDir);
                logger.info("{}迁移成功: 从{}到{}", dataType, sourcePath, targetPath);
            } catch (Exception e) {
                logger.error("{}迁移失败: {}", dataType, e.getMessage());
                JOptionPane.showMessageDialog(this, 
                        dataType + "迁移失败: " + e.getMessage(), 
                        "错误", JOptionPane.ERROR_MESSAGE);
            }
        }
    }
    
    /**
     * 复制目录
     */
    private void copyDirectory(File sourceDir, File targetDir) throws IOException {
        if (!targetDir.exists()) {
            targetDir.mkdirs();
        }
        
        File[] files = sourceDir.listFiles();
        if (files != null) {
            for (File file : files) {
                File targetFile = new File(targetDir, file.getName());
                if (file.isDirectory()) {
                    copyDirectory(file, targetFile);
                } else {
                    java.nio.file.Files.copy(file.toPath(), targetFile.toPath(), 
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }
}