package com.novelreader.manager;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.novelreader.config.AppConfig;
import com.novelreader.core.NovelParser;
import com.novelreader.core.ParserFactory;
import com.novelreader.model.Chapter;
import com.novelreader.model.NovelInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 书架管理器，用于管理用户的小说书架
 */
public class BookshelfManager {
    private static final Logger logger = LoggerFactory.getLogger(BookshelfManager.class);
    private static String DATA_DIR;
    private static String BOOKSHELF_FILE;
    private static String PROGRESS_FILE;
    private static final AppConfig appConfig = AppConfig.getInstance();
    
    // 静态初始化块，在类加载时设置默认路径
    static {
        updateDataPaths();
    }
    
    /**
     * 更新数据文件路径
     */
    public static void updateDataPaths() {
        DATA_DIR = appConfig.getAppDataDir();
        BOOKSHELF_FILE = Paths.get(DATA_DIR, "bookshelf.json").toString();
        PROGRESS_FILE = Paths.get(DATA_DIR, "progress.json").toString();
    }
    
    private final Map<String, NovelInfo> bookshelf; // key: sourceUrl
    private final Map<String, Integer> readingProgress; // key: sourceUrl, value: current chapter index
    private final ObjectMapper objectMapper;
    private final NovelContentManager contentManager;

    public BookshelfManager() {
        this.bookshelf = new ConcurrentHashMap<>();
        this.readingProgress = new ConcurrentHashMap<>();
        
        // 初始化ObjectMapper，设置正确的编码和日期时间处理
        this.objectMapper = new ObjectMapper();
        // 注册JavaTimeModule以支持Java 8日期时间类型
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        this.objectMapper.setSerializationInclusion(JsonInclude.Include.NON_NULL);
        this.objectMapper.findAndRegisterModules();
        
        this.contentManager = new NovelContentManager();
        
        // 初始化数据目录
        initDataDir();
        // 加载书架数据
        loadBookshelf();
        // 加载阅读进度
        loadProgress();
    }
    
    private void initDataDir() {
        File dataDir = new File(DATA_DIR);
        if (!dataDir.exists()) {
            try {
                boolean created = dataDir.mkdirs();
                if (created) {
                    logger.info("创建数据目录成功: {}", DATA_DIR);
                    // 创建目录后，立即创建一个测试文件来验证写入权限
                    File testFile = new File(dataDir, "test_write.txt");
                    boolean testFileCreated = testFile.createNewFile();
                    if (testFileCreated) {
                        testFile.delete(); // 测试完成后删除文件
                        logger.info("数据目录写入权限验证成功");
                    } else {
                        logger.warn("数据目录写入权限测试失败");
                    }
                } else {
                    logger.error("创建数据目录失败: {}", DATA_DIR);
                    // 尝试使用替代目录
                    String altDataDir = Paths.get(System.getProperty("user.dir"), ".novelreader").toString();
                    File altDir = new File(altDataDir);
                    if (altDir.mkdirs()) {
                        logger.info("创建替代数据目录成功: {}", altDataDir);
                        // 更新路径常量
                        DATA_DIR = altDataDir;
                        BOOKSHELF_FILE = Paths.get(DATA_DIR, "bookshelf.json").toString();
                        PROGRESS_FILE = Paths.get(DATA_DIR, "progress.json").toString();
                    }
                }
            } catch (Exception e) {
                logger.error("初始化数据目录时发生异常: {}", e.getMessage());
            }
        } else {
            // 检查目录是否可写
            try {
                File testFile = File.createTempFile("test", ".tmp", dataDir);
                testFile.delete();
                logger.info("数据目录可写性验证成功");
            } catch (IOException e) {
                logger.warn("数据目录可能不可写: {}", e.getMessage());
            }
        }
    }
    /**
     * 添加小说到书架
     * @param novelInfo 小说信息
     */
    public void addToBookshelf(NovelInfo novelInfo) {
        if (novelInfo == null || novelInfo.getSourceUrl() == null) {
            logger.error("添加到书架失败：小说信息为空");
            return;
        }
        
        bookshelf.put(novelInfo.getSourceUrl(), novelInfo);
        saveBookshelf();
        logger.info("添加小说到书架成功: {}", novelInfo.getTitle());
    }
    
    /**
     * 从书架移除小说
     * @param sourceUrl 小说来源URL
     */
    public void removeFromBookshelf(String sourceUrl) {
        if (sourceUrl == null) {
            logger.error("从书架移除失败：URL为空");
            return;
        }
        
        NovelInfo removed = bookshelf.remove(sourceUrl);
        if (removed != null) {
            // 同时移除阅读进度
            readingProgress.remove(sourceUrl);
            // 清理缓存内容
            contentManager.clearNovelContent(sourceUrl);
            
            saveBookshelf();
            saveProgress();
            logger.info("从书架移除小说成功: {}", removed.getTitle());
        }
    }
    
    /**
     * 获取书架上的所有小说
     * @return 小说信息列表
     */
    public List<NovelInfo> getAllNovels() {
        return new ArrayList<>(bookshelf.values());
    }
    
    /**
     * 根据URL获取小说信息
     * @param sourceUrl 小说来源URL
     * @return 小说信息
     */
    public NovelInfo getNovelByUrl(String sourceUrl) {
        return bookshelf.get(sourceUrl);
    }
    
    /**
     * 检查小说是否在书架上
     * @param sourceUrl 小说来源URL
     * @return 是否在书架上
     */
    public boolean isInBookshelf(String sourceUrl) {
        return bookshelf.containsKey(sourceUrl);
    }
    
    /**
     * 更新阅读进度
     * @param sourceUrl 小说来源URL
     * @param chapterIndex 章节索引
     */
    public void updateReadingProgress(String sourceUrl, int chapterIndex) {
        if (sourceUrl == null || chapterIndex < 0) {
            logger.error("更新阅读进度失败：参数无效");
            return;
        }
        
        readingProgress.put(sourceUrl, chapterIndex);
        saveProgress();
        logger.info("更新阅读进度成功: {}, 章节索引: {}", sourceUrl, chapterIndex);
    }
    
    /**
     * 获取阅读进度
     * @param sourceUrl 小说来源URL
     * @return 章节索引，如果没有记录则返回0
     */
    public int getReadingProgress(String sourceUrl) {
        if (sourceUrl == null) {
            return 0;
        }
        return readingProgress.getOrDefault(sourceUrl, 0);
    }
    
    /**
     * 异步检查书架上小说是否有更新
     */
    public void checkForUpdates() {
        logger.info("开始检查书架上的小说更新");
        
        new Thread(() -> {
            for (NovelInfo novelInfo : bookshelf.values()) {
                try {
                    // 只检查最近一个月读过的小说
                    if (novelInfo.getAddTime().isAfter(LocalDateTime.now().minusMonths(1))) {
                        NovelParser parser = ParserFactory.getInstance().getParser(novelInfo.getSourceUrl());
                        if (parser != null) {
                            NovelInfo updatedInfo = parser.parseNovelInfo(novelInfo.getSourceUrl());
                            if (updatedInfo != null && !Objects.equals(updatedInfo.getLastChapter(), novelInfo.getLastChapter())) {
                                novelInfo.setLastChapter(updatedInfo.getLastChapter());
                                novelInfo.setUpdateTime(updatedInfo.getUpdateTime());
                                novelInfo.setHasNewChapter(true);
                                logger.info("小说有更新: {}", novelInfo.getTitle());
                            }
                        }
                    }
                    // 避免请求过快
                    Thread.sleep(1000);
                } catch (Exception e) {
                    logger.error("检查小说更新失败: {}, 错误: {}", novelInfo.getTitle(), e.getMessage());
                }
            }
            saveBookshelf();
            logger.info("检查小说更新完成");
        }).start();
    }
    
    /**
     * 保存书架数据到文件
     */
    private void saveBookshelf() {
        try {
            List<NovelInfo> novelList = new ArrayList<>(bookshelf.values());
            
            // 确保目录存在
            File dir = new File(DATA_DIR);
            if (!dir.exists()) {
                if (!dir.mkdirs()) {
                    logger.warn("创建数据目录失败: {}", DATA_DIR);
                }
            }
            
            // 使用try-with-resources确保文件正确关闭，设置UTF-8编码
            try (FileOutputStream fos = new FileOutputStream(BOOKSHELF_FILE);
                 OutputStreamWriter osw = new OutputStreamWriter(fos, StandardCharsets.UTF_8)) {
                objectMapper.writeValue(osw, novelList);
            }
            
            logger.info("保存书架数据成功，共{}本小说，保存路径: {}", novelList.size(), BOOKSHELF_FILE);
        } catch (IOException e) {
            logger.error("保存书架数据失败: {}", e.getMessage(), e);
            
            // 尝试使用用户当前目录作为替代保存位置
            try {
                String altBookshelfFile = Paths.get(System.getProperty("user.dir"), "bookshelf_backup.json").toString();
                
                try (FileOutputStream fos = new FileOutputStream(altBookshelfFile);
                     OutputStreamWriter osw = new OutputStreamWriter(fos, StandardCharsets.UTF_8)) {
                    objectMapper.writeValue(osw, new ArrayList<>(bookshelf.values()));
                }
                
                logger.info("已将书架数据备份到: {}", altBookshelfFile);
            } catch (IOException ex) {
                logger.error("备份书架数据也失败: {}", ex.getMessage(), ex);
            }
        }
    }
    
    /**
     * 从文件加载书架数据
     */
    private void loadBookshelf() {
        File file = new File(BOOKSHELF_FILE);
        if (!file.exists()) {
            logger.info("书架文件不存在: {}", BOOKSHELF_FILE);
            // 尝试从备份文件加载
            File backupFile = new File(Paths.get(System.getProperty("user.dir"), "bookshelf_backup.json").toString());
            if (backupFile.exists()) {
                logger.info("发现备份文件，尝试从备份文件加载");
                try {
                    loadFromFile(backupFile);
                    // 将备份数据保存到主文件
                    saveBookshelf();
                } catch (Exception e) {
                    logger.error("从备份文件加载书架数据失败: {}", e.getMessage(), e);
                }
            }
            return;
        }

        try {
            logger.info("尝试从文件加载书架数据: {}", BOOKSHELF_FILE);
            loadFromFile(file);
        } catch (Exception e) {
            logger.error("加载书架数据失败: {}", e.getMessage(), e);
            
            // 尝试修复文件（可能是文件格式损坏）
            try {
                String content = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
                logger.debug("文件内容: {}", content.length() > 1000 ? content.substring(0, 1000) + "..." : content);
            } catch (IOException ex) {
                logger.error("读取文件内容失败: {}", ex.getMessage(), ex);
            }
        }
    }
    
    /**
     * 从指定文件加载书架数据的辅助方法
     */
    private void loadFromFile(File file) throws IOException {
        try (FileInputStream fis = new FileInputStream(file);
             InputStreamReader isr = new InputStreamReader(fis, StandardCharsets.UTF_8)) {
            List<NovelInfo> novelList = objectMapper.readValue(isr, 
                    objectMapper.getTypeFactory().constructCollectionType(List.class, NovelInfo.class));
            
            // 验证数据完整性
            int validNovels = 0;
            for (NovelInfo novelInfo : novelList) {
                if (novelInfo != null && novelInfo.getSourceUrl() != null) {
                    bookshelf.put(novelInfo.getSourceUrl(), novelInfo);
                    validNovels++;
                }
            }
            
            logger.info("加载书架数据成功，共{}本小说(有效数据: {})", validNovels, novelList.size());
        }
    }
    
    /**
     * 保存阅读进度到文件
     */
    private void saveProgress() {
        try {
            // 确保目录存在
            File dir = new File(DATA_DIR);
            if (!dir.exists()) {
                if (!dir.mkdirs()) {
                    logger.warn("创建数据目录失败: {}", DATA_DIR);
                }
            }
            
            // 使用try-with-resources确保文件正确关闭，设置UTF-8编码
            try (FileOutputStream fos = new FileOutputStream(PROGRESS_FILE);
                 OutputStreamWriter osw = new OutputStreamWriter(fos, StandardCharsets.UTF_8)) {
                objectMapper.writeValue(osw, readingProgress);
            }
            
            logger.info("保存阅读进度成功，共{}条记录", readingProgress.size());
        } catch (IOException e) {
            logger.error("保存阅读进度失败: {}", e.getMessage(), e);
        }
    }
    
    /**
     * 从文件加载阅读进度
     */
    private void loadProgress() {
        File file = new File(PROGRESS_FILE);
        if (!file.exists()) {
            logger.info("阅读进度文件不存在，将创建新文件");
            return;
        }
        
        try {
            // 使用try-with-resources确保文件正确关闭，设置UTF-8编码
            try (FileInputStream fis = new FileInputStream(file);
                 InputStreamReader isr = new InputStreamReader(fis, StandardCharsets.UTF_8)) {
                Map<String, Integer> progressMap = objectMapper.readValue(isr, 
                        objectMapper.getTypeFactory().constructMapType(Map.class, String.class, Integer.class));
                
                // 验证进度数据
                for (Map.Entry<String, Integer> entry : progressMap.entrySet()) {
                    if (entry.getKey() != null && entry.getValue() != null && entry.getValue() >= 0) {
                        readingProgress.put(entry.getKey(), entry.getValue());
                    }
                }
                
                logger.info("加载阅读进度成功，共{}条记录", readingProgress.size());
            }
        } catch (IOException e) {
            logger.error("加载阅读进度失败: {}", e.getMessage(), e);
        }
    }
    
    /**
     * 获取内容管理器实例
     * @return 内容管理器实例
     */
    public NovelContentManager getContentManager() {
        return contentManager;
    }
}