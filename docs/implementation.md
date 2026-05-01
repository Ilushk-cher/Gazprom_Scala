# Реализация и архитектура

Проект сделан как одно Scala-приложение с несколькими режимами запуска. Точка входа - `gazpass.Main`.

## Модули

```text
gazpass.config       загрузка application.conf через pureconfig
gazpass.db           Hikari transactor и Flyway migrations
gazpass.passwords    REST API, модели, CSV codec, doobie repository
gazpass.downloader   StackOverflow Search API downloader
gazpass.scheduler    ADT отходов, генератор, scheduler, doobie repository
```

## Password API

Сущность `PasswordEntry` хранится в таблице `password_entries`.

Основные решения:

- удаление soft-delete через поле `deleted`;
- история изменений пишется в `password_history`;
- поиск поддерживает точное и частичное совпадение;
- CSV import/export реализован отдельным `CsvCodec`;
- статистика считает total, active, deleted, unique passwords, duplicated passwords и самые старые активные записи.

Слой доступа к данным:

- интерфейс `PasswordRepository`;
- production-реализация `DoobiePasswordRepository`;
- тестовая in-memory реализация для HTTP-level тестов.

## StackOverflow Downloader

`StackOverflowDownloader` принимает список тегов, убирает дубликаты и пустые значения, затем ограниченно-параллельно скачивает первые `N` страниц для каждого тега.

Конфигурируется:

- `pages`;
- `page-size`;
- `sort`;
- `order`;
- `output-path`;
- `max-parallel-tags`;
- `request-delay`.

Задержка между запросами оставлена намеренно, чтобы аккуратнее работать со StackExchange API и не словить rate-limit во время отладки.

## Scheduler

Типы отходов описаны enum:

```scala
enum WasteType:
  case Plastic, Glass, Paper, Other
```

Scheduler запускает два независимых процесса:

- генерация записей каждые `generation-interval`;
- сохранение агрегированных весов каждые `stats-interval`.

Таблицы:

- `waste_plastic`;
- `waste_glass`;
- `waste_paper`;
- `waste_other`;
- `waste_stats`.

Для тестирования один тик scheduler вынесен в методы `generateOnce` и `saveStatsOnce`, а production-режим по-прежнему использует бесконечный cats-effect loop.

## База данных

Миграция лежит в:

```text
src/main/resources/db/migration/V1__init.sql
```

Flyway запускается автоматически при старте `api` и `scheduler`, а также отдельно через режим `migrate`.

## Docker

`docker-compose.yml` поднимает:

- `postgres`;
- `api`;
- опционально `scheduler` через profile.

PostgreSQL не публикует `5432` наружу, потому что API обращается к нему внутри compose-сети по адресу `postgres:5432`.

`Dockerfile` собирает fat jar через `sbt assembly`, затем запускает его в runtime-образе `eclipse-temurin:21-jre`.
