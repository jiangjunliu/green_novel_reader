package com.novelreader;

import com.novelreader.config.AppConfig;
import com.novelreader.core.NovelParser;
import com.novelreader.core.ParserFactory;
import com.novelreader.core.ZJSWParser;
import com.novelreader.gui.NovelReaderGUI;
import com.novelreader.manager.BookshelfManager;
import com.novelreader.manager.NovelContentManager;
import com.novelreader.manager.NovelDownloadManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.nio.file.Paths;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 小说阅读与下载器的主入口类
 */
public class Main {
    private static final Logger logger = LoggerFactory.getLogger(Main.class);
    
    // 应用程序常量
    public static final String APP_NAME = "小说阅读与下载器";
    public static final String APP_VERSION = "1.0.0";
    
    // 配置实例
    private static AppConfig appConfig;
    
    // 线程池
    public static final ExecutorService executorService = Executors.newFixedThreadPool(4);
    
    public static void main(String[] args) {
        // 检查是否以测试配置模式启动
        boolean isTestMode = false;
        for (String arg : args) {
            if ("--test-config".equals(arg)) {
                isTestMode = true;
                break;
            }
        }
        
        if (isTestMode) {
            // 以测试模式运行，仅测试AppConfig的初始化和错误处理
            com.novelreader.test.AppConfigTest.main(new String[0]);
            return;
        }
        
        // 设置中文显示
        System.setProperty("sun.java2d.uiScale", "1.0");
        
        // 初始化应用配置
        appConfig = AppConfig.getInstance();
        
        // 初始化数据目录
        initDataDirs();
        
        // 注册解析器
        registerParsers();
        
        // 初始化管理器
        BookshelfManager bookshelfManager = new BookshelfManager();
        NovelContentManager contentManager = new NovelContentManager();
        NovelDownloadManager downloadManager = new NovelDownloadManager(bookshelfManager);
        
        // 启动GUI
        SwingUtilities.invokeLater(() -> {
            try {
                // 加载并应用主题设置
                applyTheme(appConfig.getUiDefaultTheme());
            } catch (Exception e) {
                logger.warn("无法设置系统外观: {}", e.getMessage());
            }
            
            // 创建并显示主界面
            NovelReaderGUI mainFrame = new NovelReaderGUI(bookshelfManager, contentManager, downloadManager);
            mainFrame.setVisible(true);
        });
        
        // 添加JVM关闭钩子，确保资源正确释放
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            logger.info("应用程序正在关闭...");
            executorService.shutdown();
            logger.info("应用程序已关闭");
        }));
    }
    
    /**
     * 应用指定的主题
     * @param theme 主题名称
     */
    private static void applyTheme(String theme) {
        try {
            switch (theme) {
                case "system":
                    // 使用系统默认主题
                    UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                    break;
                case "nimbus":
                    // 使用Nimbus主题
                    UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel");
                    break;
                case "metal":
                    // 使用Metal主题
                    UIManager.setLookAndFeel("javax.swing.plaf.metal.MetalLookAndFeel");
                    break;
                case "motif":
                    // 使用Motif主题
                    UIManager.setLookAndFeel("com.sun.java.swing.plaf.motif.MotifLookAndFeel");
                    break;
                case "windows":
                    // 使用Windows主题
                    UIManager.setLookAndFeel("com.sun.java.swing.plaf.windows.WindowsLookAndFeel");
                    break;
                case "windowsclassic":
                    // 使用Windows经典主题
                    UIManager.setLookAndFeel("com.sun.java.swing.plaf.windows.WindowsClassicLookAndFeel");
                    break;
                case "dark":
                case "darkness":
                case "darknight":
                    // 暗色主题 - 设置LookAndFeel并修改颜色
                    UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                    setDarkThemeColors();
                    break;
                case "light":
                default:
                    // 默认使用系统主题
                    UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                    break;
            }
        } catch (Exception e) {
            // 如果主题设置失败，回退到系统默认主题
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ex) {
                ex.printStackTrace();
            }
            logger.warn("设置主题失败: {}", theme, e);
        }
    }
    
    /**
     * 设置暗色主题的颜色
     */
    private static void setDarkThemeColors() {
        // 设置暗色主题的UI颜色
        UIManager.put("Panel.background", new Color(40, 40, 40));
        UIManager.put("Label.foreground", Color.WHITE);
        UIManager.put("TextField.background", new Color(60, 60, 60));
        UIManager.put("TextField.foreground", Color.WHITE);
        UIManager.put("TextArea.background", new Color(60, 60, 60));
        UIManager.put("TextArea.foreground", Color.WHITE);
        UIManager.put("TextPane.background", new Color(60, 60, 60));
        UIManager.put("TextPane.foreground", Color.WHITE);
        UIManager.put("List.background", new Color(60, 60, 60));
        UIManager.put("List.foreground", Color.WHITE);
        UIManager.put("List.selectionBackground", new Color(100, 100, 100));
        UIManager.put("ScrollBar.background", new Color(40, 40, 40));
        UIManager.put("ScrollBar.thumb", new Color(80, 80, 80));
        UIManager.put("Button.background", new Color(60, 60, 60));
        UIManager.put("Button.foreground", Color.WHITE);
        UIManager.put("ComboBox.background", new Color(60, 60, 60));
        UIManager.put("ComboBox.foreground", Color.WHITE);
        UIManager.put("ComboBox.selectionBackground", new Color(100, 100, 100));
        UIManager.put("SplitPane.background", new Color(40, 40, 40));
    }
    
    /**
     * 静态方法，供其他类调用以应用主题
     */
    public static void applyThemeSettings(String theme) {
        applyTheme(theme);
        // 刷新所有窗口的UI
        SwingUtilities.updateComponentTreeUI(JFrame.getFrames()[0]);
    }
    
    /**
     * 初始化数据存储目录
     */
    private static void initDataDirs() {
        try {
            // 从AppConfig获取目录路径
            String appDataDirPath = appConfig.getAppDataDir();
            String downloadDirPath = appConfig.getDefaultDownloadDir();
            String cacheDirPath = appConfig.getCacheDir();
            
            // 创建应用程序数据目录
            File appDataDir = new File(appDataDirPath);
            if (!appDataDir.exists()) {
                if (appDataDir.mkdirs()) {
                    logger.info("创建应用数据目录: {}", appDataDirPath);
                } else {
                    logger.warn("创建应用数据目录失败: {}", appDataDirPath);
                }
            }
            
            // 创建下载目录
            File downloadDir = new File(downloadDirPath);
            if (!downloadDir.exists()) {
                if (downloadDir.mkdirs()) {
                    logger.info("创建下载目录: {}", downloadDirPath);
                } else {
                    logger.warn("创建下载目录失败: {}", downloadDirPath);
                }
            }
            
            // 创建缓存目录
            File cacheDir = new File(cacheDirPath);
            if (!cacheDir.exists()) {
                if (cacheDir.mkdirs()) {
                    logger.info("创建缓存目录: {}", cacheDirPath);
                } else {
                    logger.warn("创建缓存目录失败: {}", cacheDirPath);
                }
            }
        } catch (Exception e) {
            logger.error("初始化数据目录失败: {}", e.getMessage());
            JOptionPane.showMessageDialog(null, 
                    "初始化应用数据目录失败，请检查权限: " + e.getMessage(), 
                    "错误", JOptionPane.ERROR_MESSAGE);
        }
    }
    
    /**
     * 获取应用配置实例
     */
    public static AppConfig getAppConfig() {
        return appConfig;
    }
    
    /**
     * 注册小说网站解析器
     */
    private static void registerParsers() {
        try {
            // 注册爪机书屋解析器
            ParserFactory.getInstance().registerParser(new ZJSWParser());
            
            // 可以在这里注册更多的解析器
            
            logger.info("已注册{}个小说网站解析器", ParserFactory.getInstance().getRegisteredParsers().size());
        } catch (Exception e) {
            logger.error("注册解析器失败: {}", e.getMessage());
            JOptionPane.showMessageDialog(null, 
                    "注册小说解析器失败: " + e.getMessage(), 
                    "错误", JOptionPane.ERROR_MESSAGE);
        }
    }
}