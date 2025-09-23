package com.novelreader.utils;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * HTTP请求工具类，用于发送HTTP请求获取网页内容
 */
public class HttpUtils {
    private static final Logger logger = LoggerFactory.getLogger(HttpUtils.class);
    private static final OkHttpClient client;
    
    static {
        // 初始化OkHttpClient，设置超时时间
        client = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .followRedirects(true)
                .build();
    }
    
    /**
     * 发送GET请求获取网页内容
     * @param url 请求URL
     * @return 网页内容
     */
    public static String getHtml(String url) {
        if (url == null || url.isEmpty()) {
            // 获取调用栈信息，以便定位问题
            StackTraceElement[] stackTrace = Thread.currentThread().getStackTrace();
            if (stackTrace.length >= 3) {
                StackTraceElement caller = stackTrace[2];
                logger.error("URL为空，调用者: {}#{}，行号: {}", 
                            caller.getClassName(), caller.getMethodName(), caller.getLineNumber());
            } else {
                logger.error("URL为空");
            }
            return null;
        }
        
        Request request = new Request.Builder()
                .url(url)
                .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/91.0.4472.124 Safari/537.36")
                .addHeader("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,*/*;q=0.8")
                .addHeader("Accept-Language", "zh-CN,zh;q=0.8,en-US;q=0.5,en;q=0.3")
                .get()
                .build();
        
        try (Response response = client.newCall(request).execute()) {
            if (response.isSuccessful() && response.body() != null) {
                return response.body().string();
            } else {
                logger.error("请求失败: {} {}", response.code(), response.message());
                return null;
            }
        } catch (IOException e) {
            logger.error("请求异常: {}", e.getMessage());
            return null;
        }
    }
    
    /**
     * 发送GET请求获取二进制数据（如图片）
     * @param url 请求URL
     * @return 二进制数据
     */
    public static byte[] getBytes(String url) {
        if (url == null || url.isEmpty()) {
            logger.error("URL为空");
            return null;
        }
        
        Request request = new Request.Builder()
                .url(url)
                .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/91.0.4472.124 Safari/537.36")
                .get()
                .build();
        
        try (Response response = client.newCall(request).execute()) {
            if (response.isSuccessful() && response.body() != null) {
                return response.body().bytes();
            } else {
                logger.error("请求失败: {} {}", response.code(), response.message());
                return null;
            }
        } catch (IOException e) {
            logger.error("请求异常: {}", e.getMessage());
            return null;
        }
    }
    
    /**
     * 检查URL是否可达
     * @param url 要检查的URL
     * @return 是否可达
     */
    public static boolean isUrlReachable(String url) {
        if (url == null || url.isEmpty()) {
            return false;
        }
        
        Request request = new Request.Builder()
                .url(url)
                .head()
                .build();
        
        try (Response response = client.newCall(request).execute()) {
            return response.isSuccessful();
        } catch (IOException e) {
            logger.error("检查URL可达性异常: {}", e.getMessage());
            return false;
        }
    }
}