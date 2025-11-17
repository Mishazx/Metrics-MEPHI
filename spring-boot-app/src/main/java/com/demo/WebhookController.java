package com.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;

@RestController
@RequestMapping("/api/webhook")
public class WebhookController {
    
    private static final Logger logger = LoggerFactory.getLogger(WebhookController.class);
    
    // Хранилище полученных алертов (в памяти, для демонстрации)
    private final Queue<AlertRecord> alertHistory = new ConcurrentLinkedQueue<>();
    private static final int MAX_HISTORY = 100; // Максимум 100 последних алертов
    
    @PostMapping("/alerts")
    public ResponseEntity<Map<String, String>> receiveAlert(@RequestBody Object alertPayload) {
        logger.info("Received alert from Grafana: {}", alertPayload);
        
        // Сохраняем алерт в историю
        AlertRecord record = new AlertRecord(LocalDateTime.now(), alertPayload.toString());
        alertHistory.offer(record);
        
        // Ограничиваем размер истории
        while (alertHistory.size() > MAX_HISTORY) {
            alertHistory.poll();
        }
        
        Map<String, String> response = new HashMap<>();
        response.put("status", "received");
        response.put("message", "Alert received and logged");
        response.put("timestamp", LocalDateTime.now().toString());
        
        return ResponseEntity.ok(response);
    }
    
    @GetMapping("/alerts/history")
    public ResponseEntity<Map<String, Object>> getAlertHistory() {
        List<Map<String, Object>> alerts = new ArrayList<>();
        
        for (AlertRecord record : alertHistory) {
            Map<String, Object> alert = new HashMap<>();
            alert.put("timestamp", record.getTimestamp().toString());
            alert.put("payload", record.getPayload());
            alerts.add(alert);
        }
        
        Map<String, Object> response = new HashMap<>();
        response.put("total", alerts.size());
        response.put("alerts", alerts);
        
        return ResponseEntity.ok(response);
    }
    
    @DeleteMapping("/alerts/history")
    public ResponseEntity<Map<String, String>> clearHistory() {
        alertHistory.clear();
        
        Map<String, String> response = new HashMap<>();
        response.put("message", "Alert history cleared");
        
        return ResponseEntity.ok(response);
    }
    
    private static class AlertRecord {
        private final LocalDateTime timestamp;
        private final String payload;
        
        public AlertRecord(LocalDateTime timestamp, String payload) {
            this.timestamp = timestamp;
            this.payload = payload;
        }
        
        public LocalDateTime getTimestamp() {
            return timestamp;
        }
        
        public String getPayload() {
            return payload;
        }
    }
}

