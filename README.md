# Subscription Service

Сервис управления подписками и кэш-сервис для получения информации о подписках и счетах пользователя.

## Стек

* Java 17
* Spring Boot 4
* Spring Data JPA
* PostgreSQL
* RabbitMQ
* Redis
* Flyway
* Maven
* JUnit 5
* Mockito
* Docker / Docker Compose

## Архитектура

Проект реализован в виде одного приложения, разделённого на логические модули:

* `subscription` — управление подписками и выставление счетов
* `cache` — получение данных из Redis
* `configuration` — общие компоненты RabbitMQ, Outbox и событий

Взаимодействие между основной частью приложения и кэш-сервисом происходит через RabbitMQ.

События сначала сохраняются в PostgreSQL через **Transactional Outbox**, после чего отдельный процесс отправляет их в RabbitMQ.

```text
Subscription Service
        │
        ├── PostgreSQL
        │      ├── subscriptions
        │      ├── invoices
        │      └── outbox_messages
        │
        └── Transactional Outbox
                 │
                 ▼
              RabbitMQ
                 │
                 ▼
           Cache Listener
                 │
                 ▼
               Redis
                 │
                 ▼
             Cache API
```

## Subscription Service

Реализованы:

* активация подписки `BASIC` / `PRO`
* деактивация активной подписки
* ограничение: пользователь не может иметь несколько активных подписок
* дата активации не может быть в прошлом
* автоматическое ежемесячное выставление счетов
* первый счёт выставляется в дату активации
* последующие счета выставляются каждый месяц
* сохранение счетов в PostgreSQL
* публикация события о создании счёта через RabbitMQ

### Стоимость подписок

| Тип   | Стоимость |
| ----- | --------: |
| BASIC |       100 |
| PRO   |       200 |

## Billing

Для защиты от повторного создания счета используется проверка существования счета за конкретную дату.

Проверка выполняется одним запросом для всех активных подписок, чтобы избежать `N+1` запросов к PostgreSQL.

Дополнительно в PostgreSQL используется уникальный индекс:

```sql
CREATE UNIQUE INDEX idx_invoice_subscription_date
    ON invoices (subscription_id, billing_date);
```

Таким образом, даже при конкурентном запуске billing-задачи одна подписка не сможет получить два счета за одну дату.

Для сортировки счетов в Redis используется `createdAt` с точностью до миллисекунд.

## Transactional Outbox

Для надёжной отправки событий в RabbitMQ используется паттерн **Transactional Outbox**.

При создании подписки или счёта:

1. изменяется основная сущность;
2. создаётся запись в `outbox_messages`;
3. обе операции выполняются в одной транзакции PostgreSQL;
4. отдельный процесс отправляет `PENDING` события в RabbitMQ;
5. после успешной отправки сообщение помечается как обработанное.

Это позволяет не потерять событие, если RabbitMQ временно недоступен.

## Cache Service

Кэш-сервис получает события из RabbitMQ и актуализирует Redis.

Обрабатываются события:

* `subscription.activated`
* `subscription.deactivated`
* `invoice.created`

В Redis хранятся:

```text
user:active-subscription:{userId}
user:invoices:{userId}
invoice:{invoiceId}
```

Для счетов используется Redis `Sorted Set`.

В качестве `score` используется:

```event.createdAt().toEpochMilli()
```

Это позволяет получать счета в порядке создания — сначала самые новые.

Пагинация выполняется непосредственно в Redis через `ZSET`.

## Отказоустойчивость

### RabbitMQ

Для защиты от недоступности RabbitMQ используется Transactional Outbox.

Если RabbitMQ недоступен:

* событие остаётся в PostgreSQL со статусом `PENDING`;
* после восстановления RabbitMQ оно будет отправлено повторно.

### Обработка сообщений

При ошибке обработки сообщения RabbitMQ используется retry-механизм.

После исчерпания количества попыток сообщение отправляется в DLQ.

Например, если Redis временно недоступен:

```text
RabbitMQ
   │
   ▼
Cache Listener
   │
   ├── Redis доступен → сообщение успешно обработано
   │
   └── Redis недоступен
            │
            ▼
          Retry
            │
            ▼
           DLQ
```

После восстановления Redis сообщения из DLQ могут быть повторно обработаны вручную или отдельным процессом.

### Redis

Если Redis недоступен во время запроса к Cache API, сервис возвращает:

```text
503 Service Unavailable
```

Таким образом, недоступность Redis не приводит к возврату некорректного пустого результата.

## База данных

Основные таблицы:

```text
subscriptions
invoices
outbox_messages
```

### subscriptions

Хранит информацию об активных и деактивированных подписках.

Для гарантии единственной активной подписки используется частичный уникальный индекс:

```sql
CREATE UNIQUE INDEX idx_unique_active_user
    ON subscriptions (user_id)
    WHERE is_active = true;
```

Это дополнительно защищает от race condition при параллельной активации подписки.

### invoices

Хранит выставленные счета.

Для одной подписки не может существовать два счета с одинаковой датой выставления:

```sql
CREATE UNIQUE INDEX idx_invoice_subscription_date
    ON invoices (subscription_id, billing_date);
```

### outbox_messages

Хранит события, которые должны быть отправлены в RabbitMQ.

Основные статусы:

```text
PENDING
PROCESSED
```

## Принятые допущения

* Пользователь может иметь только одну активную подписку одновременно.
* При активации подписка сразу считается активной.
* После деактивации пользователь может снова активировать подписку.
* Тип подписки при деактивации должен совпадать с типом текущей активной подписки.
* Первый счёт создаётся в дату активации.
* Последующие счета создаются ежемесячно в соответствующую дату.
* Для месяцев, в которых исходного дня нет, используется стандартная логика работы с календарными датами.
* Redis является кэшем, а не основным хранилищем данных.
* При недоступности Redis Cache API возвращает `503 Service Unavailable`.

## Запуск

### 1. Запустить инфраструктуру

```bash
docker compose up -d
```

Проверить состояние контейнеров:

```bash
docker compose ps
```

### 2. Запустить приложение

Linux / macOS:

```bash
./mvnw spring-boot:run
```

Windows:

```bash
mvnw.cmd spring-boot:run
```

Или собрать проект:

```bash
./mvnw clean package
```

## API

### Активация подписки

```http
POST /api/subscriptions/activate
Content-Type: application/json
```

Request:

```json
{
  "userId": "550e8400-e29b-41d4-a716-446655440000",
  "type": "PRO",
  "activationDate": "2026-04-28"
}
```

### Деактивация подписки

```http
POST /api/subscriptions/deactivate
Content-Type: application/json
```

Request:

```json
{
  "userId": "550e8400-e29b-41d4-a716-446655440000",
  "type": "PRO"
}
```

### Получение информации о пользователе

```http
GET /api/cache/users/{userId}?page=0&size=10
```

Пример:

```http
GET /api/cache/users/550e8400-e29b-41d4-a716-446655440000?page=0&size=10
```

Response:

```json
{
  "userId": "550e8400-e29b-41d4-a716-446655440000",
  "activeSubscriptions": [
    {
      "subscriptionType": "PRO",
      "activationDate": "2026-04-28"
    }
  ],
  "invoices": [
    {
      "invoiceId": "7c1e5f0d-8b6e-4b5d-a7d1-123456789abc",
      "billingDate": "2026-04-28",
      "amount": 200,
      "subscriptionType": "PRO",
      "activationDate": "2026-04-28"
    }
  ],
  "page": 0,
  "size": 10
}
```

## Тестирование

Для unit-тестов используются:

* JUnit 5
* Mockito
* AssertJ

Покрыты основные сценарии:

* успешная активация подписки;
* запрет активации при наличии активной подписки;
* запрет даты активации в прошлом;
* успешная деактивация;
* ошибка при отсутствии активной подписки;
* ошибка при несовпадении типа подписки;
* создание события в Outbox;
* создание первого счёта;
* создание последующих счетов;
* защита от повторного создания счёта за ту же дату;
* обработка нескольких подписок при billing;
* создание событий для Cache Service.

Запуск тестов:

```bash
./mvnw test
```

Windows:

```bash
mvnw.cmd test
```

## Структура проекта

```text
src
└── main
    └── java
        └── com.example.service
            ├── cache
            │   ├── controller
            │   ├── dto
            │   ├── listener
            │   └── service
            │
            ├── configuration
            │   ├── event
            │   ├── outbox
            │   └── rabbit
            │
            └── subscription
                ├── controller
                ├── dto
                ├── entity
                ├── repository
                └── service
```

## Основные принципы

В проекте используются:

* REST API
* Spring Data JPA
* Transactional Outbox
* RabbitMQ
* Redis
* Redis Sorted Set для пагинации счетов
* PostgreSQL constraints для защиты целостности данных
* retry + DLQ для обработки ошибок RabbitMQ
* транзакции Spring
* unit-тестирование сервисного слоя
