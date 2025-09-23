package com.novelreader.manager;

import com.novelreader.Main;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 异步任务管理器，用于处理需要并行执行的任务
 */
public class AsynchronousTaskManager {
    private static final Logger logger = LoggerFactory.getLogger(AsynchronousTaskManager.class);
    private static final ExecutorService executorService = Main.executorService;
    private static final int MAX_CONCURRENT_TASKS = 5; // 最大并发任务数

    /**
     * 执行一组并行任务
     * @param tasks 任务列表
     * @param callback 完成回调
     * @param <T> 任务结果类型
     */
    public static <T> void executeParallelTasks(List<ParallelTask<T>> tasks, TaskCompletionCallback<T> callback) {
        if (tasks == null || tasks.isEmpty()) {
            if (callback != null) {
                callback.onComplete(new ArrayList<>());
            }
            return;
        }

        final List<T> results = new ArrayList<>();
        final AtomicInteger completedCount = new AtomicInteger(0);
        final int totalTasks = tasks.size();
        final CountDownLatch latch = new CountDownLatch(totalTasks);

        // 计算实际的并发任务数（不超过MAX_CONCURRENT_TASKS）
        int actualConcurrentTasks = Math.min(MAX_CONCURRENT_TASKS, totalTasks);
        logger.info("开始执行{}个并行任务，最大并发数：{}", totalTasks, actualConcurrentTasks);

        // 使用信号量控制并发数
        java.util.concurrent.Semaphore semaphore = new java.util.concurrent.Semaphore(actualConcurrentTasks);

        for (int i = 0; i < totalTasks; i++) {
            final int taskIndex = i;
            final ParallelTask<T> task = tasks.get(i);

            executorService.submit(() -> {
                try {
                    semaphore.acquire();
                    logger.debug("开始执行任务{}", taskIndex);
                    
                    T result = task.execute();
                    synchronized (results) {
                        results.add(result);
                    }
                    
                    int current = completedCount.incrementAndGet();
                    if (callback != null) {
                        callback.onProgress(current, totalTasks);
                    }
                    
                    logger.debug("任务{}执行完成，进度：{}/{}", taskIndex, current, totalTasks);
                } catch (Exception e) {
                    logger.error("任务{}执行异常: {}", taskIndex, e.getMessage());
                    if (callback != null) {
                        callback.onError(taskIndex, e);
                    }
                } finally {
                    semaphore.release();
                    latch.countDown();
                }
            });
        }

        // 等待所有任务完成
        executorService.submit(() -> {
            try {
                latch.await();
                logger.info("所有并行任务执行完成");
                if (callback != null) {
                    callback.onComplete(results);
                }
            } catch (InterruptedException e) {
                logger.error("等待任务完成时被中断: {}", e.getMessage());
                Thread.currentThread().interrupt();
            }
        });
    }

    /**
     * 并行任务接口
     * @param <T> 任务结果类型
     */
    public interface ParallelTask<T> {
        T execute() throws Exception;
    }

    /**
     * 任务完成回调接口
     * @param <T> 任务结果类型
     */
    public interface TaskCompletionCallback<T> {
        void onProgress(int completed, int total);
        void onError(int taskIndex, Exception e);
        void onComplete(List<T> results);
    }
}