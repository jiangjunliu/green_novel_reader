package com.novelreader;

import com.novelreader.core.ParserFactory;
import com.novelreader.gui.NovelReaderGUI;
import com.novelreader.manager.BookshelfManager;
import com.novelreader.manager.NovelContentManager;
import com.novelreader.manager.NovelDownloadManager;

public class TestMain {
    public static void main(String[] args) {
        // 测试所有类的实例化
        BookshelfManager bookshelfManager = new BookshelfManager();
        NovelContentManager contentManager = new NovelContentManager();
        NovelDownloadManager downloadManager = new NovelDownloadManager(bookshelfManager);
        
        // 测试ParserFactory
        ParserFactory parserFactory = ParserFactory.getInstance();
        System.out.println("ParserFactory实例化成功");
        
        // 测试NovelReaderGUI三参数构造函数
        NovelReaderGUI gui = new NovelReaderGUI(bookshelfManager, contentManager, downloadManager);
        System.out.println("NovelReaderGUI实例化成功");
        
        System.out.println("所有测试通过！");
    }
}