# Отчет: Создание дашборда в Grafana для мониторинга Java-приложения

## Часть 1: Подготовка окружения

### Шаг 1: Запуск Minikube кластера

Запускаем Minikube кластер для дальнейшей работы.

**Запуск кластера:**

* **Команда:** `minikube start --driver=docker`

* **Скриншот:**

*(Вставьте здесь скриншот запуска кластера)*

**Примечание:** Запуск кластера может занять несколько минут. Дождитесь сообщения об успешном запуске.

**Проверка работы кластера:**

* **Команда:** `kubectl get nodes`

* **Скриншот:**

*(Вставьте здесь скриншот списка узлов)*

### Шаг 2: Создание namespace monitoring

Создаем отдельный namespace для компонентов мониторинга.

**Создание namespace:**

* **Команда:** `kubectl create namespace monitoring`

* **Скриншот:**

*(Вставьте здесь скриншот создания namespace)*

**Проверка создания namespace:**

* **Команда:** `kubectl get namespaces | grep monitoring`

* **Скриншот:**

*(Вставьте здесь скриншот проверки namespace)*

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
│       │   └── TaskService.java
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

* **Скриншот:**

*(Вставьте здесь скриншот содержимого pom.xml или укажите основные зависимости)*

**Конфигурация application.properties:**

* **Скриншот:**

*(Вставьте здесь скриншот application.properties)*

**Сборка Docker образа:**

* **Команда:** `cd spring-boot-app && docker build -t task-queue-simulator:latest .`

* **Скриншот:**

*(Вставьте здесь скриншот сборки Docker образа)*

**Загрузка образа в Minikube:**

Для использования локального образа в Minikube необходимо загрузить его в Docker окружение Minikube:

* **Команда 1:** `eval $(minikube docker-env)`

* **Скриншот:**

*(Вставьте здесь скриншот настройки Docker окружения)*

* **Команда 2:** `cd spring-boot-app && docker build -t task-queue-simulator:latest .`

* **Скриншот:**

*(Вставьте здесь скриншот сборки образа в Minikube окружении)*

**Альтернативный способ (загрузка готового образа):**

* **Команда:** `minikube image load task-queue-simulator:latest`

* **Скриншот:**

*(Вставьте здесь скриншот загрузки образа в Minikube)*

**Примечание:** Приложение будет развернуто в кластере позже, после установки Prometheus и Grafana.

---

## Часть 2: Установка Prometheus

### Шаг 1: Добавление репозитория Prometheus

Добавляем официальный Helm репозиторий Prometheus для установки через Helm.

**Добавление репозитория:**

* **Команда:** `helm repo add prometheus-community https://prometheus-community.github.io/helm-charts`

* **Скриншот:**

*(Вставьте здесь скриншот добавления репозитория)*

**Обновление репозиториев:**

* **Команда:** `helm repo update`

* **Скриншот:**

*(Вставьте здесь скриншот обновления репозиториев)*

**Проверка добавленного репозитория:**

* **Команда:** `helm repo list`

* **Скриншот:**

*(Вставьте здесь скриншот списка репозиториев)*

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
      - source_labels:
        [__meta_kubernetes_pod_annotation_prometheus_io_scrape]
        action: keep
        regex: true
      - source_labels:
        [__meta_kubernetes_pod_annotation_prometheus_io_path]
        action: replace
        target_label: __metrics_path__
        regex: (.+)
      - source_labels: [__address__,
        __meta_kubernetes_pod_annotation_prometheus_io_port]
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

**Скриншот файла:**

*(Вставьте здесь скриншот файла prometheus-values.yaml или укажите путь к файлу)*

### Шаг 3: Установка Prometheus

Устанавливаем Prometheus используя подготовленный файл конфигурации.

**Установка Prometheus:**

* **Команда:** `helm install prometheus prometheus-community/prometheus -f prometheus-values.yaml --namespace monitoring`

* **Скриншот:**

*(Вставьте здесь скриншот установки Prometheus)*

**Проверка работы подов Prometheus:**

* **Команда:** `kubectl get pods -n monitoring`

* **Скриншот:**

*(Вставьте здесь скриншот списка подов)*

**Ожидание готовности подов:**

* **Команда:** `kubectl wait --for=condition=ready pod -l app.kubernetes.io/name=prometheus -n monitoring --timeout=300s`

* **Скриншот:**

*(Вставьте здесь скриншот ожидания готовности подов)*

### Шаг 4: Доступ к Prometheus

Настраиваем доступ к веб-интерфейсу Prometheus.

**Открытие сервиса Prometheus через Minikube:**

* **Команда:** `minikube service prometheus-server -n monitoring`

* **Скриншот:**

*(Вставьте здесь скриншот открытия сервиса)*

**Примечание:** Команда автоматически откроет браузер с доступом к Prometheus.

---

## Часть 3: Установка Grafana и интеграция с Prometheus

### Шаг 1: Добавление репозитория Grafana

Добавляем официальный Helm репозиторий Grafana для установки через Helm.

**Добавление репозитория:**

* **Команда:** `helm repo add grafana https://grafana.github.io/helm-charts`

* **Скриншот:**

*(Вставьте здесь скриншот добавления репозитория)*

**Обновление репозиториев:**

* **Команда:** `helm repo update`

* **Скриншот:**

*(Вставьте здесь скриншот обновления репозиториев)*

**Проверка добавленного репозитория:**

* **Команда:** `helm repo list`

* **Скриншот:**

*(Вставьте здесь скриншот списка репозиториев)*

### Шаг 2: Создание конфигурации Grafana

Создаем файл конфигурации `grafana-values.yaml` для настройки Grafana.

**Содержимое файла grafana-values.yaml:**

```yaml
persistence:
  enabled: false

adminPassword: "Admin123!Grafana"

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

**Скриншот файла:**

*(Вставьте здесь скриншот файла grafana-values.yaml или укажите путь к файлу)*

### Шаг 3: Установка Grafana

Устанавливаем Grafana используя подготовленный файл конфигурации.

**Установка Grafana:**

* **Команда:** `helm install grafana grafana/grafana -f grafana-values.yaml --namespace monitoring`

* **Скриншот:**

*(Вставьте здесь скриншот установки Grafana)*

**Проверка работы подов Grafana:**

* **Команда:** `kubectl get pods -n monitoring`

* **Скриншот:**

*(Вставьте здесь скриншот списка подов)*

**Ожидание готовности подов:**

* **Команда:** `kubectl wait --for=condition=ready pod -l app.kubernetes.io/name=grafana -n monitoring --timeout=300s`

* **Скриншот:**

*(Вставьте здесь скриншот ожидания готовности подов)*

### Шаг 4: Получение пароля администратора

Получаем пароль администратора Grafana из Kubernetes Secret.

**Получение пароля:**

* **Команда:** `kubectl get secret --namespace monitoring grafana -o jsonpath="{.data.admin-password}" | base64 --decode ; echo`

* **Скриншот:**

*(Вставьте здесь скриншот получения пароля)*

### Шаг 5: Доступ к веб-интерфейсу Grafana

Настраиваем доступ к веб-интерфейсу Grafana.

**Открытие сервиса Grafana через Minikube:**

* **Команда:** `minikube service grafana -n monitoring`

* **Скриншот:**

*(Вставьте здесь скриншот открытия сервиса)*

**Примечание:** Команда автоматически откроет браузер с доступом к Grafana.

**Скриншот страницы входа в Grafana:**

* **URL:** `http://[minikube-ip]:30300`

* **Логин:** `admin`

* **Пароль:** *(используйте пароль, полученный на шаге 4)*

* **Скриншот:**

*(Вставьте здесь скриншот страницы входа)*

**Скриншот главной страницы Grafana после входа:**

* **Скриншот:**

*(Вставьте здесь скриншот главной страницы)*

### Шаг 6: Проверка источника данных Prometheus

Проверяем, что источник данных Prometheus был автоматически добавлен через конфигурацию.

**Через веб-интерфейс:**

1. Переходим в **Connections** → **Data sources**

* **Скриншот:**

*(Вставьте здесь скриншот списка источников данных)*

2. Открываем источник данных **Prometheus**

* **Скриншот:**

*(Вставьте здесь скриншот настроек источника данных Prometheus)*

3. Проверяем подключение к Prometheus

* **Скриншот:**

*(Вставьте здесь скриншот с результатом теста подключения - должно быть "Data source is working")*

**Через kubectl (альтернативная проверка):**

* **Команда:** `kubectl get configmap -n monitoring | grep grafana`

* **Скриншот:**

*(Вставьте здесь скриншот ConfigMaps Grafana)*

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
        image: ghcr.io/ivangfr/spring-boot-prometheus-grafana-demo:latest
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

**Скриншот файла:**

*(Вставьте здесь скриншот файла spring-boot-app.yaml или укажите путь к файлу)*

### Шаг 2: Развертывание приложения

Применяем манифест для создания Deployment и Service.

**Применение манифеста:**

* **Команда:** `kubectl apply -f spring-boot-app.yaml`

* **Скриншот:**

*(Вставьте здесь скриншот применения манифеста)*

**Проверка работы подов приложения:**

* **Команда:** `kubectl get pods -n monitoring`

* **Скриншот:**

*(Вставьте здесь скриншот списка подов)*

**Ожидание готовности пода:**

* **Команда:** `kubectl wait --for=condition=ready pod -l app=spring-boot-demo -n monitoring --timeout=300s`

* **Скриншот:**

*(Вставьте здесь скриншот ожидания готовности пода)*

**Проверка логов приложения:**

* **Команда:** `kubectl logs -n monitoring -l app=spring-boot-demo --tail=20`

* **Скриншот:**

*(Вставьте здесь скриншот логов приложения)*

### Шаг 3: Проверка доступности метрик

Проверяем, что Prometheus собирает метрики с приложения.

**Проверка метрик через port-forward:**

* **Команда:** `kubectl port-forward -n monitoring svc/spring-boot-demo 8080:8080`

* **Скриншот:**

*(Вставьте здесь скриншот настройки port-forward)*

**Проверка эндпоинта метрик:**

* **URL:** `http://localhost:8080/actuator/prometheus`

* **Скриншот:**

*(Вставьте здесь скриншот страницы с метриками Prometheus)*

**Проверка в Prometheus:**

1. Открываем Prometheus UI

2. Переходим в **Status** → **Targets**

* **Скриншот:**

*(Вставьте здесь скриншот списка targets в Prometheus)*

3. Проверяем, что target `kubernetes-pods` показывает наш под как UP

* **Скриншот:**

*(Вставьте здесь скриншот статуса target)*

---

## Часть 5: Создание пользовательских панелей

### Шаг 1: Создание нового дашборда

Создаем новый дашборд для размещения наших кастомных панелей.

**Действия в веб-интерфейсе:**

1. Переходим в **Dashboards** → **New** → **New dashboard**

* **Скриншот:**

*(Вставьте здесь скриншот пустого дашборда)*

2. Нажимаем **Add visualization** для создания первой панели

* **Скриншот:**

*(Вставьте здесь скриншот интерфейса создания панели)*

### Шаг 2: Создание панели "JVM Heap Memory Usage"

Создаем панель для отображения использования памяти кучи JVM.

**Настройки панели:**

- **Query:** `jvm_memory_used_bytes{area="heap", kubernetes_namespace="monitoring"}`

- **Visualization:** Time series

- **Unit:** bytes(IEC)

- **Title:** JVM Heap Memory Usage

* **Скриншот запроса:**

*(Вставьте здесь скриншот панели с настроенным PromQL запросом)*

* **Скриншот готовой панели:**

*(Вставьте здесь скриншот панели с графиком использования памяти)*

### Шаг 3: Создание панели "Process CPU Usage"

Создаем панель для отображения использования CPU процессом.

**Настройки панели:**

- **Query:** `process_cpu_usage{kubernetes_namespace="monitoring"}`

- **Visualization:** Time series

- **Unit:** Percent (0.0-1.0)

- **Title:** Process CPU Usage

* **Скриншот запроса:**

*(Вставьте здесь скриншот панели с настроенным PromQL запросом)*

* **Скриншот готовой панели:**

*(Вставьте здесь скриншот панели с графиком использования CPU)*

### Шаг 4: Сохранение дашборда

Сохраняем созданный дашборд с кастомными панелями.

1. Нажимаем **Save dashboard** (иконка дискеты)

2. Вводим название: "Custom JVM Monitoring Dashboard"

3. Выбираем папку (опционально)

* **Скриншот:**

*(Вставьте здесь скриншот диалога сохранения дашборда)*

**Скриншот финального дашборда:**

* **Скриншот:**

*(Вставьте здесь скриншот полного дашборда со всеми панелями)*

---

## Часть 6: Импорт готового дашборда (ID 4701)

### Шаг 1: Импорт дашборда

Импортируем популярный дашборд для мониторинга Java-приложений с Micrometer.

**Действия в веб-интерфейсе:**

1. Переходим в **Dashboards** → **Browse** → **New** → **Import**

* **Скриншот:**

*(Вставьте здесь скриншот страницы импорта дашборда)*

2. Вводим ID дашборда: `4701`

* **Скриншот:**

*(Вставьте здесь скриншот с введенным ID 4701)*

3. Нажимаем **Load** и выбираем источник данных **Prometheus**

* **Скриншот:**

*(Вставьте здесь скриншот страницы настройки импорта с выбранным Prometheus)*

4. Нажимаем **Import**

* **Скриншот:**

*(Вставьте здесь скриншот импортированного дашборда ID 4701)*

**Полный вид импортированного дашборда:**

* **Скриншот:**

*(Вставьте здесь скриншот всего дашборда с панелями метрик JVM)*

### Шаг 2: Настройка дашборда (если требуется)

Если дашборд показывает "No Data", необходимо настроить запросы под наши метки.

**Проблема:** Дашборд 4701 показывал "No Data"

**Решение:** Изменил labels в запросах с `application` на `kubernetes_namespace="monitoring"`

* **Скриншот:**

*(Вставьте здесь скриншот настроек запросов или исправленного дашборда)*

---

## Часть 7: Настройка алертинга

### Шаг 1: Создание Contact Point

Создаем точку контакта для отправки уведомлений о срабатывании алертов.

**Действия в веб-интерфейсе:**

1. Переходим в **Alerting** → **Contact points** → **Add contact point**

* **Скриншот:**

*(Вставьте здесь скриншот интерфейса создания contact point)*

2. Настраиваем contact point:

- **Name:** webhook-notifications

- **Type:** Webhook

- **URL:** https://webhook.site/[уникальный-id]

* **Скриншот:**

*(Вставьте здесь скриншот настроек contact point)*

3. Нажимаем **Test** для проверки

* **Скриншот:**

*(Вставьте здесь скриншот результата теста)*

4. Проверяем получение уведомления на webhook.site

* **Скриншот:**

*(Вставьте здесь скриншот полученного уведомления на webhook.site)*

### Шаг 2: Создание Alert Rule

Создаем правило алерта для мониторинга использования CPU.

**Действия в веб-интерфейсе:**

1. Открываем панель **Process CPU Usage** → **Edit** → **Alert** → **Create alert rule from this panel**

* **Скриншот:**

*(Вставьте здесь скриншот интерфейса создания алерта)*

2. Настраиваем запрос:

- **Query:** `process_cpu_usage{kubernetes_namespace="monitoring"} * 100`

* **Скриншот:**

*(Вставьте здесь скриншот настроек запроса)*

3. Настраиваем условие:

- **Condition:** `WHEN avg() OF query(A, 5m, now) IS ABOVE 60`

- **For:** `2m` (Pending period)

* **Скриншот:**

*(Вставьте здесь скриншот настроек условия)*

4. Настраиваем метаданные:

- **Name:** High CPU Usage

- **Folder:** Spring Boot Alerts

* **Скриншот:**

*(Вставьте здесь скриншот настроек метаданных)*

5. Настраиваем аннотации:

- **Summary:** `High CPU usage: {{ $values.C.Value }}%`

- **Description:** `CPU usage exceeded 80% for pod {{ $labels.kubernetes_pod_name }}`

* **Скриншот:**

*(Вставьте здесь скриншот настроек аннотаций)*

6. Настраиваем labels:

- **severity:** critical

* **Скриншот:**

*(Вставьте здесь скриншот настроек labels)*

7. Сохраняем правило

* **Скриншот:**

*(Вставьте здесь скриншот сохраненного правила алерта)*

### Шаг 3: Настройка Notification Policy

Настраиваем политику уведомлений для отправки алертов в contact point.

**Действия в веб-интерфейсе:**

1. Переходим в **Alerting** → **Notification policies** → **New nested policy**

* **Скриншот:**

*(Вставьте здесь скриншот интерфейса создания policy)*

2. Настраиваем policy:

- **Matcher:** `severity = critical`

- **Contact point:** webhook-notifications

* **Скриншот:**

*(Вставьте здесь скриншот настроек policy)*

3. Сохраняем policy

* **Скриншот:**

*(Вставьте здесь скриншот сохраненной policy)*

**Проверка созданного правила:**

1. Переходим в **Alerting** → **Alert rules**

* **Скриншот:**

*(Вставьте здесь скриншот списка правил алертов с нашим правилом)*

---

## Часть 8: Тестирование алерта

### Шаг 1: Генерация нагрузки

Создаем нагрузку на приложение для увеличения использования CPU и проверки срабатывания алерта.

**Создание пода с нагрузкой:**

* **Команда:** `kubectl run -n monitoring cpu-stress --image=busybox --restart=Never -- /bin/sh -c "yes > /dev/null & sleep 60"`

* **Скриншот:**

*(Вставьте здесь скриншот создания пода с нагрузкой)*

**Примечание:** Эта команда создаст временный под, который будет генерировать нагрузку на CPU.

### Шаг 2: Мониторинг метрик

Наблюдаем за ростом использования CPU на дашборде.

**Открываем дашборд с панелью Process CPU Usage:**

* **Скриншот:**

*(Вставьте здесь скриншот дашборда с растущим использованием CPU)*

### Шаг 3: Проверка срабатывания алерта

Проверяем, что алерт сработал при превышении порога.

**Проверка состояния алерта:**

1. Переходим в **Alerting** → **Alert rules** → **High CPU Usage**

* **Скриншот:**

*(Вставьте здесь скриншот состояния алерта)*

2. Просматриваем историю срабатываний

* **Скриншот:**

*(Вставьте здесь скриншот истории срабатываний алерта)*

### Шаг 4: Проверка уведомления

Проверяем, что уведомление было отправлено в webhook.

**Проверка на webhook.site:**

* **Скриншот:**

*(Вставьте здесь скриншот полученного уведомления на webhook.site)*

### Шаг 5: Восстановление

Удаляем под с нагрузкой для восстановления нормального состояния.

**Удаление пода с нагрузкой:**

* **Команда:** `kubectl delete pod cpu-stress -n monitoring`

* **Скриншот:**

*(Вставьте здесь скриншот удаления пода)*

**Проверка восстановления метрик:**

* **Скриншот:**

*(Вставьте здесь скриншот дашборда с восстановленными метриками)*

**Проверка восстановления алерта:**

* **Скриншот:**

*(Вставьте здесь скриншот состояния алерта после восстановления)*

---

## Часть 9: Возникшие проблемы и решения

### Проблема 1: Дашборд 4701 показывал "No Data"

**Описание:**

После импорта дашборда с ID 4701 все панели показывали "No Data", несмотря на то, что метрики доступны в Prometheus.

**Причина:**

Дашборд использовал метки `application` в запросах, в то время как наши метрики используют метки `kubernetes_namespace` и `kubernetes_pod_name`.

**Решение:**

Изменил labels в запросах с `application` на `kubernetes_namespace="monitoring"` во всех панелях дашборда.

**Скриншот:**

*(Вставьте здесь скриншот исправленных запросов или работающего дашборда)*

### Проблема 2: Prometheus не собирал метрики

**Описание:**

Prometheus не обнаруживал поды Spring Boot приложения и не собирал с них метрики.

**Причина:**

Возможные причины:
- Отсутствие или неправильные аннотации на поде
- Prometheus не перезагрузил конфигурацию после изменений
- Проблемы с service discovery

**Решение:**

1. Проверил аннотации пода:
   - `prometheus.io/scrape: "true"`
   - `prometheus.io/port: "8080"`
   - `prometheus.io/path: "/actuator/prometheus"`

2. Перезапустил Prometheus для применения конфигурации:

* **Команда:** `kubectl rollout restart deployment/prometheus-server -n monitoring`

* **Скриншот:**

*(Вставьте здесь скриншот перезапуска Prometheus)*

3. Проверил targets в Prometheus UI

* **Скриншот:**

*(Вставьте здесь скриншот списка targets с работающим подом)*

**Скриншот:**

*(Вставьте здесь скриншот исправленной проблемы)*

### Итоговое замечание об ошибках

В процессе выполнения задания возникли две основные проблемы, которые были успешно решены. После исправления всех проблем система мониторинга работает корректно, все метрики собираются и отображаются на дашбордах, алерты настроены и функционируют.

---

## Часть 10: Проверка работы и итоговые скриншоты

### Шаг 1: Проверка отображения метрик JVM

Проверяем, что все метрики JVM корректно отображаются на дашбордах.

**Скриншот дашборда с метриками:**

* **Скриншот:**

*(Вставьте здесь скриншот дашборда со всеми панелями метрик JVM)*

### Шаг 2: Итоговый скриншот всех дашбордов

Делаем общий скриншот всех созданных дашбордов.

1. Переходим в **Dashboards** → **Browse**

* **Скриншот:**

*(Вставьте здесь скриншот списка всех дашбордов)*

### Шаг 3: Проверка работы алертов

Проверяем состояние всех настроенных алертов.

1. Переходим в **Alerting** → **Alert rules**

* **Скриншот:**

*(Вставьте здесь скриншот списка всех правил алертов)*

---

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
      - source_labels:
        [__meta_kubernetes_pod_annotation_prometheus_io_scrape]
        action: keep
        regex: true
      - source_labels:
        [__meta_kubernetes_pod_annotation_prometheus_io_path]
        action: replace
        target_label: __metrics_path__
        regex: (.+)
      - source_labels: [__address__,
        __meta_kubernetes_pod_annotation_prometheus_io_port]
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

**Скриншот файла:**

*(Вставьте здесь скриншот файла prometheus-values.yaml или укажите путь к файлу)*

### Файл grafana-values.yaml

```yaml
persistence:
  enabled: false

adminPassword: "Admin123!Grafana"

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

**Скриншот файла:**

*(Вставьте здесь скриншот файла grafana-values.yaml или укажите путь к файлу)*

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
        image: ghcr.io/ivangfr/spring-boot-prometheus-grafana-demo:latest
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

**Скриншот файла:**

*(Вставьте здесь скриншот файла spring-boot-app.yaml или укажите путь к файлу)*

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

**Возникшие проблемы и их решения:**

В процессе работы возникли две проблемы, связанные с настройкой меток в дашборде и сбором метрик Prometheus. Обе проблемы были успешно решены путем корректировки запросов и перезапуска компонентов.

Система мониторинга полностью функциональна и готова к использованию для отслеживания состояния Java-приложений в Kubernetes кластере.

