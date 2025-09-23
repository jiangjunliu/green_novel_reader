package com.novelreader.model;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 小说信息类，存储小说的基本信息
 */
public class NovelInfo implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String title;         // 小说标题
    private String author;        // 作者
    private String coverUrl;      // 封面图片URL
    private String description;   // 简介
    private String sourceUrl;     // 来源URL
    private String lastChapter;   // 最新章节
    private LocalDateTime updateTime; // 更新时间
    private LocalDateTime addTime;    // 添加到书架的时间
    private boolean hasNewChapter;    // 是否有更新
    
    // 构造函数、getter和setter方法
    public NovelInfo() {
        this.addTime = LocalDateTime.now();
        this.hasNewChapter = false;
    }
    
    public String getTitle() {
        return title;
    }
    
    public void setTitle(String title) {
        this.title = title;
    }
    
    public String getAuthor() {
        return author;
    }
    
    public void setAuthor(String author) {
        this.author = author;
    }
    
    public String getCoverUrl() {
        return coverUrl;
    }
    
    public void setCoverUrl(String coverUrl) {
        this.coverUrl = coverUrl;
    }
    
    public String getDescription() {
        return description;
    }
    
    public void setDescription(String description) {
        this.description = description;
    }
    
    public String getSourceUrl() {
        return sourceUrl;
    }
    
    public void setSourceUrl(String sourceUrl) {
        this.sourceUrl = sourceUrl;
    }
    
    public String getLastChapter() {
        return lastChapter;
    }
    
    public void setLastChapter(String lastChapter) {
        this.lastChapter = lastChapter;
    }
    
    public LocalDateTime getUpdateTime() {
        return updateTime;
    }
    
    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }
    
    public LocalDateTime getAddTime() {
        return addTime;
    }
    
    public void setAddTime(LocalDateTime addTime) {
        this.addTime = addTime;
    }
    
    public boolean isHasNewChapter() {
        return hasNewChapter;
    }
    
    public void setHasNewChapter(boolean hasNewChapter) {
        this.hasNewChapter = hasNewChapter;
    }
    
    @Override
    public String toString() {
        return "NovelInfo{" +
                "title='" + title + '\'' +
                ", author='" + author + '\'' +
                ", sourceUrl='" + sourceUrl + '\'' +
                ", lastChapter='" + lastChapter + '\'' +
                '}';
    }
}