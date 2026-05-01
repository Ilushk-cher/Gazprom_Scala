# REST API

Swagger UI доступен после запуска:

```text
http://localhost:8080/docs
```

OpenAPI YAML:

```text
http://localhost:8080/openapi.yaml
```

## Healthcheck

```bash
curl http://localhost:8080/health
```

Ответ:

```text
ok
```

## Создать запись

```bash
curl -X POST http://localhost:8080/passwords \
  -H 'Content-Type: application/json' \
  -d '{"name":"ГосУслуги","password":"Russkie_Vpered_66","comment":null}'
```

Ответ: `201 Created` и созданная запись.

## Получить запись

```bash
curl http://localhost:8080/passwords/<id>
```

Ответы:

- `200 OK`;
- `404 Not Found`.

## Найти записи

Частичное совпадение:

```bash
curl 'http://localhost:8080/passwords?query=gos&partial=true'
```

Точное совпадение:

```bash
curl 'http://localhost:8080/passwords?query=Russkie_Vpered_66&partial=false'
```

Показать soft-deleted записи:

```bash
curl 'http://localhost:8080/passwords?includeDeleted=true'
```

Поля поиска:

- `name`;
- `password`;
- `comment`.

## Обновить запись

```bash
curl -X PUT http://localhost:8080/passwords/<id> \
  -H 'Content-Type: application/json' \
  -d '{"name":"ГосУслуги main","password":"new-secret","comment":"updated"}'
```

Все поля в update optional.

## Удалить запись

```bash
curl -X DELETE http://localhost:8080/passwords/<id>
```

Удаление мягкое: запись получает `deleted`, но остается в базе.

## История изменений

```bash
curl http://localhost:8080/passwords/<id>/history
```

История содержит операции:

- `created`;
- `updated`;
- `deleted`.

## Статистика

```bash
curl http://localhost:8080/passwords/stats
```

Возвращает:

- `total`;
- `active`;
- `deleted`;
- `uniquePasswords`;
- `duplicatedPasswords`;
- `oldest`.

## CSV import

```bash
curl -X POST http://localhost:8080/passwords/import \
  -H 'Content-Type: text/csv' \
  --data-binary $'name,password,comment\nMail,secret,personal\nBank,pin,'
```

Поддерживаемый формат:

```csv
name,password,comment
Mail,secret,personal
Bank,pin,
```

Заголовок необязателен. CSV codec поддерживает quoted fields.

## CSV export

```bash
curl http://localhost:8080/passwords/export
```

Экспортирует:

```csv
id,name,password,comment,created,updated,deleted
```
