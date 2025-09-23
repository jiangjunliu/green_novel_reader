package com.novelreader.core;

import java.util.ArrayList;
import java.util.List;

/**
 * 解析器工厂类，用于根据URL选择合适的小说网站解析器
 */
public class ParserFactory {
    private static final ParserFactory instance = new ParserFactory();
    private final List<NovelParser> parsers = new ArrayList<>();
    
    private ParserFactory() {
        // 注册所有支持的解析器
        parsers.add(new ZJSWParser());
        // 后续可以在这里添加更多解析器
    }
    
    /**
     * 获取ParserFactory实例
     * @return ParserFactory实例
     */
    public static ParserFactory getInstance() {
        return instance;
    }
    
    /**
     * 根据URL获取合适的解析器
     * @param url 小说URL
     * @return 匹配的解析器，如果没有匹配的则返回null
     */
    public NovelParser getParser(String url) {
        for (NovelParser parser : parsers) {
            if (parser.supports(url)) {
                return parser;
            }
        }
        return null;
    }
    
    /**
     * 获取所有支持的解析器
     * @return 解析器列表
     */
    public List<NovelParser> getAllParsers() {
        return new ArrayList<>(parsers);
    }
    
    /**
     * 获取已注册的解析器列表
     * @return 已注册的解析器列表
     */
    public List<NovelParser> getRegisteredParsers() {
        return getAllParsers();
    }
    
    /**
     * 注册新的解析器
     * @param parser 要注册的解析器
     */
    public void registerParser(NovelParser parser) {
        if (parser != null && !parsers.contains(parser)) {
            parsers.add(parser);
        }
    }
}