package com.novelreader.manager;

import com.novelreader.model.Chapter;
import com.novelreader.model.NovelInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 小说下载管理器，用于将小说下载为不同的格式
 */
public class NovelDownloadManager {
    private static final Logger logger = LoggerFactory.getLogger(NovelDownloadManager.class);
    private static final String DOWNLOAD_DIR = System.getProperty("user.home") + File.separator + "Downloads" + File.separator + "Novels";
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    
    private final BookshelfManager bookshelfManager;
    private final Map<String, DownloadTask> activeDownloads;
    
    public NovelDownloadManager(BookshelfManager bookshelfManager) {
        this.bookshelfManager = bookshelfManager;
        this.activeDownloads = new ConcurrentHashMap<>();
        
        // 初始化下载目录
        initDownloadDir();
    }
    
    private void initDownloadDir() {
        File downloadDir = new File(DOWNLOAD_DIR);
        if (!downloadDir.exists()) {
            boolean created = downloadDir.mkdirs();
            if (created) {
                logger.info("创建下载目录成功: {}", DOWNLOAD_DIR);
            } else {
                logger.error("创建下载目录失败: {}", DOWNLOAD_DIR);
            }
        }
    }
    
    /**
     * 下载小说为TXT格式（支持选择保存目录和多线程下载）
     * @param novelInfo 小说信息
     * @param fullFilePath 完整的文件保存路径
     * @param callback 下载进度回调
     */
    public void downloadAsTxt(NovelInfo novelInfo, String fullFilePath, DownloadCallback callback) {
        downloadNovel(novelInfo, fullFilePath, callback, false);
    }
    
    /**
     * 下载小说为苹果文本格式（支持选择保存目录和多线程下载）
     * @param novelInfo 小说信息
     * @param fullFilePath 完整的文件保存路径
     * @param callback 下载进度回调
     */
    public void downloadAsAppleText(NovelInfo novelInfo, String fullFilePath, DownloadCallback callback) {
        downloadNovel(novelInfo, fullFilePath, callback, true);
    }
    
    /**
     * 取消指定小说的下载任务
     * @param novelUrl 小说URL
     */
    public void cancelDownload(String novelUrl) {
        DownloadTask task = activeDownloads.get(novelUrl);
        if (task != null) {
            task.cancel();
            activeDownloads.remove(novelUrl);
        }
    }
    
    /**
     * 取消所有下载任务
     */
    public void cancelAllDownloads() {
        for (String novelUrl : new ArrayList<>(activeDownloads.keySet())) {
            cancelDownload(novelUrl);
        }
    }
    
    /**
     * 获取下载任务数量
     */
    public int getActiveDownloadCount() {
        return activeDownloads.size();
    }
    
    /**
     * 下载小说的核心方法
     */
    private void downloadNovel(NovelInfo novelInfo, String fullFilePath, DownloadCallback callback, boolean isAppleFormat) {
        if (novelInfo == null || novelInfo.getSourceUrl() == null) {
            logger.error("下载小说失败: 小说信息为空");
            if (callback != null) {
                callback.onError("小说信息为空");
            }
            return;
        }
        
        String novelUrl = novelInfo.getSourceUrl();
        String title = novelInfo.getTitle();
        String author = novelInfo.getAuthor();
        
        // 确定文件路径和保存目录
        String filePath = fullFilePath;
        if (filePath == null || filePath.isEmpty()) {
            // 如果没有提供文件路径，则使用默认目录和文件名
            String finalSaveDir = DOWNLOAD_DIR;
            
            // 确保保存目录存在
            File dir = new File(finalSaveDir);
            if (!dir.exists()) {
                if (!dir.mkdirs()) {
                    logger.error("创建保存目录失败: {}", finalSaveDir);
                    if (callback != null) {
                        callback.onError("创建保存目录失败: " + finalSaveDir);
                    }
                    return;
                }
            }
            
            // 清理文件名中的非法字符
            String safeTitle = cleanFileName(title);
            String timestamp = LocalDateTime.now().format(DATE_FORMATTER);
            // 对于苹果格式，使用.txt扩展名但添加特殊标记
            String fileSuffix = isAppleFormat ? "_apple" : "";
            filePath = finalSaveDir + File.separator + safeTitle + fileSuffix + "_" + timestamp + ".txt";
        } else {
            // 确保文件所在目录存在
            File file = new File(filePath);
            File parentDir = file.getParentFile();
            if (parentDir != null && !parentDir.exists()) {
                if (!parentDir.mkdirs()) {
                    logger.error("创建保存目录失败: {}", parentDir.getAbsolutePath());
                    if (callback != null) {
                        callback.onError("创建保存目录失败: " + parentDir.getAbsolutePath());
                    }
                    return;
                }
            }
        }
        
        logger.info("开始下载小说: {}, 保存路径: {}", title, filePath);
        
        // 创建下载任务
        DownloadTask task = new DownloadTask(novelUrl, novelInfo, filePath, callback, isAppleFormat);
        activeDownloads.put(novelUrl, task);
        
        // 启动下载任务
        new Thread(task).start();
    }
    
    /**
     * 下载任务内部类
     */
    private class DownloadTask implements Runnable {
        private final String novelUrl;
        private final NovelInfo novelInfo;
        private final String filePath;
        private final DownloadCallback callback;
        private final boolean isAppleFormat;
        private volatile boolean cancelled = false;
        
        public DownloadTask(String novelUrl, NovelInfo novelInfo, String filePath, 
                          DownloadCallback callback, boolean isAppleFormat) {
            this.novelUrl = novelUrl;
            this.novelInfo = novelInfo;
            this.filePath = filePath;
            this.callback = callback;
            this.isAppleFormat = isAppleFormat;
        }
        
        public void cancel() {
            cancelled = true;
            // 通知内容管理器取消相关的加载任务
            NovelContentManager contentManager = bookshelfManager.getContentManager();
            contentManager.cancelDownload(novelUrl);
            
            logger.info("已取消下载任务: {}", novelInfo.getTitle());
        }
        
        @Override
        public void run() {
            try {
                NovelContentManager contentManager = bookshelfManager.getContentManager();
                List<Chapter> chapters = contentManager.loadChapters(novelUrl);
                
                if (cancelled) {
                    notifyError("下载已取消");
                    return;
                }
                
                if (chapters.isEmpty()) {
                    logger.error("下载失败: 未找到章节列表");
                    notifyError("未找到章节列表");
                    return;
                }
                
                // 批量并行加载所有章节内容
                NovelContentManager.DownloadState downloadState = contentManager.batchLoadChapters(
                        novelUrl, 
                        chapters, 
                        0, 
                        chapters.size() - 1,
                        new NovelContentManager.ChapterLoadCallback() {
                            @Override
                            public void onProgress(int current, int total, int progress) {
                                if (!cancelled) {
                                    notifyProgress(current, total, progress);
                                }
                            }

                            @Override
                            public void onComplete(List<NovelContentManager.ChapterContentResult> results) {
                                if (cancelled) {
                                    notifyError("下载已取消");
                                    return;
                                }

                                try {
                                    // 将加载好的章节内容写入文件
                                    writeNovelToFile(novelInfo, chapters, results, filePath, isAppleFormat);
                                    notifyComplete(filePath);
                                } catch (Exception e) {
                                    logger.error("写入文件失败: {}", e.getMessage());
                                    notifyError("写入文件失败: " + e.getMessage());
                                }
                            }

                            @Override
                            public void onError(String errorMessage) {
                                if (!cancelled) {
                                    notifyError(errorMessage);
                                }
                            }

                            @Override
                            public void onCancelled() {
                                notifyError("下载已取消");
                            }
                        }
                );
                
                // 如果下载状态不为null，则设置保存路径
                if (downloadState != null) {
                    downloadState.setSavePath(filePath);
                }
            } catch (Exception e) {
                if (!cancelled) {
                    logger.error("下载小说异常: {}, 错误: {}", novelInfo.getTitle(), e.getMessage());
                    notifyError(e.getMessage());
                }
            } finally {
                // 任务完成或取消后，从活跃下载列表中移除
                activeDownloads.remove(novelUrl);
            }
        }
        
        // 移除了onStart方法，因为DownloadCallback接口中没有定义这个方法
        
        private void notifyProgress(int current, int total, int progress) {
            if (callback != null) {
                javax.swing.SwingUtilities.invokeLater(() -> {
                    if (!cancelled) {
                        callback.onProgress(current, total, progress);
                    }
                });
            }
        }
        
        private void notifyComplete(String filePath) {
            if (callback != null) {
                javax.swing.SwingUtilities.invokeLater(() -> {
                    if (!cancelled) {
                        callback.onComplete(filePath);
                    }
                });
            }
        }
        
        private void notifyError(String errorMessage) {
            if (callback != null) {
                javax.swing.SwingUtilities.invokeLater(() -> {
                    if (!cancelled) {
                        callback.onError(errorMessage);
                    }
                });
            }
        }
    }
    
    /**
     * 将小说内容写入文件
     */
    private void writeNovelToFile(NovelInfo novelInfo, List<Chapter> chapters, 
                                List<NovelContentManager.ChapterContentResult> results, 
                                String filePath, boolean isAppleFormat) throws IOException {
        String title = novelInfo.getTitle();
        String author = novelInfo.getAuthor();
        
        try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
                new FileOutputStream(filePath), StandardCharsets.UTF_8))) {
            
            // 写入小说信息
            if (isAppleFormat) {
                writer.write("书名：" + title + "\r\n");
                if (author != null && !author.isEmpty()) {
                    writer.write("作者：" + author + "\r\n");
                }
                writer.write("下载时间：" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + "\r\n");
                writer.write("\r\n");
            } else {
                writer.write("书名：" + title + "\n");
                if (author != null && !author.isEmpty()) {
                    writer.write("作者：" + author + "\n");
                }
                writer.write("下载时间：" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + "\n");
                writer.write("\n");
                writer.write("\n");
            }
            
            // 创建章节内容映射，便于快速查找
            Map<String, String> chapterContentMap = new HashMap<>();
            for (NovelContentManager.ChapterContentResult result : results) {
                if (result.isSuccess() && result.getContent() != null && !result.getContent().isEmpty()) {
                    chapterContentMap.put(result.getChapter().getTitle(), result.getContent());
                }
            }
            
            // 按顺序写入章节内容
            for (Chapter chapter : chapters) {
                String content = chapterContentMap.getOrDefault(chapter.getTitle(), "[本章内容获取失败]");
                
                if (isAppleFormat) {
                    // 苹果格式使用等号包围标题，使用CRLF换行
                    writer.write("======== " + chapter.getTitle() + " ========" + "\r\n");
                    writer.write("\r\n");
                    
                    // 将内容中的换行符替换为CRLF
                    String formattedContent = content.replaceAll("\\r?\\n", "\r\n");
                    writer.write(formattedContent + "\r\n");
                    writer.write("\r\n");
                } else {
                    // 普通TXT格式
                    writer.write(chapter.getTitle() + "\n");
                    writer.write("\n");
                    writer.write(content + "\n");
                    writer.write("\n");
                }
                writer.flush();
            }
        }
        
        logger.info("下载小说完成: {}, 共{}章", title, chapters.size());
    }
    
    /**
     * 清理文件名中的非法字符
     * @param fileName 原始文件名
     * @return 清理后的文件名
     */
    private String cleanFileName(String fileName) {
        if (fileName == null || fileName.isEmpty()) {
            return "untitled";
        }
        // 替换Windows文件名中的非法字符
        return fileName.replaceAll("[" + File.separatorChar + ":" + "*" + "?" + "\\\"" + "<" + ">" + "|" + "]", "_");
    }
    
    /**
     * 获取下载目录
     * @return 下载目录路径
     */
    public String getDownloadDir() {
        return DOWNLOAD_DIR;
    }
    
    /**
     * 下载进度回调接口
     */
    public interface DownloadCallback {
        /**
         * 下载进度更新
         * @param current 当前下载的章节数
         * @param total 总章节数
         * @param progress 进度百分比
         */
        void onProgress(int current, int total, int progress);
        
        /**
         * 下载完成
         * @param filePath 下载的文件路径
         */
        void onComplete(String filePath);
        
        /**
         * 下载错误
         * @param errorMessage 错误信息
         */
        void onError(String errorMessage);
    }
}