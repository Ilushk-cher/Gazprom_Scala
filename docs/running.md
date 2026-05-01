# Запуск и сборка

## Docker Compose

Основной сценарий:

```bash
docker compose up --build api
```

Сервис API будет доступен на `http://localhost:8080`.

PostgreSQL запускается внутри compose-сети и не публикует порт `5432` на host-машину. Это сделано намеренно: если на ноутбуке уже установлен локальный PostgreSQL, compose не будет падать с `bind: address already in use`.

Остановить контейнеры:

```bash
docker compose down
```

Удалить volume с данными PostgreSQL:

```bash
docker compose down -v
```

## Scheduler

Scheduler вынесен в отдельный compose profile:

```bash
docker compose --profile scheduler up --build
```

Он использует ту же БД и периодически:

- генерирует записи в таблицы `waste_plastic`, `waste_glass`, `waste_paper`, `waste_other`;
- сохраняет срезы агрегированного веса в `waste_stats`.

## Локальный запуск без Docker

Нужен PostgreSQL с параметрами из `src/main/resources/application.conf`:

```hocon
jdbc:postgresql://localhost:5432/gazprom
user = gazprom
password = gazprom
```

Запустить API:

```bash
sbt run
```

Запустить scheduler:

```bash
sbt "run scheduler"
```

Запустить миграции отдельно:

```bash
sbt "run migrate"
```

## StackOverflow Downloader

Downloader не требует базы:

```bash
sbt "run download scala cats-effect zio"
```

Файлы сохраняются в:

```text
downloads/<tag>/page-<n>.json
```

Количество страниц, размер страницы, сортировка, задержка и parallelism задаются в `application.conf`.

## Сборка jar

```bash
sbt assembly
```

Jar будет создан здесь:

```text
target/scala-3.3.6/gazprom-scala-test.jar
```

Запуск jar:

```bash
java -jar target/scala-3.3.6/gazprom-scala-test.jar api
java -jar target/scala-3.3.6/gazprom-scala-test.jar scheduler
java -jar target/scala-3.3.6/gazprom-scala-test.jar download scala
```

## Конфигурация

Основной файл:

```text
src/main/resources/application.conf
```

Для Docker переопределяются переменные:

- `APP_DB_URL`
- `APP_DB_USER`
- `APP_DB_PASSWORD`

Режимы запуска:

- `api` или `server` - REST API.
- `scheduler` - scheduler записей в БД.
- `download <tags...>` - StackOverflow downloader.
- `migrate` - только миграции Flyway.
