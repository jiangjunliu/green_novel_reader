package com.novelreader.model;

import java.io.Serializable;

/**
 * 章节类，存储章节信息
 */
public class Chapter implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String title;      // 章节标题
    private String url;        // 章节URL
    private int index;         // 章节索引
    private long contentSize;  // 章节内容大小
    private String cachedContent; // 缓存的章节内容
    private boolean isCached;  // 是否已缓存
    
    // 构造函数、getter和setter方法
    public Chapter() {
        this.isCached = false;
        this.cachedContent = "";
    }
    
    public Chapter(String title, String url, int index) {
        this.title = title;
        this.url = url;
        this.index = index;
        this.isCached = false;
        this.cachedContent = "";
    }
    
    public String getTitle() {
        return title;
    }
    
    public void setTitle(String title) {
        this.title = title;
    }
    
    public String getUrl() {
        return url;
    }
    
    public void setUrl(String url) {
        this.url = url;
    }
    
    public int getIndex() {
        return index;
    }
    
    public void setIndex(int index) {
        this.index = index;
    }
    
    public long getContentSize() {
        return contentSize;
    }
    
    public void setContentSize(long contentSize) {
        this.contentSize = contentSize;
    }
    
    public String getCachedContent() {
        return cachedContent;
    }
    
    public void setCachedContent(String cachedContent) {
        this.cachedContent = cachedContent;
        this.contentSize = cachedContent.length();
        this.isCached = true;
    }
    
    public boolean isCached() {
        return isCached;
    }
    
    public void setCached(boolean cached) {
        isCached = cached;
    }
    
    @Override
    public String toString() {
        return "Chapter{" +
                "title='" + title + '\'' +
                ", url='" + url + '\'' +
                ", index=" + index +
                ", isCached=" + isCached +
                '}';
    }
}