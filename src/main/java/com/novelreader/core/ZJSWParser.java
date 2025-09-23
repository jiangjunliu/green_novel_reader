package com.novelreader.core;

import com.novelreader.model.Chapter;
import com.novelreader.model.NovelInfo;
import com.novelreader.utils.HttpUtils;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 爪机书屋(zjsw.org)小说解析器
 */
public class ZJSWParser implements NovelParser {
    private static final Logger logger = LoggerFactory.getLogger(ZJSWParser.class);
    private static final String SITE_DOMAIN = "zjsw.org";
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    
    @Override
    public NovelInfo parseNovelInfo(String url) {
        logger.info("开始解析小说信息: {}", url);
        NovelInfo novelInfo = new NovelInfo();
        novelInfo.setSourceUrl(url);
        
        String html = HttpUtils.getHtml(url);
        if (html == null) {
            logger.error("获取小说信息失败: {}", url);
            return null;
        }
        
        Document doc = Jsoup.parse(html);
        
        // 解析小说标题（根据用户提供的网页结构，标题应该在页面标题中）
        Element titleElement = doc.selectFirst("head title");
        if (titleElement != null) {
            String fullTitle = titleElement.text();
            // 网页标题格式: 小说标题_作者_爪机书屋
            if (fullTitle.contains("_") && fullTitle.contains("爪机书屋")) {
                String[] parts = fullTitle.split("_");
                novelInfo.setTitle(parts[0]);
                if (parts.length > 1 && !parts[1].contains("爪机书屋")) {
                    novelInfo.setAuthor(parts[1]);
                }
            } else {
                novelInfo.setTitle(fullTitle);
            }
        }
        
        // 尝试从正文区域获取小说信息（根据用户提供的网页样例）
        Element contentElement = doc.selectFirst(".content");
        if (contentElement != null) {
            novelInfo.setDescription("从网页内容解析的小说");
        }
        
        // 记录当前时间作为更新时间
        novelInfo.setUpdateTime(LocalDateTime.now());
        
        logger.info("解析小说信息完成: {}", novelInfo.getTitle());
        return novelInfo;
    }
    
    @Override
    public List<Chapter> parseChapterList(String url) {
        logger.info("开始解析章节列表: {}", url);
        List<Chapter> chapters = new ArrayList<>();
        
        String html = HttpUtils.getHtml(url);
        if (html == null) {
            logger.error("获取网页内容失败");
            return chapters;
        }
        
        Document doc = Jsoup.parse(html);
        
        // 直接从当前页面提取章节列表
        logger.info("直接从当前页面提取章节列表");
        
        // 从URL中提取书籍ID
        String bookId = extractBookId(url);
        if (bookId == null) {
            logger.error("无法从URL提取书籍ID");
            return chapters;
        }
        
        // 方法1: 查找包含章节链接的元素（改进的选择器，适配实际网站结构）
        // 先尝试找到章节列表容器
        Element chapterListContainer = doc.selectFirst("div[id*='chapterlist'], div[class*='chapterlist']");
        Elements chapterElements;
        
        if (chapterListContainer != null) {
            // 如果找到章节列表容器，在其中查找链接
            chapterElements = chapterListContainer.select("a");
            logger.info("在章节列表容器中找到{}个链接", chapterElements.size());
        } else {
            // 否则查找所有包含"第X章"格式的a标签
            chapterElements = doc.select("a:matchesOwn(^第\\d+章)");
            logger.info("找到{}个章节链接", chapterElements.size());
        }
        
        if (!chapterElements.isEmpty()) {
            int index = 1;
            for (Element element : chapterElements) {
                String chapterTitle = element.text().trim();
                
                // 获取原始链接
                String originalUrl = element.absUrl("href");
                String chapterUrl = null;
                
                if (originalUrl != null && !originalUrl.isEmpty() && originalUrl.contains("zjsw.org")) {
                    chapterUrl = originalUrl;
                    logger.info("使用原始章节URL: {}", chapterUrl);
                } else {
                    // 如果没有完整URL，尝试从href属性获取相对路径
                    String href = element.attr("href");
                    if (href != null && !href.isEmpty()) {
                        // 尝试从相对路径中提取章节ID
                        if (href.matches(".*\\d+\\.html")) {
                            // 提取数字部分作为章节ID
                            String chapterId = href.replaceAll(".*\\/(\\d+)\\.html", "$1");
                            chapterUrl = "https://www.zjsw.org/read/" + bookId + "/" + chapterId + ".html";
                            logger.info("从相对路径提取章节ID并构建URL: {}", chapterUrl);
                        }
                    }
                }
                
                // 仅当成功获取或构建了有效URL时添加章节
                if (chapterUrl != null && !chapterUrl.isEmpty()) {
                    Chapter chapter = new Chapter(chapterTitle, chapterUrl, index);
                    chapters.add(chapter);
                    logger.debug("提取章节: {}, URL: {}", chapterTitle, chapterUrl);
                    index++;
                } else {
                    logger.warn("跳过无效章节URL: {}, 文本: {}", originalUrl, chapterTitle);
                }
            }
        } else {
            // 方法2: 查找所有可能的章节列表链接（支持其他布局）
            logger.warn("未找到标准格式的章节链接，尝试查找所有可能的章节列表");
            
            // 尝试查找包含章节链接的div或ul元素
            Elements possibleChapterLists = doc.select("div, ul").stream()
                .filter(el -> el.select("a").size() > 10 && 
                              el.select("a:matchesOwn(^第\\d+章)").size() > 3)
                .findFirst()
                .map(el -> el.select("a"))
                .orElse(new Elements());
            
            if (!possibleChapterLists.isEmpty()) {
                logger.info("找到可能的章节列表，包含{}个链接", possibleChapterLists.size());
                int index = 1;
                for (Element link : possibleChapterLists) {
                    String chapterTitle = link.text().trim();
                    String href = link.absUrl("href");
                    
                    if (href != null && !href.isEmpty() && href.contains("zjsw.org")) {
                        Chapter chapter = new Chapter(chapterTitle, href, index);
                        chapters.add(chapter);
                        logger.debug("提取章节: {}, URL: {}", chapterTitle, href);
                        index++;
                    }
                }
            } else {
                logger.error("未找到任何章节链接");
            }
        }
        
        logger.info("解析章节列表完成，共{}章", chapters.size());
        return chapters;
    }
    
    /**
     * 从URL中提取书籍ID
     */
    private String extractBookId(String url) {
        try {
            // 匹配 https://www.zjsw.org/read/325111/ 格式的URL
            if (url.contains("read/")) {
                int startIndex = url.indexOf("read/") + 5;
                int endIndex = url.indexOf('/', startIndex);
                if (endIndex > startIndex) {
                    String bookId = url.substring(startIndex, endIndex);
                    logger.info("从URL提取到书籍ID: {}", bookId);
                    return bookId;
                }
            }
            
            // 处理可能的其他格式，如 https://www.zjsw.org/book/325111/
            if (url.contains("book/")) {
                int startIndex = url.indexOf("book/") + 5;
                int endIndex = url.indexOf('/', startIndex);
                if (endIndex > startIndex) {
                    String bookId = url.substring(startIndex, endIndex);
                    logger.info("从URL提取到书籍ID: {}", bookId);
                    return bookId;
                }
            }
            
            // 处理可能的其他格式，如 https://www.zjsw.org/list/325111/
            if (url.contains("list/")) {
                int startIndex = url.indexOf("list/") + 5;
                int endIndex = url.indexOf('/', startIndex);
                if (endIndex > startIndex) {
                    String bookId = url.substring(startIndex, endIndex);
                    logger.info("从URL提取到书籍ID: {}", bookId);
                    return bookId;
                }
            }
            
            // 尝试直接从URL中提取数字ID
            String[] parts = url.split("/");
            for (String part : parts) {
                if (part.matches("\\d+")) {
                    logger.info("从URL中提取到数字ID: {}", part);
                    return part;
                }
            }
        } catch (Exception e) {
            logger.error("提取书籍ID失败: {}", e.getMessage());
        }
        logger.error("无法从URL提取书籍ID: {}", url);
        return null;
    }
    
    @Override
    public String parseChapterContent(Chapter chapter) {
        if (chapter == null || chapter.getUrl() == null) {
            logger.error("章节信息为空");
            return "";
        }
        
        logger.info("开始解析章节内容: {}, URL: {}", chapter.getTitle(), chapter.getUrl());
        StringBuilder contentBuilder = new StringBuilder();
        String url = chapter.getUrl();
        
        // 处理多页章节
        int page = 1;
        while (true) {
            String currentUrl = url;
            if (page > 1) {
                // 构建分页URL - 根据用户提供的规律: https://www.zjsw.org/read/325111/233313614_2.html
                if (url.contains("_")) {
                    // 如果URL已经包含分页信息，例如 _2.html，替换为新的分页号
                    currentUrl = url.replaceFirst("_\\d+", "_" + page);
                } else if (url.endsWith(".html")) {
                    // 如果是第一页URL，例如 .html，添加分页号
                    currentUrl = url.replace(".html", "_" + page + ".html");
                }
            }
            
            logger.info("正在获取章节内容: 页码={}, URL={}", page, currentUrl);
            String html = HttpUtils.getHtml(currentUrl);
            if (html == null || html.isEmpty()) {
                // 如果获取失败，可能是最后一页了
                if (page > 1) {
                    logger.info("获取第{}页失败，可能已经是最后一页", page);
                    break;
                }
                logger.error("获取章节内容失败: {}", currentUrl);
                return "";
            }
            
            Document doc = Jsoup.parse(html);
            
            // 提取章节内容 - 优化选择器以适配网站实际结构
            Element contentElement = doc.selectFirst(".content");
            if (contentElement == null) {
                // 尝试其他可能的选择器
                contentElement = doc.selectFirst("div[id*='content']");
                if (contentElement == null) {
                    logger.error("未找到章节内容元素");
                    if (page == 1) {
                        return "";
                    }
                    break;
                }
            }
            
            // 清理内容，移除广告和无关信息
            Elements ads = contentElement.select(".ad, .ad2, script, style, div[style*=display:none], p:containsOwn(爪机书屋), p:containsOwn(www.zjsw.org)");
            ads.remove();
            
            // 获取纯文本内容
            String content = contentElement.text().trim();
            if (!content.isEmpty()) {
                if (page > 1) {
                    contentBuilder.append("\n\n");
                }
                contentBuilder.append(content);
                logger.info("成功解析第{}页内容，长度: {}", page, content.length());
            } else {
                logger.warn("第{}页内容为空", page);
            }
            
            // 检查是否有下一页 - 改进的检测逻辑，结合多种方法
            boolean hasNextPage = false;
            
            // 方法1: 检查页码信息 (n/m 格式)
            Elements pageInfoElements = doc.select("div[class*='pageinfo'], span[class*='pageinfo'], p:contains('/')");
            for (Element info : pageInfoElements) {
                String pageInfo = info.text();
                if (pageInfo.matches(".*\\d+/\\d+.*")) {
                    // 提取n/m格式的页码信息
                    String[] parts = pageInfo.replaceAll("\\D+", "-").split("-");
                    List<String> numbers = new ArrayList<>();
                    for (String part : parts) {
                        if (part.matches("\\d+")) {
                            numbers.add(part);
                        }
                    }
                    
                    if (numbers.size() >= 2) {
                        try {
                            int currentPageNum = Integer.parseInt(numbers.get(0));
                            int totalPagesNum = Integer.parseInt(numbers.get(1));
                            
                            logger.info("检测到页码信息: {}/{}", currentPageNum, totalPagesNum);
                            if (currentPageNum < totalPagesNum) {
                                hasNextPage = true;
                                logger.info("当前页 < 总页数，存在下一页");
                                break;
                            }
                        } catch (NumberFormatException e) {
                            logger.warn("解析页码信息失败: {}", e.getMessage());
                        }
                    }
                }
            }
            
            if (!hasNextPage) {
                // 方法2: 检查下一页按钮
                Element nextPageElement = doc.selectFirst("a:containsOwn(下一页)");
                if (nextPageElement != null && nextPageElement.hasAttr("href")) {
                    hasNextPage = true;
                    logger.info("通过链接检测到下一页");
                }
            }
            
            if (!hasNextPage && page < 3) { // 限制最大页数以避免无限循环，改为3页
                // 方法3: 尝试构建并检查下一页URL
                String nextPageUrl;
                if (url.contains("_")) {
                    nextPageUrl = url.replaceFirst("_\\d+", "_" + (page + 1));
                } else if (url.endsWith(".html")) {
                    nextPageUrl = url.replace(".html", "_" + (page + 1) + ".html");
                } else {
                    nextPageUrl = url + "_" + (page + 1) + ".html";
                }
                
                // 尝试获取下一页URL的响应状态
                boolean nextPageExists = HttpUtils.isUrlReachable(nextPageUrl);
                if (nextPageExists) {
                    hasNextPage = true;
                    logger.info("检测到下一页: {}", nextPageUrl);
                }
            }
            
            if (!hasNextPage) {
                break;
            }
            
            page++;
            // 防止请求过快
            try {
                Thread.sleep(300); // 增加延迟以避免触发网站反爬机制
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        
        String finalContent = contentBuilder.toString();
        logger.info("解析章节内容完成: {}, 总内容长度: {}, 总页数: {}", 
                   chapter.getTitle(), finalContent.length(), page);
        return finalContent;
    }
    
    @Override
    public boolean supports(String url) {
        return url != null && url.contains(SITE_DOMAIN);
    }
}