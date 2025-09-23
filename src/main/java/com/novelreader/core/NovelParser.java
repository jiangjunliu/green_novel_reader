package com.novelreader.core;

import com.novelreader.model.Chapter;
import com.novelreader.model.NovelInfo;

import java.util.List;

/**
 * 小说网站解析器接口，用于定义通用的小说解析方法
 * 所有支持的小说网站都需要实现这个接口
 */
public interface NovelParser {
    
    /**
     * 解析小说信息
     * @param url 章节列表页URL
     * @return 小说信息对象
     */
    NovelInfo parseNovelInfo(String url);
    
    /**
     * 解析章节列表
     * @param url 章节列表页URL
     * @return 章节列表
     */
    List<Chapter> parseChapterList(String url);
    
    /**
     * 解析章节内容
     * @param chapter 章节对象，包含章节URL
     * @return 解析后的章节内容
     */
    String parseChapterContent(Chapter chapter);
    
    /**
     * 检查是否支持指定的URL
     * @param url 要检查的URL
     * @return 是否支持
     */
    boolean supports(String url);
}