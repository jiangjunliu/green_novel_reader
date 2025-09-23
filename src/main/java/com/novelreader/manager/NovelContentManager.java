package com.novelreader.manager;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.novelreader.Main;
import com.novelreader.config.AppConfig;
import com.novelreader.core.NovelParser;
import com.novelreader.core.ParserFactory;
import com.novelreader.model.Chapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 小说内容管理器，用于管理小说章节内容的缓存
 */
public class NovelContentManager {
    // 下载状态映射，用于跟踪下载任务
    private final Map<String, DownloadState> downloadStates = new ConcurrentHashMap<>();
    private static final Logger logger = LoggerFactory.getLogger(NovelContentManager.class);
    private String cacheDir; // 缓存目录，从AppConfig动态获取
    private static final int MAX_CACHE_SIZE = 100; // 最大缓存章节数
    private static final int PRELOAD_CHAPTER_COUNT = 10; // 预加载章节数量
    private static final int LOW_THRESHOLD_CHAPTERS = 2; // 剩余章节低于此值时触发预加载
    private static final int PARALLEL_LOAD_THREADS = 5; // 并行加载线程数
    
    // 内存缓存，使用Caffeine缓存库
    private final Cache<String, String> contentCache;
    // 小说章节映射，key: novelUrl, value: 章节列表
    private final Map<String, List<Chapter>> novelChaptersMap;
    
    public NovelContentManager() {
        this.contentCache = Caffeine.newBuilder()
                .maximumSize(MAX_CACHE_SIZE)
                .expireAfterWrite(24, TimeUnit.HOURS)
                .build();

        this.novelChaptersMap = new HashMap<>();
        this.cacheDir = null;

        // 初始化缓存目录
        initCacheDir();
    }
    
    /**
     * 从AppConfig更新缓存目录路径
     */
    public void updateCacheDir() {
        String newCacheDir = getCurrentCacheDir();
        if (newCacheDir != null && !newCacheDir.equals(cacheDir)) {
            cacheDir = newCacheDir;
            logger.info("缓存目录已更新为: {}", cacheDir);
            initCacheDir();
        }
    }
    
    /**
     * 获取当前缓存目录
     */
    private String getCurrentCacheDir() {
        AppConfig appConfig = Main.getAppConfig();
        return appConfig != null ? appConfig.getCacheDir() : 
               System.getProperty("user.home") + File.separator + ".novelreader" + File.separator + "cache";
    }
    
    /**
     * 下载状态内部类，用于跟踪下载进度
     */
    public class DownloadState {
        private final CountDownLatch latch;
        private final AtomicInteger completedCount;
        private final int totalCount;
        private boolean isCancelled;
        private String savePath;
        
        public DownloadState(int totalCount) {
            this.latch = new CountDownLatch(totalCount);
            this.completedCount = new AtomicInteger(0);
            this.totalCount = totalCount;
            this.isCancelled = false;
        }
        
        public int getCompletedCount() {
            return completedCount.get();
        }
        
        public int getTotalCount() {
            return totalCount;
        }
        
        public int getProgress() {
            return (int) ((completedCount.get() * 100.0) / totalCount);
        }
        
        public boolean isCancelled() {
            return isCancelled;
        }
        
        public void cancel() {
            isCancelled = true;
        }
        
        public void incrementCompleted() {
            completedCount.incrementAndGet();
            latch.countDown();
        }
        
        public void awaitCompletion() throws InterruptedException {
            latch.await();
        }
        
        public String getSavePath() {
            return savePath;
        }
        
        public void setSavePath(String savePath) {
            this.savePath = savePath;
        }
    }
    
    /**
     * 获取下载状态
     * @param novelUrl 小说URL
     * @return 下载状态，如果不存在则返回null
     */
    public DownloadState getDownloadState(String novelUrl) {
        return downloadStates.get(novelUrl);
    }
    
    /**
     * 取消下载任务
     * @param novelUrl 小说URL
     */
    public void cancelDownload(String novelUrl) {
        DownloadState state = downloadStates.get(novelUrl);
        if (state != null) {
            state.cancel();
            logger.info("已取消下载任务: {}", novelUrl);
        }
    }
    
    private void initCacheDir() {
        if (cacheDir == null) {
            cacheDir = getCurrentCacheDir();
        }
        File cacheDirFile = new File(cacheDir);
        if (!cacheDirFile.exists()) {
            boolean created = cacheDirFile.mkdirs();
            if (created) {
                logger.info("创建缓存目录成功: {}", cacheDir);
            } else {
                logger.error("创建缓存目录失败: {}", cacheDir);
            }
        }
    }
    /**
     * 加载小说章节列表
     * @param novelUrl 小说URL
     * @return 章节列表
     */
    public List<Chapter> loadChapters(String novelUrl) {
        if (novelUrl == null || novelUrl.isEmpty()) {
            logger.error("加载章节列表失败: URL为空");
            return Collections.emptyList();
        }
        
        // 检查是否已经加载过章节列表
        if (novelChaptersMap.containsKey(novelUrl)) {
            return novelChaptersMap.get(novelUrl);
        }
        
        NovelParser parser = ParserFactory.getInstance().getParser(novelUrl);
        if (parser == null) {
            logger.error("未找到支持的解析器: {}", novelUrl);
            return Collections.emptyList();
        }
        
        List<Chapter> chapters = parser.parseChapterList(novelUrl);
        if (chapters.isEmpty()) {
            logger.error("解析章节列表失败，章节为空: {}", novelUrl);
            return Collections.emptyList();
        }
        
        novelChaptersMap.put(novelUrl, chapters);
        logger.info("加载章节列表成功: {}, 共{}章", novelUrl, chapters.size());
        return chapters;
    }
    
    /**
     * 获取章节内容，会自动缓存和预加载
     * @param novelUrl 小说URL
     * @param chapterIndex 章节索引
     * @return 章节内容
     */
    public String getChapterContent(String novelUrl, int chapterIndex) {
        if (novelUrl == null || chapterIndex < 0) {
            logger.error("获取章节内容失败: 参数无效");
            return "";
        }
        
        List<Chapter> chapters = loadChapters(novelUrl);
        if (chapters.isEmpty() || chapterIndex >= chapters.size()) {
            logger.error("获取章节内容失败: 章节索引超出范围");
            return "";
        }
        
        Chapter chapter = chapters.get(chapterIndex);
        String cacheKey = generateCacheKey(novelUrl, chapterIndex);
        
        // 首先尝试从内存缓存获取
        String content = contentCache.getIfPresent(cacheKey);
        if (content != null) {
            logger.debug("从内存缓存获取章节内容: {}, 章节: {}", novelUrl, chapter.getTitle());
            return content;
        }
        
        // 尝试从磁盘缓存获取
        content = loadFromDiskCache(cacheKey);
        if (content != null && !content.isEmpty()) {
            contentCache.put(cacheKey, content);
            chapter.setCachedContent(content);
            logger.debug("从磁盘缓存获取章节内容: {}, 章节: {}", novelUrl, chapter.getTitle());
            
            // 开始预加载后续章节
            startPreloading(novelUrl, chapters, chapterIndex);
            
            return content;
        }
        
        // 从网络获取
        NovelParser parser = ParserFactory.getInstance().getParser(novelUrl);
        if (parser == null) {
            logger.error("未找到支持的解析器: {}", novelUrl);
            return "";
        }
        
        try {
            content = parser.parseChapterContent(chapter);
            if (content != null && !content.isEmpty()) {
                // 缓存到内存和磁盘
                contentCache.put(cacheKey, content);
                chapter.setCachedContent(content);
                saveToDiskCache(cacheKey, content);
                
                logger.info("从网络获取并缓存章节内容: {}, 章节: {}", novelUrl, chapter.getTitle());
                
                // 开始预加载后续章节
                startPreloading(novelUrl, chapters, chapterIndex);
                
                return content;
            }
        } catch (Exception e) {
            logger.error("获取章节内容异常: {}, 章节: {}, 错误: {}", novelUrl, chapter.getTitle(), e.getMessage());
        }
        
        return "";
    }
    
    /**
     * 异步预加载后续章节内容
     * @param novelUrl 小说URL
     * @param chapters 章节列表
     * @param currentIndex 当前章节索引
     */
    private void startPreloading(String novelUrl, List<Chapter> chapters, int currentIndex) {
        List<AsynchronousTaskManager.ParallelTask<Boolean>> tasks = new ArrayList<>();
        
        NovelParser parser = ParserFactory.getInstance().getParser(novelUrl);
        if (parser == null) {
            return;
        }

        // 检查是否需要触发预加载
        int cachedChaptersAfterCurrent = 0;
        for (int i = currentIndex + 1; i < chapters.size() && i <= currentIndex + PRELOAD_CHAPTER_COUNT; i++) {
            if (chapters.get(i).isCached()) {
                cachedChaptersAfterCurrent++;
            } else {
                break; // 遇到未缓存的章节就停止计数
            }
        }
        
        // 如果已缓存章节低于阈值，触发预加载
        if (cachedChaptersAfterCurrent < LOW_THRESHOLD_CHAPTERS) {
            logger.debug("剩余缓存章节不足，触发预加载: {}/{}章", cachedChaptersAfterCurrent, LOW_THRESHOLD_CHAPTERS);
            
            // 创建预加载任务
            for (int i = currentIndex + 1; i < chapters.size() && i <= currentIndex + PRELOAD_CHAPTER_COUNT; i++) {
                final int index = i;
                final Chapter chapter = chapters.get(index);
                
                if (!chapter.isCached()) {
                    tasks.add(() -> {
                        try {
                            String cacheKey = generateCacheKey(novelUrl, index);

                            // 先检查磁盘缓存
                            String content = loadFromDiskCache(cacheKey);
                            if (content == null || content.isEmpty()) {
                                // 从网络获取
                                content = parser.parseChapterContent(chapter);
                                if (content != null && !content.isEmpty()) {
                                    // 缓存到内存和磁盘
                                    contentCache.put(cacheKey, content);
                                    chapter.setCachedContent(content);
                                    saveToDiskCache(cacheKey, content);

                                    logger.info("预加载章节内容完成: {}, 章节: {}", novelUrl, chapter.getTitle());
                                }
                            } else {
                                // 缓存到内存
                                contentCache.put(cacheKey, content);
                                chapter.setCachedContent(content);
                            }

                            // 避免请求过快
                            Thread.sleep(100);
                            return true;
                        } catch (Exception e) {
                            logger.error("预加载章节内容异常: {}, 章节: {}, 错误: {}", novelUrl, chapter.getTitle(), e.getMessage());
                            return false;
                        }
                    });
                }
            }
            
            // 执行并行预加载
            if (!tasks.isEmpty()) {
                AsynchronousTaskManager.executeParallelTasks(tasks, new AsynchronousTaskManager.TaskCompletionCallback<Boolean>() {
                    @Override
                    public void onProgress(int completed, int total) {
                        logger.debug("预加载进度: {}/{}", completed, total);
                    }
                    
                    @Override
                    public void onError(int taskIndex, Exception e) {
                        logger.error("预加载任务出错: {}, 错误: {}", taskIndex, e.getMessage());
                    }
                    
                    @Override
                    public void onComplete(List<Boolean> results) {
                        int successCount = 0;
                        for (Boolean success : results) {
                            if (success) {
                                successCount++;
                            }
                        }
                        logger.info("预加载完成: 成功{}/{}章", successCount, results.size());
                    }
                });
            }
        }
    }
    
    /**
     * 批量并行加载章节内容，用于提高下载速度
     * @param novelUrl 小说URL
     * @param chapters 章节列表
     * @param startIndex 起始索引
     * @param endIndex 结束索引
     * @param callback 进度回调
     * @return 下载状态对象
     */
    public DownloadState batchLoadChapters(String novelUrl, List<Chapter> chapters, 
                                         int startIndex, int endIndex, 
                                         ChapterLoadCallback callback) {
        if (novelUrl == null || chapters == null || chapters.isEmpty()) {
            logger.error("批量加载章节参数无效");
            return null;
        }
        
        // 确保索引有效
        startIndex = Math.max(0, startIndex);
        endIndex = Math.min(chapters.size() - 1, endIndex);
        
        if (startIndex > endIndex) {
            logger.error("起始索引大于结束索引");
            return null;
        }
        
        final int totalChapters = endIndex - startIndex + 1;
        final DownloadState downloadState = new DownloadState(totalChapters);
        
        // 存储下载状态
        downloadStates.put(novelUrl, downloadState);
        
        NovelParser parser = ParserFactory.getInstance().getParser(novelUrl);
        if (parser == null) {
            logger.error("未找到支持的解析器: {}", novelUrl);
            downloadStates.remove(novelUrl);
            return null;
        }
        
        // 创建加载任务列表
        List<AsynchronousTaskManager.ParallelTask<ChapterContentResult>> tasks = new ArrayList<>();
        
        for (int i = startIndex; i <= endIndex; i++) {
            final int index = i;
            final Chapter chapter = chapters.get(i);
            
            tasks.add(() -> {
                String content = null;
                boolean success = false;
                
                try {
                    // 检查是否被取消
                    if (downloadState.isCancelled()) {
                        logger.info("下载任务已取消: {}, 章节: {}", novelUrl, chapter.getTitle());
                        return new ChapterContentResult(chapter, null, false);
                    }
                    
                    // 尝试从缓存获取
                    String cacheKey = generateCacheKey(novelUrl, index);
                    content = contentCache.getIfPresent(cacheKey);
                    
                    if (content == null || content.isEmpty()) {
                        content = loadFromDiskCache(cacheKey);
                        
                        if (content == null || content.isEmpty()) {
                            // 从网络获取
                            content = parser.parseChapterContent(chapter);
                            if (content != null && !content.isEmpty()) {
                                // 缓存到内存和磁盘
                                contentCache.put(cacheKey, content);
                                chapter.setCachedContent(content);
                                saveToDiskCache(cacheKey, content);
                                success = true;
                                logger.info("批量加载章节内容完成: {}, 章节: {}", novelUrl, chapter.getTitle());
                            }
                        } else {
                            // 缓存到内存
                            contentCache.put(cacheKey, content);
                            chapter.setCachedContent(content);
                            success = true;
                        }
                    } else {
                        success = true;
                    }
                    
                    // 避免请求过快
                    Thread.sleep(100);
                } catch (Exception e) {
                    logger.error("批量加载章节内容异常: {}, 章节: {}, 错误: {}", novelUrl, chapter.getTitle(), e.getMessage());
                }
                
                return new ChapterContentResult(chapter, content, success);
            });
        }
        
        // 执行并行加载任务
        AsynchronousTaskManager.executeParallelTasks(tasks, new AsynchronousTaskManager.TaskCompletionCallback<ChapterContentResult>() {
            @Override
            public void onProgress(int completed, int total) {
                downloadState.incrementCompleted();
                
                if (callback != null) {
                    // 回调通知UI更新进度
                    int progress = (int) ((downloadState.getCompletedCount() * 100.0) / totalChapters);
                    SwingUtilities.invokeLater(() -> {
                        callback.onProgress(downloadState.getCompletedCount(), totalChapters, progress);
                    });
                }
            }
            
            @Override
            public void onError(int taskIndex, Exception e) {
                downloadState.incrementCompleted();
                logger.error("批量加载任务出错: {}, 错误: {}", taskIndex, e.getMessage());
            }
            
            @Override
            public void onComplete(List<ChapterContentResult> results) {
                // 下载完成，从映射中移除
                downloadStates.remove(novelUrl);
                
                if (callback != null) {
                    SwingUtilities.invokeLater(() -> {
                        if (downloadState.isCancelled()) {
                            callback.onCancelled();
                        } else {
                            // 收集所有成功加载的章节
                            List<ChapterContentResult> successResults = new ArrayList<>();
                            for (ChapterContentResult result : results) {
                                if (result.isSuccess() && result.getContent() != null && !result.getContent().isEmpty()) {
                                    successResults.add(result);
                                }
                            }
                            callback.onComplete(successResults);
                        }
                    });
                }
                
                logger.info("批量加载章节完成: {}/{}章成功", results.stream().filter(ChapterContentResult::isSuccess).count(), results.size());
            }
        });
        
        return downloadState;
    }
    
    /**
     * 章节内容加载结果
     */
    public static class ChapterContentResult {
        private final Chapter chapter;
        private final String content;
        private final boolean success;
        
        public ChapterContentResult(Chapter chapter, String content, boolean success) {
            this.chapter = chapter;
            this.content = content;
            this.success = success;
        }
        
        public Chapter getChapter() {
            return chapter;
        }
        
        public String getContent() {
            return content;
        }
        
        public boolean isSuccess() {
            return success;
        }
    }
    
    /**
     * 章节加载回调接口
     */
    public interface ChapterLoadCallback {
        void onProgress(int current, int total, int progress);
        void onComplete(List<ChapterContentResult> results);
        void onError(String errorMessage);
        void onCancelled();
    }
    
    // 引入SwingUtilities类
    private static class SwingUtilities {
        public static void invokeLater(Runnable doRun) {
            javax.swing.SwingUtilities.invokeLater(doRun);
        }
    }
    
    /**
     * 从磁盘缓存加载章节内容
     * @param cacheKey 缓存键
     * @return 章节内容
     */
    private String loadFromDiskCache(String cacheKey) {
        try {
            if (cacheDir == null) {
                cacheDir = getCurrentCacheDir();
            }
            Path cacheFile = Paths.get(cacheDir, cacheKey + ".cache");
            if (Files.exists(cacheFile)) {
                return new String(Files.readAllBytes(cacheFile), "UTF-8");
            }
        } catch (IOException e) {
            logger.error("从磁盘缓存加载失败: {}, 错误: {}", cacheKey, e.getMessage());
        }
        return null;
    }
    
    /**
     * 将章节内容保存到磁盘缓存
     * @param cacheKey 缓存键
     * @param content 章节内容
     */
    private void saveToDiskCache(String cacheKey, String content) {
        try {
            if (cacheDir == null) {
                cacheDir = getCurrentCacheDir();
            }
            Path cacheFile = Paths.get(cacheDir, cacheKey + ".cache");
            Files.write(cacheFile, content.getBytes("UTF-8"));
        } catch (IOException e) {
            logger.error("保存到磁盘缓存失败: {}, 错误: {}", cacheKey, e.getMessage());
        }
    }
    
    /**
     * 生成缓存键
     * @param novelUrl 小说URL
     * @param chapterIndex 章节索引
     * @return 缓存键
     */
    private String generateCacheKey(String novelUrl, int chapterIndex) {
        // 对URL进行简单哈希，避免文件名过长
        int urlHash = novelUrl.hashCode();
        return "novel_" + urlHash + "_chapter_" + chapterIndex;
    }
    
    /**
     * 清理指定小说的缓存内容
     * @param novelUrl 小说URL
     */
    public void clearNovelContent(String novelUrl) {
        if (novelUrl == null) {
            return;
        }
        
        // 移除章节映射
        novelChaptersMap.remove(novelUrl);
        
        // 移除内存缓存
        Set<String> keysToRemove = new HashSet<>();
        for (String key : contentCache.asMap().keySet()) {
            if (key.contains("novel_" + novelUrl.hashCode() + "_chapter_")) {
                keysToRemove.add(key);
            }
        }
        for (String key : keysToRemove) {
            contentCache.invalidate(key);
        }
        
        // 清理磁盘缓存
        try {
            if (cacheDir == null) {
                cacheDir = getCurrentCacheDir();
            }
            Files.walk(Paths.get(cacheDir))
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().contains("novel_" + novelUrl.hashCode() + "_chapter_"))
                    .forEach(p -> {
                        try {
                            Files.deleteIfExists(p);
                        } catch (IOException e) {
                            logger.error("删除磁盘缓存文件失败: {}, 错误: {}", p, e.getMessage());
                        }
                    });
            
            logger.info("清理小说缓存成功: {}", novelUrl);
        } catch (IOException e) {
            logger.error("清理磁盘缓存异常: {}, 错误: {}", novelUrl, e.getMessage());
        }
    }
    
    /**
     * 清理所有缓存
     */
    public void clearAllCache() {
        // 清除内存缓存
        contentCache.invalidateAll();
        
        // 清除章节映射
        novelChaptersMap.clear();
        
        // 清除磁盘缓存
        try {
            if (cacheDir == null) {
                cacheDir = getCurrentCacheDir();
            }
            Files.walk(Paths.get(cacheDir))
                    .filter(Files::isRegularFile)
                    .forEach(p -> {
                        try {
                            Files.deleteIfExists(p);
                        } catch (IOException e) {
                            logger.error("删除磁盘缓存文件失败: {}, 错误: {}", p, e.getMessage());
                        }
                    });
            
            logger.info("清理所有缓存成功");
        } catch (IOException e) {
            logger.error("清理所有磁盘缓存异常: {}, 错误: {}", e.getMessage());
        }
    }
}