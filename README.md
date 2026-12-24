# Aura CRM Backend

Бэкенд-сервис мини-CRM для мастерской металлических портретов на Kotlin и Spring Boot 3.

## Стек

- **Kotlin** `2.0.21` / **Java** `21` (Gradle Toolchain)
- **Spring Boot** `3.4.5` (Web, Data JPA, Validation, `RestClient`)
- **PostgreSQL** `16` + **Flyway** (`V1__init_schema.sql` + repeatable `R__bi_views.sql` с 5 BI-представлениями)
- **Detekt** `1.23.8` + `detekt-formatting` (`autoCorrect = true`)
- **Testcontainers** (`postgres:16-alpine`), `MockMvc`, `MockRestServiceServer`

## Модули

- `orders` — CRUD заказов, привязка/создание клиента, позиции, история статусов с пессимистичной блокировкой строки (`PESSIMISTIC_WRITE`), фильтрация и поиск (`ILIKE` + `#<id>`).
- `analytics` — сводка из 5 аналитических SQL-отчётов (`src/main/resources/db/analytics.sql`) через `JdbcTemplate`, согласованных с BI-представлениями `v_*` для Metabase.
- `ai-parser` — разбор сообщений клиентов через OpenAI-совместимый API (`RestClient`, таймаут 30 с), read-only снимок существующего заказа, защита от prompt-injection, нормализация полей и маскировка ключа `[REDACTED]`.
- `health` — `GET /api/health` (`SELECT 1`, возвращает `200`/`503`).
- `seed` — опциональный идемпотентный сидер (`AUTO_SEED=true`), заполняющий демо-базу (151 клиент и 200 заказов).

## Быстрый старт (Docker Compose)

```powershell
Copy-Item .env.example .env
# При необходимости укажите LLM_API_KEY в .env
docker compose up --build
```

Проверка готовности:

```powershell
curl http://localhost:8000/api/health
# {"status":"ok","db":"connected"}
```

Остановка с удалением данных:

```powershell
docker compose down -v
```

## Локальная разработка и проверки

```powershell
# Запуск приложения (PostgreSQL должен быть доступен)
.\gradlew.bat bootRun

# Статический анализ и тесты (Testcontainers требует запущенный Docker)
.\gradlew.bat detekt test
```

## Переменные окружения

| Переменная | По умолчанию | Описание |
|---|---|---|
| `PORT` | `8000` | Порт HTTP-сервера |
| `DB_PORT` | `5432` | Внешний порт PostgreSQL в `docker-compose.yml` |
| `DATABASE_URL` | `postgresql://crm:crm@localhost:5432/crm` | URI PostgreSQL (парсится нативно в JDBC) |
| `CORS_ORIGINS` | `http://localhost:3000,http://localhost:5173` | Разрешённые origin через запятую |
| `AUTO_SEED` | `true` | Идемпотентное заполнение демо-данными при старте |
| `DB_POOL_MIN_SIZE` | `1` | Минимальный размер пула HikariCP |
| `DB_POOL_MAX_SIZE` | `10` | Максимальный размер пула HikariCP |
| `LLM_BASE_URL` | `https://api.groq.com/openai/v1` | Base URL OpenAI-совместимого API |
| `LLM_API_KEY` | *(пусто)* | API-ключ LLM (без него `/api/ai/parse` вернёт `503`) |
| `LLM_MODEL` | `openai/gpt-oss-120b` | Идентификатор модели |

## Основные эндпоинты

| Метод | Путь | Назначение |
|---|---|---|
| `GET` | `/api/health` | Проверка БД (`200` / `503`) |
| `GET` | `/api/orders` | Список заказов (фильтры `status`, `channel`, `search`) |
| `POST` | `/api/orders` | Создание заказа (`201`) |
| `GET` | `/api/orders/{order_id}` | Карточка заказа с клиентом, позициями и историей |
| `PATCH` | `/api/orders/{order_id}/status` | Смена статуса заказа с записью в историю |
| `GET` | `/api/analytics/summary` | Сводка по 5 аналитическим отчётам |
| `POST` | `/api/ai/parse` | Разбор текстового сообщения клиента через LLM |
