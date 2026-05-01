# Gazprom Scala Test

Тестовое задание на позицию Scala-разработчика: REST-сервис хранения паролей, StackOverflow downloader и scheduler записей в PostgreSQL.

## Быстрый старт

```bash
docker compose up --build api
```

После запуска:

- Swagger UI: http://localhost:8080/docs
- OpenAPI YAML: http://localhost:8080/openapi.yaml
- Healthcheck: http://localhost:8080/health

Проверка проекта:

```bash
sbt test assembly
```

## Документация

- [Как запустить и собрать](docs/running.md)
- [Реализация и архитектура](docs/implementation.md)
- [REST API и примеры запросов](docs/api.md)
- [Тестовое покрытие](docs/testing.md)

## Коротко о стеке

Scala 3, cats-effect, http4s, doobie, circe, pureconfig, Flyway, PostgreSQL, Docker Compose.
