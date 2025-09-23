package com.novelreader.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Properties;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

/**
 * 应用程序配置管理类
 */
public class AppConfig {
    private static final Logger logger = LoggerFactory.getLogger(AppConfig.class);
    private static String CONFIG_FILE; // 配置文件路径
    
    // 静态初始化块，确保配置文件路径正确初始化
    static {
        CONFIG_FILE = Paths.get(System.getProperty("user.home"), ".novelreader", "config.properties").toString();
    }
    
    private static final AppConfig INSTANCE = new AppConfig();
    
    private final ReadWriteLock lock = new ReentrantReadWriteLock();
    
    // 配置项
    private int preloadChapterCount = 10; // 预加载章节数量
    private int preloadTriggerThreshold = 2; // 触发预加载的剩余章节数
    private String appDataDir = Paths.get(System.getProperty("user.home"), ".novelreader").toString(); // 应用数据目录
    private String defaultDownloadDir; // 默认下载目录
    private String cacheDir; // 缓存目录
    private String lastReadNovelUrl = null; // 最后阅读的小说URL
    private boolean rememberLastPosition = true; // 是否记忆最后阅读位置
    
    // 界面配置
    private int uiDefaultFontSize = 16;
    private int uiMinFontSize = 12;
    private int uiMaxFontSize = 24;
    private String uiDefaultTheme = "light";
    
    // 网络配置
    private int networkTimeoutSeconds = 30;
    private int networkRetryTimes = 3;
    private String networkUserAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/91.0.4472.124 Safari/537.36";
    
    // 缓存配置
    private int cacheMemoryMaxSize = 50;
    private int cacheDiskMaxSizeMb = 500;
    private int cacheChapterPreloadCount = 5;
    
    // 下载配置
    private int downloadThreadCount = 3;
    private int downloadBufferSize = 8192;
    
    // 书架配置
    private int bookshelfCheckUpdateIntervalHours = 24;
    
    // 日志配置
    private String logLevel = "INFO";
    private int logFileMaxSizeMb = 10;
    private int logMaxHistoryDays = 7;
    
    private AppConfig() {
        // 初始化默认目录
        defaultDownloadDir = Paths.get(appDataDir, "downloads").toString();
        cacheDir = Paths.get(appDataDir, "cache").toString();
        loadConfig();
    }
    
    public static AppConfig getInstance() {
        return INSTANCE;
    }
    
    /**
     * 加载配置
     */
    private void loadConfig() {
        File file = new File(CONFIG_FILE);
        Properties properties = new Properties();
        
        // 尝试从classpath加载默认配置
        try {
            ClassLoader classLoader = getClass().getClassLoader();
            try (java.io.InputStream is = classLoader.getResourceAsStream("app.properties")) {
                if (is != null) {
                    properties.load(is);
                    logger.info("成功加载默认配置文件");
                } else {
                    logger.warn("未找到默认配置文件");
                }
            }
        } catch (Exception e) {
            logger.warn("加载默认配置文件失败，使用硬编码默认值: {}", e.getMessage());
        }
        
        // 然后从用户配置文件加载，如果存在则覆盖默认配置
        if (file.exists()) {
            // 验证文件可读性
            if (!file.canRead()) {
                logger.warn("配置文件存在但不可读，使用默认配置");
                return;
            }
            
            try (FileInputStream fis = new FileInputStream(file)) {
                properties.load(fis);
                logger.info("成功加载用户配置文件");
            } catch (Exception e) {
                logger.error("加载用户配置文件失败，使用默认配置: {}", e.getMessage());
            }
        } else {
            logger.info("用户配置文件不存在，使用默认配置");
            try {
                // 尝试创建配置文件，但即使失败也继续执行
                saveConfig();
            } catch (Exception e) {
                logger.warn("创建默认配置文件失败，但应用程序将继续运行: {}", e.getMessage());
            }
        }
        
        lock.writeLock().lock();
        try {
            // 读取并验证配置值
            try {
                int preloadCount = Integer.parseInt(properties.getProperty("preloadChapterCount", "10"));
                this.preloadChapterCount = (preloadCount > 0) ? preloadCount : 10;
            } catch (NumberFormatException e) {
                logger.warn("预加载章节数格式无效，使用默认值: {}", e.getMessage());
            }
            
            try {
                int triggerThreshold = Integer.parseInt(properties.getProperty("preloadTriggerThreshold", "2"));
                this.preloadTriggerThreshold = (triggerThreshold > 0) ? triggerThreshold : 2;
            } catch (NumberFormatException e) {
                logger.warn("触发预加载阈值格式无效，使用默认值: {}", e.getMessage());
            }
            
            String downloadDir = properties.getProperty("defaultDownloadDir");
            if (downloadDir != null && !downloadDir.trim().isEmpty()) {
                this.defaultDownloadDir = downloadDir;
            }
            
            // 读取应用数据目录配置
            String dataDir = properties.getProperty("appDataDir");
            if (dataDir != null && !dataDir.trim().isEmpty()) {
                this.appDataDir = dataDir;
            }
            
            // 读取缓存目录配置
            String cacheDir = properties.getProperty("cacheDir");
            if (cacheDir != null && !cacheDir.trim().isEmpty()) {
                this.cacheDir = cacheDir;
            }
            
            this.lastReadNovelUrl = properties.getProperty("lastReadNovelUrl");
            this.rememberLastPosition = Boolean.parseBoolean(properties.getProperty("rememberLastPosition", "true"));
            
            // 加载界面配置
            try {
                this.uiDefaultFontSize = Integer.parseInt(properties.getProperty("ui.default_font_size", "16"));
                this.uiMinFontSize = Integer.parseInt(properties.getProperty("ui.min_font_size", "12"));
                this.uiMaxFontSize = Integer.parseInt(properties.getProperty("ui.max_font_size", "24"));
                this.uiDefaultTheme = properties.getProperty("ui.default_theme", "light");
            } catch (NumberFormatException e) {
                logger.warn("界面配置格式无效，使用默认值: {}", e.getMessage());
            }
            
            // 加载网络配置
            try {
                this.networkTimeoutSeconds = Integer.parseInt(properties.getProperty("network.timeout_seconds", "30"));
                this.networkRetryTimes = Integer.parseInt(properties.getProperty("network.retry_times", "3"));
                this.networkUserAgent = properties.getProperty("network.user_agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/91.0.4472.124 Safari/537.36");
            } catch (NumberFormatException e) {
                logger.warn("网络配置格式无效，使用默认值: {}", e.getMessage());
            }
            
            // 加载缓存配置
            try {
                this.cacheMemoryMaxSize = Integer.parseInt(properties.getProperty("cache.memory.max_size", "50"));
                this.cacheDiskMaxSizeMb = Integer.parseInt(properties.getProperty("cache.disk.max_size_mb", "500"));
                this.cacheChapterPreloadCount = Integer.parseInt(properties.getProperty("cache.chapter.preload_count", "5"));
            } catch (NumberFormatException e) {
                logger.warn("缓存配置格式无效，使用默认值: {}", e.getMessage());
            }
            
            // 加载下载配置
            try {
                this.downloadThreadCount = Integer.parseInt(properties.getProperty("download.thread_count", "3"));
                this.downloadBufferSize = Integer.parseInt(properties.getProperty("download.buffer_size", "8192"));
            } catch (NumberFormatException e) {
                logger.warn("下载配置格式无效，使用默认值: {}", e.getMessage());
            }
            
            // 加载书架配置
            try {
                this.bookshelfCheckUpdateIntervalHours = Integer.parseInt(properties.getProperty("bookshelf.check_update_interval_hours", "24"));
            } catch (NumberFormatException e) {
                logger.warn("书架配置格式无效，使用默认值: {}", e.getMessage());
            }
            
            // 加载日志配置
            this.logLevel = properties.getProperty("log.level", "INFO");
            try {
                this.logFileMaxSizeMb = Integer.parseInt(properties.getProperty("log.file_max_size_mb", "10"));
                this.logMaxHistoryDays = Integer.parseInt(properties.getProperty("log.max_history_days", "7"));
            } catch (NumberFormatException e) {
                logger.warn("日志配置格式无效，使用默认值: {}", e.getMessage());
            }
            
            logger.info("配置文件加载成功");
        } catch (Exception e) {
            // 捕获所有可能的异常
            logger.error("加载配置文件失败: {}", e.getMessage(), e);
            // 即使加载失败也继续使用默认配置
            
            // 尝试创建新的配置文件
            try {
                logger.info("尝试重新创建配置文件...");
                saveConfig();
            } catch (Exception saveEx) {
                logger.warn("重新创建配置文件失败: {}", saveEx.getMessage());
            }
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    /**
     * 保存配置
     */
    public void saveConfig() {
        lock.readLock().lock();
        try {
            // 确保目录存在，处理可能的权限问题
            File configDir = new File(CONFIG_FILE).getParentFile();
            if (!configDir.exists()) {
                boolean dirCreated = configDir.mkdirs();
                if (!dirCreated) {
                    logger.warn("无法创建配置目录: {}", configDir.getAbsolutePath());
                }
            }
            
            // 使用Properties保存配置
            Properties properties = new Properties();
            properties.setProperty("preloadChapterCount", String.valueOf(this.preloadChapterCount));
            properties.setProperty("preloadTriggerThreshold", String.valueOf(this.preloadTriggerThreshold));
            properties.setProperty("appDataDir", this.appDataDir);
            properties.setProperty("defaultDownloadDir", this.defaultDownloadDir);
            properties.setProperty("cacheDir", this.cacheDir);
            if (this.lastReadNovelUrl != null) {
                properties.setProperty("lastReadNovelUrl", this.lastReadNovelUrl);
            }
            properties.setProperty("rememberLastPosition", String.valueOf(this.rememberLastPosition));
            
            // 保存界面配置
            properties.setProperty("ui.default_font_size", String.valueOf(this.uiDefaultFontSize));
            properties.setProperty("ui.min_font_size", String.valueOf(this.uiMinFontSize));
            properties.setProperty("ui.max_font_size", String.valueOf(this.uiMaxFontSize));
            properties.setProperty("ui.default_theme", this.uiDefaultTheme);
            
            // 保存网络配置
            properties.setProperty("network.timeout_seconds", String.valueOf(this.networkTimeoutSeconds));
            properties.setProperty("network.retry_times", String.valueOf(this.networkRetryTimes));
            properties.setProperty("network.user_agent", this.networkUserAgent);
            
            // 保存缓存配置
            properties.setProperty("cache.memory.max_size", String.valueOf(this.cacheMemoryMaxSize));
            properties.setProperty("cache.disk.max_size_mb", String.valueOf(this.cacheDiskMaxSizeMb));
            properties.setProperty("cache.chapter.preload_count", String.valueOf(this.cacheChapterPreloadCount));
            
            // 保存下载配置
            properties.setProperty("download.thread_count", String.valueOf(this.downloadThreadCount));
            properties.setProperty("download.buffer_size", String.valueOf(this.downloadBufferSize));
            
            // 保存书架配置
            properties.setProperty("bookshelf.check_update_interval_hours", String.valueOf(this.bookshelfCheckUpdateIntervalHours));
            
            // 保存日志配置
            properties.setProperty("log.level", this.logLevel);
            properties.setProperty("log.file_max_size_mb", String.valueOf(this.logFileMaxSizeMb));
            properties.setProperty("log.max_history_days", String.valueOf(this.logMaxHistoryDays));
            
            // 保存到文件
            try (FileOutputStream fos = new FileOutputStream(CONFIG_FILE)) {
                properties.store(fos, "Novel Reader Configuration");
                logger.info("配置文件保存成功");
            }
        } catch (IOException e) {
            logger.error("保存配置文件失败: {}", e.getMessage());
        } finally {
            lock.readLock().unlock();
        }
    }
    
    // Getters and Setters
    public int getPreloadChapterCount() {
        lock.readLock().lock();
        try {
            return preloadChapterCount;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void setPreloadChapterCount(int preloadChapterCount) {
        lock.writeLock().lock();
        try {
            this.preloadChapterCount = preloadChapterCount;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    public int getPreloadTriggerThreshold() {
        lock.readLock().lock();
        try {
            return preloadTriggerThreshold;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void setPreloadTriggerThreshold(int preloadTriggerThreshold) {
        lock.writeLock().lock();
        try {
            this.preloadTriggerThreshold = preloadTriggerThreshold;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    public String getAppDataDir() {
        lock.readLock().lock();
        try {
            return appDataDir;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void setAppDataDir(String appDataDir) {
        lock.writeLock().lock();
        try {
            this.appDataDir = appDataDir;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    public String getCacheDir() {
        lock.readLock().lock();
        try {
            return cacheDir;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void setCacheDir(String cacheDir) {
        lock.writeLock().lock();
        try {
            this.cacheDir = cacheDir;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    public String getDefaultDownloadDir() {
        lock.readLock().lock();
        try {
            return defaultDownloadDir;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void setDefaultDownloadDir(String defaultDownloadDir) {
        lock.writeLock().lock();
        try {
            this.defaultDownloadDir = defaultDownloadDir;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    /**
     * 迁移数据目录
     * @param oldDir 旧目录
     * @param newDir 新目录
     * @return 是否迁移成功
     */
    public boolean migrateDataDirectory(String oldDir, String newDir) {
        try {
            Path oldPath = Paths.get(oldDir);
            Path newPath = Paths.get(newDir);
            
            // 检查旧目录是否存在
            if (!Files.exists(oldPath) || !Files.isDirectory(oldPath)) {
                logger.warn("旧数据目录不存在: {}", oldDir);
                return false;
            }
            
            // 创建新目录
            if (!Files.exists(newPath)) {
                Files.createDirectories(newPath);
                logger.info("创建新数据目录成功: {}", newDir);
            }
            
            // 迁移文件
            Files.walkFileTree(oldPath, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    Path targetFile = newPath.resolve(oldPath.relativize(file));
                    Files.createDirectories(targetFile.getParent());
                    Files.copy(file, targetFile, StandardCopyOption.REPLACE_EXISTING);
                    logger.debug("迁移文件: {} -> {}", file, targetFile);
                    return FileVisitResult.CONTINUE;
                }
            });
            
            logger.info("数据目录迁移成功: {} -> {}", oldDir, newDir);
            return true;
        } catch (Exception e) {
            logger.error("数据目录迁移失败: {}", e.getMessage(), e);
            return false;
        }
    }
    
    public String getLastReadNovelUrl() {
        lock.readLock().lock();
        try {
            return lastReadNovelUrl;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void setLastReadNovelUrl(String lastReadNovelUrl) {
        lock.writeLock().lock();
        try {
            this.lastReadNovelUrl = lastReadNovelUrl;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    public boolean isRememberLastPosition() {
        lock.readLock().lock();
        try {
            return rememberLastPosition;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void setRememberLastPosition(boolean rememberLastPosition) {
        lock.writeLock().lock();
        try {
            this.rememberLastPosition = rememberLastPosition;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    // 界面配置的Getter和Setter
    public int getUiDefaultFontSize() {
        lock.readLock().lock();
        try {
            return uiDefaultFontSize;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void setUiDefaultFontSize(int uiDefaultFontSize) {
        lock.writeLock().lock();
        try {
            this.uiDefaultFontSize = uiDefaultFontSize;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    public int getUiMinFontSize() {
        lock.readLock().lock();
        try {
            return uiMinFontSize;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void setUiMinFontSize(int uiMinFontSize) {
        lock.writeLock().lock();
        try {
            this.uiMinFontSize = uiMinFontSize;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    public int getUiMaxFontSize() {
        lock.readLock().lock();
        try {
            return uiMaxFontSize;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void setUiMaxFontSize(int uiMaxFontSize) {
        lock.writeLock().lock();
        try {
            this.uiMaxFontSize = uiMaxFontSize;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    public String getUiDefaultTheme() {
        lock.readLock().lock();
        try {
            return uiDefaultTheme;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void setUiDefaultTheme(String uiDefaultTheme) {
        lock.writeLock().lock();
        try {
            this.uiDefaultTheme = uiDefaultTheme;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    // 网络配置的Getter和Setter
    public int getNetworkTimeoutSeconds() {
        lock.readLock().lock();
        try {
            return networkTimeoutSeconds;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void setNetworkTimeoutSeconds(int networkTimeoutSeconds) {
        lock.writeLock().lock();
        try {
            this.networkTimeoutSeconds = networkTimeoutSeconds;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    public int getNetworkRetryTimes() {
        lock.readLock().lock();
        try {
            return networkRetryTimes;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void setNetworkRetryTimes(int networkRetryTimes) {
        lock.writeLock().lock();
        try {
            this.networkRetryTimes = networkRetryTimes;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    public String getNetworkUserAgent() {
        lock.readLock().lock();
        try {
            return networkUserAgent;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void setNetworkUserAgent(String networkUserAgent) {
        lock.writeLock().lock();
        try {
            this.networkUserAgent = networkUserAgent;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    // 缓存配置的Getter和Setter
    public int getCacheMemoryMaxSize() {
        lock.readLock().lock();
        try {
            return cacheMemoryMaxSize;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void setCacheMemoryMaxSize(int cacheMemoryMaxSize) {
        lock.writeLock().lock();
        try {
            this.cacheMemoryMaxSize = cacheMemoryMaxSize;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    public int getCacheDiskMaxSizeMb() {
        lock.readLock().lock();
        try {
            return cacheDiskMaxSizeMb;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void setCacheDiskMaxSizeMb(int cacheDiskMaxSizeMb) {
        lock.writeLock().lock();
        try {
            this.cacheDiskMaxSizeMb = cacheDiskMaxSizeMb;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    public int getCacheChapterPreloadCount() {
        lock.readLock().lock();
        try {
            return cacheChapterPreloadCount;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void setCacheChapterPreloadCount(int cacheChapterPreloadCount) {
        lock.writeLock().lock();
        try {
            this.cacheChapterPreloadCount = cacheChapterPreloadCount;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    // 下载配置的Getter和Setter
    public int getDownloadThreadCount() {
        lock.readLock().lock();
        try {
            return downloadThreadCount;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void setDownloadThreadCount(int downloadThreadCount) {
        lock.writeLock().lock();
        try {
            this.downloadThreadCount = downloadThreadCount;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    public int getDownloadBufferSize() {
        lock.readLock().lock();
        try {
            return downloadBufferSize;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void setDownloadBufferSize(int downloadBufferSize) {
        lock.writeLock().lock();
        try {
            this.downloadBufferSize = downloadBufferSize;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    // 书架配置的Getter和Setter
    public int getBookshelfCheckUpdateIntervalHours() {
        lock.readLock().lock();
        try {
            return bookshelfCheckUpdateIntervalHours;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void setBookshelfCheckUpdateIntervalHours(int bookshelfCheckUpdateIntervalHours) {
        lock.writeLock().lock();
        try {
            this.bookshelfCheckUpdateIntervalHours = bookshelfCheckUpdateIntervalHours;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    // 日志配置的Getter和Setter
    public String getLogLevel() {
        lock.readLock().lock();
        try {
            return logLevel;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void setLogLevel(String logLevel) {
        lock.writeLock().lock();
        try {
            this.logLevel = logLevel;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    public int getLogFileMaxSizeMb() {
        lock.readLock().lock();
        try {
            return logFileMaxSizeMb;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void setLogFileMaxSizeMb(int logFileMaxSizeMb) {
        lock.writeLock().lock();
        try {
            this.logFileMaxSizeMb = logFileMaxSizeMb;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    public int getLogMaxHistoryDays() {
        lock.readLock().lock();
        try {
            return logMaxHistoryDays;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void setLogMaxHistoryDays(int logMaxHistoryDays) {
        lock.writeLock().lock();
        try {
            this.logMaxHistoryDays = logMaxHistoryDays;
        } finally {
            lock.writeLock().unlock();
        }
    }
}