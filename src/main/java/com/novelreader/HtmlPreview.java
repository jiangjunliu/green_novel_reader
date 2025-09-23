package com.novelreader;

import com.novelreader.utils.HttpUtils;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.select.Elements;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 用于预览网页HTML内容，帮助调试解析问题
 */
public class HtmlPreview {
    private static final Logger logger = LoggerFactory.getLogger(HtmlPreview.class);

    public static void main(String[] args) {
        String testUrl = "https://www.zjsw.org/book/123456/";
        
        System.out.println("开始获取小说详情页HTML内容...");
        String html = HttpUtils.getHtml(testUrl);
        
        if (html != null) {
            System.out.println("获取HTML成功，长度: " + html.length());
            
            // 使用Jsoup解析HTML
            Document doc = Jsoup.parse(html);
            
            // 查找可能的目录页链接
            System.out.println("\n查找可能的目录页链接：");
            Elements directoryLinks = doc.select("a:containsOwn(目录)");
            if (!directoryLinks.isEmpty()) {
                System.out.println("找到包含'目录'文本的链接：");
                directoryLinks.forEach(link -> {
                    String href = link.absUrl("href");
                    System.out.println("- " + link.text() + " (" + href + ")");
                    
                    // 如果找到目录页链接，尝试获取它
                    System.out.println("\n开始获取目录页HTML内容...");
                    String directoryHtml = HttpUtils.getHtml(href);
                    if (directoryHtml != null) {
                        System.out.println("获取目录页HTML成功，长度: " + directoryHtml.length());
                        analyzeDirectoryPage(directoryHtml);
                    }
                });
            } else {
                // 尝试从URL构造目录页链接
                String directoryUrl = testUrl.replace("book", "booklist");
                System.out.println("未找到目录链接，尝试构造目录页URL: " + directoryUrl);
                System.out.println("开始获取构造的目录页HTML内容...");
                String directoryHtml = HttpUtils.getHtml(directoryUrl);
                if (directoryHtml != null) {
                    System.out.println("获取构造的目录页HTML成功，长度: " + directoryHtml.length());
                    analyzeDirectoryPage(directoryHtml);
                }
            }
            
            // 检查是否有JavaScript代码可能加载章节列表
            System.out.println("\n检查JavaScript代码：");
            Elements scriptElements = doc.select("script");
            scriptElements.stream().limit(3).forEach(script -> {
                String scriptContent = script.data();
                if (scriptContent.contains("chapter")) {
                    System.out.println("发现可能包含章节的JavaScript代码片段：");
                    System.out.println(scriptContent.substring(0, Math.min(200, scriptContent.length())) + "...");
                }
            });
        } else {
            System.out.println("获取HTML失败");
        }
    }
    
    /**
     * 分析目录页的HTML内容
     */
    private static void analyzeDirectoryPage(String directoryHtml) {
        Document directoryDoc = Jsoup.parse(directoryHtml);
        
        // 查找可能的章节列表容器
        System.out.println("\n分析目录页结构：");
        System.out.println("目录页中所有的div类名：");
        directoryDoc.select("div").forEach(div -> {
            String className = div.className();
            if (!className.isEmpty()) {
                System.out.println("- " + className);
            }
        });
        
        // 查找包含大量链接的容器
        System.out.println("\n查找目录页中包含大量链接的容器：");
        directoryDoc.select("div").forEach(div -> {
            int linkCount = div.select("a").size();
            if (linkCount > 20) { // 章节列表通常包含更多链接
                System.out.println("- 类名: " + div.className() + "，链接数: " + linkCount);
                // 输出前5个链接示例
                div.select("a").stream().limit(5).forEach(a -> {
                    System.out.println("  - " + a.text() + " (" + a.absUrl("href") + ")");
                });
            }
        });
        
        // 尝试查找特定的目录相关类名
        System.out.println("\n尝试查找特定的目录相关容器：");
        String[] possibleContainerNames = {"list", "chapterlist", "chapter_list", "volumes", "volume", "zhangjie"};
        for (String name : possibleContainerNames) {
            Elements containers = directoryDoc.select("div[class*=" + name + "], ul[class*=" + name + "]");
            if (!containers.isEmpty()) {
                System.out.println("找到包含'" + name + "'的容器：");
                containers.forEach(container -> {
                    System.out.println("- 类名: " + container.className() + ", 链接数: " + container.select("a").size());
                });
            }
        }
    }
}