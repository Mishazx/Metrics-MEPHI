# Task Queue Simulator

Spring Boot приложение для симуляции очереди задач с метриками Prometheus.

## Описание

Приложение имитирует обработку задач в очереди. Задачи добавляются в очередь и автоматически обрабатываются фоновым потоком, что создает нагрузку на CPU и память для демонстрации мониторинга.

## API Endpoints

- `GET /api/tasks/status` - Получить статистику очереди
- `POST /api/tasks/add?count=100` - Добавить N задач в очередь
- `POST /api/tasks/clear` - Очистить очередь
- `GET /actuator/prometheus` - Метрики Prometheus

## Метрики

Приложение экспортирует следующие метрики:

- `tasks.queue.size` - Текущий размер очереди
- `tasks.added` - Общее количество добавленных задач
- `tasks.completed` - Общее количество завершенных задач
- `tasks.failed` - Общее количество провалившихся задач
- `tasks.processing.time` - Время обработки задач

## Сборка Docker образа

```bash
cd spring-boot-app
docker build -t task-queue-simulator:latest .
```

## Запуск локально

```bash
mvn spring-boot:run
```

## Использование

1. Добавить задачи: `curl -X POST http://localhost:8080/api/tasks/add?count=1000`
2. Проверить статус: `curl http://localhost:8080/api/tasks/status`
3. Посмотреть метрики: `curl http://localhost:8080/actuator/prometheus`
4. Очистить очередь: `curl -X POST http://localhost:8080/api/tasks/clear`

