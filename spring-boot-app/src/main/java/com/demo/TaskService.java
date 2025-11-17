package com.demo;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class TaskService {
    private final BlockingQueue<Task> taskQueue = new LinkedBlockingQueue<>();
    private final ExecutorService executorService = Executors.newFixedThreadPool(2);
    private volatile boolean processing = true;
    
    private final AtomicInteger totalTasks = new AtomicInteger(0);
    private final AtomicInteger completedTasks = new AtomicInteger(0);
    private final AtomicInteger failedTasks = new AtomicInteger(0);
    private final AtomicLong totalProcessingTime = new AtomicLong(0);
    
    private final Counter tasksAddedCounter;
    private final Counter tasksCompletedCounter;
    private final Counter tasksFailedCounter;
    private final Timer taskProcessingTimer;
    
    public TaskService(MeterRegistry meterRegistry) {
        this.tasksAddedCounter = Counter.builder("tasks.added")
                .description("Total number of tasks added to queue")
                .register(meterRegistry);
        
        this.tasksCompletedCounter = Counter.builder("tasks.completed")
                .description("Total number of tasks completed")
                .register(meterRegistry);
        
        this.tasksFailedCounter = Counter.builder("tasks.failed")
                .description("Total number of tasks failed")
                .register(meterRegistry);
        
        this.taskProcessingTimer = Timer.builder("tasks.processing.time")
                .description("Time taken to process tasks")
                .register(meterRegistry);
        
        // Register queue size gauge
        Gauge.builder("tasks.queue.size", taskQueue, BlockingQueue::size)
                .description("Current size of task queue")
                .register(meterRegistry);
    }
    
    @PostConstruct
    public void startProcessing() {
        // Start background task processor
        executorService.submit(this::processTasks);
    }
    
    public void addTasks(int count) {
        for (int i = 0; i < count; i++) {
            Task task = new Task(totalTasks.incrementAndGet());
            taskQueue.offer(task);
            tasksAddedCounter.increment();
        }
    }
    
    public void clearQueue() {
        taskQueue.clear();
        totalTasks.set(0);
        completedTasks.set(0);
        failedTasks.set(0);
        totalProcessingTime.set(0);
    }
    
    public TaskStats getStats() {
        return new TaskStats(
                taskQueue.size(),
                totalTasks.get(),
                completedTasks.get(),
                failedTasks.get(),
                totalProcessingTime.get()
        );
    }
    
    private void processTasks() {
        while (processing) {
            try {
                Task task = taskQueue.poll(1, TimeUnit.SECONDS);
                if (task != null) {
                    long startTime = System.currentTimeMillis();
                    
                    try {
                        // Simulate task processing (some CPU work)
                        processTask(task);
                        completedTasks.incrementAndGet();
                        tasksCompletedCounter.increment();
                        
                        long processingTime = System.currentTimeMillis() - startTime;
                        totalProcessingTime.addAndGet(processingTime);
                        taskProcessingTimer.record(processingTime, TimeUnit.MILLISECONDS);
                    } catch (Exception e) {
                        failedTasks.incrementAndGet();
                        tasksFailedCounter.increment();
                    }
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }
    
    private void processTask(Task task) {
        // Simulate some CPU-intensive work
        int sum = 0;
        for (int i = 0; i < 10000; i++) {
            sum += i * task.getId();
        }
        // Small delay to simulate I/O
        try {
            Thread.sleep(10);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
    
    public static class Task {
        private final int id;
        private final long createdAt;
        
        public Task(int id) {
            this.id = id;
            this.createdAt = System.currentTimeMillis();
        }
        
        public int getId() {
            return id;
        }
        
        public long getCreatedAt() {
            return createdAt;
        }
    }
    
    public static class TaskStats {
        private final int queueSize;
        private final int totalTasks;
        private final int completedTasks;
        private final int failedTasks;
        private final long totalProcessingTime;
        
        public TaskStats(int queueSize, int totalTasks, int completedTasks, 
                        int failedTasks, long totalProcessingTime) {
            this.queueSize = queueSize;
            this.totalTasks = totalTasks;
            this.completedTasks = completedTasks;
            this.failedTasks = failedTasks;
            this.totalProcessingTime = totalProcessingTime;
        }
        
        public int getQueueSize() {
            return queueSize;
        }
        
        public int getTotalTasks() {
            return totalTasks;
        }
        
        public int getCompletedTasks() {
            return completedTasks;
        }
        
        public int getFailedTasks() {
            return failedTasks;
        }
        
        public long getTotalProcessingTime() {
            return totalProcessingTime;
        }
        
        public double getAverageProcessingTime() {
            return completedTasks > 0 ? (double) totalProcessingTime / completedTasks : 0;
        }
    }
}

