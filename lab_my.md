# Отчет: Создание дашборда в Grafana для мониторинга Java-приложения

## Часть 1: Подготовка окружения

### Шаг 1: Запуск Minikube кластера
Запускаем Minikube кластер для дальнейшей работы.
**Запуск кластера:**
* **Команда:** `minikube start --driver=docker`
* **Скриншот:**
![[Pasted image 20251114221417.png]]

**Примечание:** Запуск кластера может занять несколько минут. Дождитесь сообщения об успешном запуске.

**Проверка работы кластера:**
* **Команда:** `kubectl get nodes`
* **Скриншот:**
![[Pasted image 20251114221435.png]]

### Шаг 2: Создание namespace monitoring
Создаем отдельный namespace для компонентов мониторинга.
**Создание namespace:**
* **Команда:** `kubectl create namespace monitoring`
* **Скриншот:**
![[Pasted image 20251114221450.png]]

**Проверка создания namespace:**
* **Команда:** `kubectl get namespaces | grep monitoring`
* **Скриншот:**
![[Pasted image 20251114221504.png]]

### Шаг 3: Создание Spring Boot приложения
Создаем Spring Boot приложение для симуляции очереди задач с метриками Prometheus.
**Структура проекта:**
Создана структура проекта `spring-boot-app/`:
```
spring-boot-app/
├── src/
│   └── main/
│       ├── java/com/demo/
│       │   ├── Application.java
│       │   ├── TaskController.java
│       │   ├── TaskService.java
│       │   └── WebhookController.java
│       └── resources/
│           └── application.properties
├── Dockerfile
├── pom.xml
└── README.md
```

**Основные компоненты:**
1. **TaskController** - REST контроллер с тремя endpoints:
   - `GET /api/tasks/status` - получение статистики очереди
   - `POST /api/tasks/add?count=100` - добавление N задач в очередь
   - `POST /api/tasks/clear` - очистка очереди

2. **TaskService** - сервис для обработки задач в фоновом режиме с экспортом метрик Prometheus

3. **Метрики Prometheus:**
   - `tasks.queue.size` - текущий размер очереди
   - `tasks.added` - общее количество добавленных задач
   - `tasks.completed` - общее количество завершенных задач
   - `tasks.failed` - общее количество провалившихся задач
   - `tasks.processing.time` - время обработки задач

**Зависимости в pom.xml:**
```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 
         http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-parent</artifactId>
        <version>3.2.0</version>
        <relativePath/>
    </parent>

    <groupId>com.demo</groupId>
    <artifactId>task-queue-simulator</artifactId>
    <version>1.0.0</version>
    <name>Task Queue Simulator</name>
    <description>Spring Boot application for task queue simulation with Prometheus metrics</description>

    <properties>
        <java.version>17</java.version>
    </properties>

    <dependencies>
        <!-- Spring Boot Web -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>

        <!-- Spring Boot Actuator -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-actuator</artifactId>
        </dependency>

        <!-- Micrometer Prometheus -->
        <dependency>
            <groupId>io.micrometer</groupId>
            <artifactId>micrometer-registry-prometheus</artifactId>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
            </plugin>
        </plugins>
    </build>
</project>

```

**Конфигурация application.properties:**
```properties
# Server configuration
server.port=8080

# Actuator configuration
management.endpoints.web.exposure.include=prometheus,health,info
management.endpoint.prometheus.enabled=true
management.metrics.export.prometheus.enabled=true

# Application name
spring.application.name=task-queue-simulator
```

**Сборка Docker образа:**
* **Команда:** `docker build -t task-queue-simulator:latest .`
* **Скриншот:**
![[Pasted image 20251114231909.png]]

---

## Часть 2: Установка Prometheus
### Шаг 1: Добавление репозитория Prometheus
Добавляем официальный Helm репозиторий Prometheus для установки через Helm.
**Добавление репозитория:**
* **Команда:** `helm repo add prometheus-community https://prometheus-community.github.io/helm-charts`
* **Скриншот:**
![[Pasted image 20251114221601.png]]

**Обновление репозиториев:**
* **Команда:** `helm repo update`
* **Скриншот:**
![[Pasted image 20251114221642.png]]

**Проверка добавленного репозитория:**
* **Команда:** `helm repo list`
* **Скриншот:**
![[Pasted image 20251114221654.png]]

### Шаг 2: Создание конфигурации Prometheus
Создаем файл конфигурации `prometheus-values.yaml` для настройки Prometheus.
**Содержимое файла prometheus-values.yaml:**
```yaml
server:
  persistentVolume:
    enabled: false
  service:
    type: NodePort
    nodePort: 30090

alertmanager:
  enabled: false

pushgateway:
  enabled: false

nodeExporter:
  enabled: true

kubeStateMetrics:
  enabled: true

serverFiles:
  prometheus.yml:
    scrape_configs:
    - job_name: prometheus
      static_configs:
      - targets: [localhost:9090]
    - job_name: 'kubernetes-pods'
      kubernetes_sd_configs:
      - role: pod
      relabel_configs:
      - source_labels: [__meta_kubernetes_pod_annotation_prometheus_io_scrape]
        action: keep
        regex: true
      - source_labels: [__meta_kubernetes_pod_annotation_prometheus_io_path]
        action: replace
        target_label: __metrics_path__
        regex: (.+)
      - source_labels: [__address__, __meta_kubernetes_pod_annotation_prometheus_io_port]
        action: replace
        regex: ([^:]+)(?::\d+)?;(\d+)
        replacement: $1:$2
        target_label: __address__
      - action: labelmap
        regex: __meta_kubernetes_pod_label_(.+)
      - source_labels: [__meta_kubernetes_namespace]
        action: replace
        target_label: kubernetes_namespace
      - source_labels: [__meta_kubernetes_pod_name]
        action: replace
        target_label: kubernetes_pod_name
```

### Шаг 3: Установка Prometheus
Устанавливаем Prometheus используя подготовленный файл конфигурации.
**Установка Prometheus:**
* **Команда:** `helm install prometheus prometheus-community/prometheus -f prometheus-values.yaml --namespace monitoring`
* **Скриншот:**
![[Pasted image 20251114222333.png]]

**Проверка работы подов Prometheus:**
* **Команда:** `kubectl get pods -n monitoring`
* **Скриншот:**
![[Pasted image 20251114222432.png]]

**Ожидание готовности подов:**
* **Команда:** `kubectl wait --for=condition=ready pod -l app.kubernetes.io/name=prometheus -n monitoring --timeout=300s`
* **Скриншот:**
![[Pasted image 20251114222511.png]]

### Шаг 4: Доступ к Prometheus
Настраиваем доступ к веб-интерфейсу Prometheus.
**Открытие сервиса Prometheus через Minikube:**
* **Команда:** `minikube service prometheus-server -n monitoring`
* **Скриншот:**
![[Pasted image 20251114222551.png]]

**Примечание:** Команда автоматически откроет браузер с доступом к Prometheus.

---

## Часть 3: Установка Grafana и интеграция с Prometheus
### Шаг 1: Добавление репозитория Grafana
Добавляем официальный Helm репозиторий Grafana для установки через Helm.
**Добавление репозитория:**
* **Команда:** `helm repo add grafana https://grafana.github.io/helm-charts`
* **Скриншот:**
![[Pasted image 20251114222656.png]]

**Обновление репозиториев:**
* **Команда:** `helm repo update`
* **Скриншот:**
![[Pasted image 20251114222725.png]]

**Проверка добавленного репозитория:**
* **Команда:** `helm repo list`
* **Скриншот:**
![[Pasted image 20251114222808.png]]

### Шаг 2: Создание конфигурации Grafana
Создаем файл конфигурации `grafana-values.yaml` для настройки Grafana.
**Содержимое файла grafana-values.yaml:**
```yaml
persistence:
  enabled: false

adminPassword: "admin123"

datasources:
  datasources.yaml:
    apiVersion: 1
    datasources:
    - name: Prometheus
      type: prometheus
      access: proxy
      url: http://prometheus-server.monitoring.svc.cluster.local
      isDefault: true

service:
  type: NodePort
  nodePort: 30300

sidecar:
  dashboards:
    enabled: true
    label: grafana_dashboard
  datasources:
    enabled: true
    label: grafana_datasource
```

### Шаг 3: Установка Grafana
Устанавливаем Grafana используя подготовленный файл конфигурации.
**Установка Grafana:**
* **Команда:** `helm install grafana grafana/grafana -f grafana-values.yaml --namespace monitoring`
* **Скриншот:**
![[Pasted image 20251114222909.png]]

**Проверка работы подов Grafana:**
* **Команда:** `kubectl get pods -n monitoring`
* **Скриншот:**
![[Pasted image 20251114223435.png]]

**Ожидание готовности подов:**
* **Команда:** `kubectl wait --for=condition=ready pod -l app.kubernetes.io/name=grafana -n monitoring --timeout=300s`
* **Скриншот:**
![[Pasted image 20251114223459.png]]

### Шаг 4: Получение пароля администратора
Получаем пароль администратора Grafana из Kubernetes Secret.
**Получение пароля:**
* **Команда:** `kubectl get secret --namespace monitoring grafana -o jsonpath="{.data.admin-password}" | base64 --decode ; echo`
* **Скриншот:**
![[Pasted image 20251114223546.png]]

### Шаг 5: Доступ к веб-интерфейсу Grafana
Настраиваем доступ к веб-интерфейсу Grafana.
**Открытие сервиса Grafana через Minikube:**
* **Команда:** `minikube service grafana -n monitoring`
* **Скриншот:**
![[Pasted image 20251114223621.png]]

**Примечание:** Команда автоматически откроет браузер с доступом к Grafana.

**Скриншот страницы входа в Grafana:**
* **URL:** `http://[minikube-ip]:30300`
* **Логин:** `admin`
* **Пароль:** *(используйте пароль, полученный на шаге 4)*
* **Скриншот:**
![[Pasted image 20251114223825.png]]

**Скриншот главной страницы Grafana после входа:**
* **Скриншот:**
![[Pasted image 20251114223811.png]]

### Шаг 6: Проверка источника данных Prometheus
Проверяем, что источник данных Prometheus был автоматически добавлен через конфигурацию.
**Через веб-интерфейс:**
1. Переходим в **Connections** → **Data sources**
* **Скриншот:**
![[Pasted image 20251114223859.png]]

2. Открываем источник данных **Prometheus**
* **Скриншот:**
![[Pasted image 20251114223938.png]]

3. Проверяем подключение к Prometheus
* **Скриншот:**
![[Pasted image 20251114224006.png]]

**Через kubectl (альтернативная проверка):**
* **Команда:** `kubectl get configmap -n monitoring | grep grafana`
* **Скриншот:**
![[Pasted image 20251114224035.png]]

---

## Часть 4: Развертывание Spring Boot приложения
### Шаг 1: Создание манифеста приложения
Создаем файл `spring-boot-app.yaml` для развертывания Spring Boot приложения с метриками Prometheus.
**Содержимое файла spring-boot-app.yaml:**
```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: spring-boot-demo
  namespace: monitoring
spec:
  replicas: 1
  selector:
    matchLabels:
      app: spring-boot-demo
  template:
    metadata:
      labels:
        app: spring-boot-demo
      annotations:
        prometheus.io/scrape: "true"
        prometheus.io/port: "8080"
        prometheus.io/path: "/actuator/prometheus"
    spec:
      containers:
      - name: app
        ports:
        - containerPort: 8080
        env:
        - name: JAVA_OPTS
          value: "-Xmx300m -Xms150m"
        image: task-queue-simulator:latest
        imagePullPolicy: Never
        resources:
          limits:
            memory: "512Mi"
            cpu: "500m"
---
apiVersion: v1
kind: Service
metadata:
  name: spring-boot-demo
  namespace: monitoring
spec:
  selector:
    app: spring-boot-demo
  ports:
  - port: 8080
    targetPort: 8080
  type: ClusterIP
```

### Шаг 2: Развертывание приложения
Применяем манифест для создания Deployment и Service.
**Применение манифеста:**
* **Команда:** `kubectl apply -f spring-boot-app.yaml`
* **Скриншот:**
![[Pasted image 20251114224342.png]]

**Проверка работы подов приложения:**
* **Команда:** `kubectl get pods -n monitoring`
* **Скриншот:**
![[Pasted image 20251114232223.png]]

**Ожидание готовности пода:**
* **Команда:** `kubectl wait --for=condition=ready pod -l app=spring-boot-demo -n monitoring --timeout=300s`
* **Скриншот:**
![[Pasted image 20251114232251.png]]

**Проверка логов приложения:**
* **Команда:** `kubectl logs -n monitoring -l app=spring-boot-demo --tail=20`
* **Скриншот:**
![[Pasted image 20251114232328.png]]

### Шаг 3: Проверка доступности метрик
Проверяем, что Prometheus собирает метрики с приложения.
**Проверка метрик через port-forward:**
* **Команда:** `kubectl port-forward -n monitoring svc/spring-boot-demo 8080:8080`
* **Скриншот:**
![[Pasted image 20251114232401.png]]

**Проверка эндпоинта метрик:**
* **URL:** `http://localhost:8080/actuator/prometheus`
* **Скриншот:**
![[Pasted image 20251114232509.png]]

**Проверка в Prometheus:**
1. Открываем Prometheus UI
2. Переходим в **Status** → **Targets**
* **Скриншот:**
![[Pasted image 20251114232607.png]]

**Примечание:** Видим статус `kubernetes-pods` UP идем дальше

---

## Часть 5: Создание пользовательских панелей
### Шаг 1: Создание нового дашборда
Создаем новый дашборд для размещения наших кастомных панелей.
**Действия в веб-интерфейсе:**
1. Переходим в **Dashboards** → **New** → **New dashboard**
* **Скриншот:**
![[Pasted image 20251114232906.png]]

2. Нажимаем **Add visualization** для создания первой панели
* **Скриншот:**
![[Pasted image 20251114233002.png]]

### Шаг 2: Создание панели "JVM Heap Memory Usage"
Создаем панель для отображения использования памяти кучи JVM.
**Настройки панели:**
- **Query:** `jvm_memory_used_bytes{area="heap", kubernetes_namespace="monitoring"}.  найти надо
- **Visualization:** Time series
- **Unit:** bytes(IEC)
- **Title:** JVM Heap Memory Usage
* **Скриншот запроса:**
![[Pasted image 20251116174720.png]]

* **Скриншот готовой панели:**
![[Pasted image 20251116174754.png]]

### Шаг 3: Создание панели "Process CPU Usage"
Создаем панель для отображения использования CPU процессом.
**Настройки панели:**
- **Query:** `process_cpu_usage{kubernetes_namespace="monitoring"}`
- **Visualization:** Time series
- **Unit:** Percent (0.0-1.0)
- **Title:** Process CPU Usage

* **Скриншот запроса:**
![[Pasted image 20251116175411.png]]

* **Скриншот готовой панели:**
![[Pasted image 20251116175323.png]]


---

## Часть 6: Импорт готового дашборда (ID 4701)
### Шаг 1: Импорт дашборда
Импортируем популярный дашборд для мониторинга Java-приложений с Micrometer.
**Действия в веб-интерфейсе:**
1. Переходим в **Dashboards** → **Browse** → **New** → **Import**
* **Скриншот:**
![[Pasted image 20251116181401.png]]

2. Вводим ID дашборда: `4701`
* **Скриншот:**
![[Pasted image 20251116181715.png]]

3. Нажимаем **Load** и выбираем источник данных **Prometheus** и нажимаем **Import**
* **Скриншот:**
![[Pasted image 20251116181439.png]]

**Полный вид импортированного дашборда:**
![[Pasted image 20251116181741.png]]

---

## Часть 7: Настройка алертинга
### Шаг 1: Создание Contact Point
Создаем точку контакта для отправки уведомлений о срабатывании алертов.
**Действия в веб-интерфейсе:**
1. Переходим в **Alerting** → **Contact points** → **Add contact point**
* **Скриншот:**
![[Pasted image 20251116183446.png]]

2. Настраиваем contact point:

**Вариант 1: Использование webhook endpoint приложения (рекомендуется)**
В Spring Boot приложение добавлен webhook endpoint для приема алертов. Получаем URL:
* **Команда 1:** `minikube ip`
* **Скриншот:**
![[Pasted image 20251116185659.png]]

* **Команда 2:** `kubectl get svc -n monitoring spring-boot-demo`
* **Скриншот:**
![[Pasted image 20251116185737.png]]
**Формируем URL:** `http://[minikube-ip]:30080/api/webhook/alerts`
Например, в нашем случае Minikube IP = `192.168.58.2`, то URL будет: `http://192.168.58.2:30080/api/webhook/alerts`

**Настройки contact point:**
- **Name:** webhook-notifications
- **Type:** Webhook
- **URL:** `http://[minikube-ip]:30080/api/webhook/alerts`
* **Скриншот:**
![[Pasted image 20251116192912.png]]

### Шаг 2: Создание Alert Rule
Создаем правило алерта для мониторинга использования CPU.
**Действия в веб-интерфейсе:**
1. Переходим в **Alerting** → **Alert rules** → **New alert rule**
* **Скриншот:**
![[Pasted image 20251116194048.png]]

2. Настраиваем запрос (Query):
- Переходим на вкладку **Query**
- **Rule name:** `CPU Usage`
- В поле **Query A** вводим: `process_cpu_usage{kubernetes_namespace="monitoring"} * 100`
- **Data source:** Prometheus
- **Legend:** CPU Usage
- **Is above:** `60`
* **Скриншот:**
![[Pasted image 20251116195424.png]]

2. Настраиваем аннотации (Annotations) и уведомления  (Notifications):
- Переходим на вкладку **Annotations**
- **Summary:** `CPU usage: {{ $values.A.Value }}%`
- **Description:** `CPU usage exceeded 60% for pod {{ $labels.kubernetes_pod_name }}
- **Contact point:** выбираем `webhook-notifications` (созданный на шаге 1)`
* **Скриншот:**
![[Pasted image 20251116205154.png]]
  

### Шаг 3: Настройка Notification Policy
Настраиваем политику уведомлений для отправки алертов в contact point.
**Действия в веб-интерфейсе:**
1. Переходим в **Alerting** → **Notification policies** → **New nested policy**
* **Скриншот:**
![[Pasted image 20251116210718.png]]

2. Настраиваем policy:
- **Matcher:** `severity = critical`
- **Contact point:** webhook-notifications
* **Скриншот:**
![[Pasted image 20251116210824.png]]

3. Сохраняем policy
* **Скриншот:**
![[Pasted image 20251116210846.png]]

---

## Часть 8: Тестирование алерта
### Шаг 1: Генерация нагрузки
Создаем нагрузку на приложение для увеличения использования CPU и проверки срабатывания алерта.
**Создание пода с нагрузкой:**
* **Команда:** `kubectl run -n monitoring cpu-stress --image=busybox --restart=Never -- /bin/sh -c "yes > /dev/null & sleep 60"`
* **Скриншот:**
![[Pasted image 20251116211012.png]]
**Примечание:** Эта команда создаст временный под, который будет генерировать нагрузку на CPU.

### Шаг 2: Мониторинг метрик
Наблюдаем за ростом использования CPU на дашборде.
**Открываем дашборд с панелью Process CPU Usage:**
* **Скриншот:**
![[Pasted image 20251116212256.png]]

### Шаг 3: Проверка уведомления
Проверяем, что уведомление было отправлено в webhook.
**Если использовали webhook endpoint приложения:**
Проверяем историю полученных алертов через API:

до алерта:
![[Pasted image 20251116211355.png]]

* **Команда:** `curl http://[minikube-ip]:30080/api/webhook/alerts/history`
* **Скриншот:**
![[Pasted image 20251116211420.png]]

## Приложение: YAML файлы конфигурации
### Файл prometheus-values.yaml

```yaml
server:
  persistentVolume:
    enabled: false
  service:
    type: NodePort
    nodePort: 30090

alertmanager:
  enabled: false

pushgateway:
  enabled: false

nodeExporter:
  enabled: true

kubeStateMetrics:
  enabled: true

serverFiles:
  prometheus.yml:
    scrape_configs:
    - job_name: prometheus
      static_configs:
      - targets: [localhost:9090]
    - job_name: 'kubernetes-pods'
      kubernetes_sd_configs:
      - role: pod
      relabel_configs:
      - source_labels: [__meta_kubernetes_pod_annotation_prometheus_io_scrape]
        action: keep
        regex: true
      - source_labels: [__meta_kubernetes_pod_annotation_prometheus_io_path]
        action: replace
        target_label: __metrics_path__
        regex: (.+)
      - source_labels: [__address__, __meta_kubernetes_pod_annotation_prometheus_io_port]
        action: replace
        regex: ([^:]+)(?::\d+)?;(\d+)
        replacement: $1:$2
        target_label: __address__
      - action: labelmap
        regex: __meta_kubernetes_pod_label_(.+)
      - source_labels: [__meta_kubernetes_namespace]
        action: replace
        target_label: kubernetes_namespace
      - source_labels: [__meta_kubernetes_pod_name]
        action: replace
        target_label: kubernetes_pod_name
```

### Файл grafana-values.yaml
```yaml
persistence:
  enabled: false

adminPassword: "admin123"

datasources:
  datasources.yaml:
    apiVersion: 1
    datasources:
    - name: Prometheus
      type: prometheus
      access: proxy
      url: http://prometheus-server.monitoring.svc.cluster.local
      isDefault: true

service:
  type: NodePort
  nodePort: 30300

sidecar:
  dashboards:
    enabled: true
    label: grafana_dashboard
  datasources:
    enabled: true
    label: grafana_datasource
```

### Файл spring-boot-app.yaml
```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: spring-boot-demo
  namespace: monitoring
spec:
  replicas: 1
  selector:
    matchLabels:
      app: spring-boot-demo
  template:
    metadata:
      labels:
        app: spring-boot-demo
      annotations:
        prometheus.io/scrape: "true"
        prometheus.io/port: "8080"
        prometheus.io/path: "/actuator/prometheus"
    spec:
      containers:
      - name: app
        ports:
        - containerPort: 8080
        env:
        - name: JAVA_OPTS
          value: "-Xmx300m -Xms150m"
        image: task-queue-simulator:latest
        imagePullPolicy: Never
        resources:
          limits:
            memory: "512Mi"
            cpu: "500m"
---
apiVersion: v1
kind: Service
metadata:
  name: spring-boot-demo
  namespace: monitoring
spec:
  selector:
    app: spring-boot-demo
  ports:
  - port: 8080
    targetPort: 8080
    nodePort: 30080
  type: NodePort

```

---

## Заключение

В ходе выполнения лабораторной работы была успешно установлена и настроена система мониторинга для Java-приложения на базе Kubernetes, Prometheus и Grafana.

Все требования задания выполнены:
- ✅ Установлен Minikube, Prometheus, Grafana
- ✅ Интегрирован Prometheus как data source в Grafana
- ✅ Создано 2 пользовательских панели (Heap Memory, CPU Usage)
- ✅ Импортирован дашборд ID 4701
- ✅ Настроен алерт на превышение 60% использования CPU
- ✅ Протестирована система мониторинга и алертинга 

**Основные достижения:**
1. **Установка и настройка инфраструктуры:** Успешно развернут Kubernetes кластер с помощью Minikube, установлены Prometheus и Grafana через Helm с необходимыми конфигурациями.
2. **Интеграция компонентов:** Prometheus автоматически настроен как источник данных в Grafana через конфигурацию, что упростило процесс настройки.
3. **Мониторинг приложения:** Spring Boot приложение развернуто с правильными аннотациями для автоматического обнаружения Prometheus, метрики JVM успешно собираются и отображаются.
4. **Визуализация:** Созданы пользовательские панели для мониторинга ключевых метрик (память, CPU) и импортирован готовый дашборд для комплексного мониторинга JVM.
5. **Алертинг:** Настроена система алертинга с отправкой уведомлений через webhook, протестирована генерацией нагрузки и подтверждена работоспособность.

Система мониторинга полностью функциональна и готова к использованию для отслеживания состояния Java-приложений в Kubernetes кластере.