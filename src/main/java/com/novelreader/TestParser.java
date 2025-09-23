package com.novelreader;

import com.novelreader.core.ParserFactory;
import com.novelreader.core.ZJSWParser;
import com.novelreader.model.Chapter;
import com.novelreader.model.NovelInfo;
import com.novelreader.utils.HttpUtils;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import java.util.List;
import java.util.logging.Logger;
import java.util.logging.Level;
import java.util.logging.SimpleFormatter;
import java.util.logging.ConsoleHandler;
import java.io.IOException;

public class TestParser {
    public static void main(String[] args) {
        // 测试爪机书屋的一个小说URL（根据用户提供的正确格式）
        String novelUrl = "https://www.zjsw.org/read/325111/";
        
        System.out.println("开始测试HTTP请求...");
        // 测试HTTP请求
        String html = HttpUtils.getHtml(novelUrl);
        if (html == null) {
            System.out.println("HTTP请求失败，无法获取网页内容");
            return;
        }
        System.out.println("HTTP请求成功，获取到网页内容长度: " + html.length());
        
        // 测试解析器支持
        ZJSWParser parser = new ZJSWParser();
        System.out.println("解析器是否支持该URL: " + parser.supports(novelUrl));
        
        // 测试解析小说信息
        System.out.println("开始解析小说信息...");
        NovelInfo novelInfo = parser.parseNovelInfo(novelUrl);
        if (novelInfo == null) {
            System.out.println("解析小说信息失败");
        } else {
            System.out.println("解析小说信息成功:");
            System.out.println("标题: " + novelInfo.getTitle());
            System.out.println("作者: " + novelInfo.getAuthor());
            System.out.println("最新章节: " + novelInfo.getLastChapter());
            System.out.println("更新时间: " + novelInfo.getUpdateTime());
        }
        
        // 测试章节列表解析
        System.out.println("\n=== 测试章节列表解析 ===");
        List<Chapter> chapters = parser.parseChapterList(novelUrl);
        
        // 关键信息：章节列表解析结果
        System.out.println("\n【关键信息】章节列表解析结果：");
        if (chapters.isEmpty()) {
            System.out.println("【错误】章节列表为空！");
        } else {
            System.out.println("【成功】成功解析到" + chapters.size() + "章");
            // 打印前5章作为示例
            System.out.println("【示例】前5章信息：");
            for (int i = 0; i < Math.min(5, chapters.size()); i++) {
                System.out.println("  " + (i+1) + ". " + chapters.get(i).getTitle() + " => " + chapters.get(i).getUrl());
            }
            
            // 测试章节内容解析
            System.out.println("\n======================= 开始测试章节内容解析 =======================");
            // 选择前2章进行测试
            for (int i = 0; i < Math.min(2, chapters.size()); i++) {
                testChapterContentParsing(parser, chapters.get(i));
            }
            
            // 特别测试分页章节
            System.out.println("\n======================= 测试分页章节内容解析 =======================");
            // 根据用户提供的分页URL规律，构造一个分页章节测试
            String samplePageUrl = "https://www.zjsw.org/read/325111/233313614.html";
            Chapter samplePageChapter = new Chapter("测试分页章节", samplePageUrl, 173);
            testChapterContentParsing(parser, samplePageChapter);
        }
        
        // 详细分析网页结构
        System.out.println("\n=== 网页结构分析 ===");
        Document doc = Jsoup.parse(html);
        
        // 检查书籍ID提取
        ZJSWParser zjswParser = (ZJSWParser)parser;
        // 由于Java的访问限制，我们直接输出URL信息
        System.out.println("\n【关键信息】URL分析：");
        System.out.println("原始URL: " + novelUrl);
        if (novelUrl.contains("read/")) {
            int startIndex = novelUrl.indexOf("read/") + 5;
            int endIndex = novelUrl.indexOf('/', startIndex);
            if (endIndex > startIndex) {
                String bookId = novelUrl.substring(startIndex, endIndex);
                System.out.println("从URL提取到的书籍ID: " + bookId);
                System.out.println("构造的示例章节URL: https://www.zjsw.org/read/" + bookId + "/1.html");
            }
        }
        
        // 检查URL可达性
        System.out.println("\n【关键信息】URL可达性: " + HttpUtils.isUrlReachable(novelUrl));
    }
    
    /**
     * 测试章节内容解析
     */
    private static void testChapterContentParsing(ZJSWParser parser, Chapter chapter) {
        System.out.println("\n【测试章节】开始解析章节内容: " + chapter.getTitle());
        System.out.println("【测试章节】章节URL: " + chapter.getUrl());
        
        long startTime = System.currentTimeMillis();
        String content = parser.parseChapterContent(chapter);
        long endTime = System.currentTimeMillis();
        
        if (content != null && !content.isEmpty()) {
            System.out.println("【测试结果】章节内容解析成功！");
            System.out.println("【测试结果】内容长度: " + content.length() + " 字符");
            System.out.println("【测试结果】解析耗时: " + (endTime - startTime) + " ms");
            
            // 输出前200个字符作为示例
            int previewLength = Math.min(200, content.length());
            System.out.println("【内容预览】" + content.substring(0, previewLength) + "...");
        } else {
            System.out.println("【测试结果】章节内容解析失败或内容为空");
        }
        System.out.println("【测试章节】解析完成: " + chapter.getTitle());
    }
    
    /**
     * 分析网页结构，帮助调试章节提取问题
     */
    private static void analyzeWebPageStructure(String html) {
        System.out.println("\n=== 网页结构分析 ===");
        Document doc = Jsoup.parse(html);
        
        // 打印所有带有read/的a标签
        System.out.println("\n包含'read/'的a标签：");
        Elements readLinks = doc.select("a[href*='read/']");
        for (int i = 0; i < Math.min(20, readLinks.size()); i++) {
            Element link = readLinks.get(i);
            System.out.println("- " + link.text().trim() + " => " + link.absUrl("href"));
        }
        
        // 打印所有带有html后缀的a标签
        System.out.println("\n以'.html'结尾的a标签：");
        Elements htmlLinks = doc.select("a[href$='.html']");
        for (int i = 0; i < Math.min(20, htmlLinks.size()); i++) {
            Element link = htmlLinks.get(i);
            System.out.println("- " + link.text().trim() + " => " + link.absUrl("href"));
        }
        
        // 打印所有ID和class包含list的元素
        System.out.println("\nID或Class包含'list'的元素：");
        Elements listElements = doc.select("[id*='list'],[class*='list']");
        for (Element element : listElements) {
            System.out.println("- 标签：" + element.tagName() + ", ID: " + element.id() + ", Class: " + element.className());
        }
        
        // 打印body中的所有div元素及其class
        System.out.println("\nBody中的div元素及其class：");
        Elements divs = doc.select("body div");
        for (int i = 0; i < Math.min(30, divs.size()); i++) {
            Element div = divs.get(i);
            System.out.println("- Class: " + div.className());
        }
    }
}