package com.demo;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {
    
    @Autowired
    private TaskService taskService;
    
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getStatus() {
        TaskService.TaskStats stats = taskService.getStats();
        
        Map<String, Object> response = new HashMap<>();
        response.put("queueSize", stats.getQueueSize());
        response.put("totalTasks", stats.getTotalTasks());
        response.put("completedTasks", stats.getCompletedTasks());
        response.put("failedTasks", stats.getFailedTasks());
        response.put("averageProcessingTime", stats.getAverageProcessingTime());
        
        return ResponseEntity.ok(response);
    }
    
    @PostMapping("/add")
    public ResponseEntity<Map<String, Object>> addTasks(
            @RequestParam(defaultValue = "100") int count) {
        taskService.addTasks(count);
        
        Map<String, Object> response = new HashMap<>();
        response.put("message", "Added " + count + " tasks to queue");
        response.put("queueSize", taskService.getStats().getQueueSize());
        
        return ResponseEntity.ok(response);
    }
    
    @PostMapping("/clear")
    public ResponseEntity<Map<String, String>> clearQueue() {
        taskService.clearQueue();
        
        Map<String, String> response = new HashMap<>();
        response.put("message", "Queue cleared");
        
        return ResponseEntity.ok(response);
    }
}

