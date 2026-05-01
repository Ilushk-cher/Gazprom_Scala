# Тестовое покрытие

Запуск:

```bash
sbt test
```

Полная проверка с fat jar:

```bash
sbt test assembly
```

## Пирамида тестов

### Unit

`CsvCodecSuite`

- импорт CSV с заголовком;
- quoted values;
- escaped quotes;
- ошибка на пустом password.

`PasswordRoutesSuite`

- JSON encode/decode payload-ов.

`WasteSchedulerSuite`

- генерация валидных `WasteRecord`;
- проверка ADT `WasteType` через распределение записей по всем типам отходов.

### Component / HTTP-level

`PasswordRoutesSuite` поднимает `HttpApp` напрямую, без реального сокета и без PostgreSQL. Вместо БД используется `InMemoryPasswordRepository`.

Покрыто:

- `POST /passwords`;
- `GET /passwords/{id}`;
- `PUT /passwords/{id}`;
- `DELETE /passwords/{id}`;
- `GET /passwords`;
- точный поиск;
- частичный поиск;
- `POST /passwords/import`;
- `GET /passwords/export`;
- `GET /passwords/stats`;
- `GET /passwords/{id}/history`;
- `GET /openapi.yaml`;
- validation error;
- not found для некорректного UUID path.

### IO / Boundary

`StackOverflowDownloaderSuite`

- использует fake `http4s.Client`;
- проверяет параметры outgoing URI;
- проверяет deduplicate тегов;
- проверяет игнор пустого тега;
- проверяет запись JSON файлов в temp directory.

`WasteSchedulerSuite`

- использует fake `WasteRepository`;
- проверяет один тик генерации;
- проверяет один тик сохранения статистики.

## Почему без PostgreSQL в тестах

Основной набор тестов быстрый и не требует Docker. Контракт с PostgreSQL проверяется через:

- компиляцию doobie queries;
- Flyway migration при старте приложения;
- Docker Compose smoke-check вручную:

```bash
docker compose up --build api
curl http://localhost:8080/health
```
