package gazpass.passwords

import cats.effect.IO
import cats.syntax.all.*
import io.circe.syntax.*
import org.http4s.*
import org.http4s.circe.*
import org.http4s.dsl.io.*
import org.http4s.headers.`Content-Type`

import java.util.UUID
import scala.util.Try

import PasswordJson.given

final class PasswordRoutes(repo: PasswordRepository):
  given EntityDecoder[IO, CreatePasswordRequest] = jsonOf
  given EntityDecoder[IO, UpdatePasswordRequest] = jsonOf

  private object QueryParam extends OptionalQueryParamDecoderMatcher[String]("query")
  private object PartialParam extends OptionalQueryParamDecoderMatcher[Boolean]("partial")
  private object IncludeDeletedParam extends OptionalQueryParamDecoderMatcher[Boolean]("includeDeleted")

  val routes: HttpRoutes[IO] = HttpRoutes.of[IO] {
    case GET -> Root / "health" =>
      Ok("ok")

    case GET -> Root / "openapi.yaml" =>
      Ok(OpenApiSpec.yaml, `Content-Type`(MediaType.text.yaml))

    case GET -> Root / "docs" =>
      Ok(OpenApiSpec.swaggerHtml, `Content-Type`(MediaType.text.html))

    case GET -> Root / "passwords" / "export" :? IncludeDeletedParam(includeDeleted) =>
      repo.search(None, partial = true, includeDeleted.getOrElse(false)).flatMap { entries =>
        Ok(CsvCodec.exportEntries(entries), `Content-Type`(MediaType.text.csv))
      }

    case req @ POST -> Root / "passwords" / "import" =>
      req.as[String].flatMap { body =>
        CsvCodec.parseImport(body) match
          case Left(error) => BadRequest(error)
          case Right(records) =>
            records
              .traverse(repo.create)
              .map(created => ImportResult(created.size, 0, Nil))
              .flatMap(result => Created(result.asJson))
      }

    case GET -> Root / "passwords" :? QueryParam(query) +& PartialParam(partial) +& IncludeDeletedParam(includeDeleted) =>
      repo
        .search(query, partial.getOrElse(true), includeDeleted.getOrElse(false))
        .flatMap(entries => Ok(entries.asJson))

    case req @ POST -> Root / "passwords" =>
      req.as[CreatePasswordRequest].flatMap { body =>
        if body.name.trim.isEmpty || body.password.trim.isEmpty then
          BadRequest("name and password must be non-empty")
        else repo.create(body).flatMap(entry => Created(entry.asJson))
      }

    case GET -> Root / "passwords" / "stats" =>
      repo.stats.flatMap(stats => Ok(stats.asJson))

    case GET -> Root / "passwords" / UUIDVar(id) / "history" =>
      repo.history(id).flatMap(history => Ok(history.asJson))

    case GET -> Root / "passwords" / UUIDVar(id) =>
      repo.get(id).flatMap {
        case Some(entry) => Ok(entry.asJson)
        case None => NotFound()
      }

    case req @ PUT -> Root / "passwords" / UUIDVar(id) =>
      req.as[UpdatePasswordRequest].flatMap { body =>
        repo.update(id, body).flatMap {
          case Some(entry) => Ok(entry.asJson)
          case None => NotFound()
        }
      }

    case DELETE -> Root / "passwords" / UUIDVar(id) =>
      repo.delete(id).flatMap {
        case true => NoContent()
        case false => NotFound()
      }
  }

object UUIDVar:
  def unapply(value: String): Option[UUID] =
    Try(UUID.fromString(value)).toOption

object OpenApiSpec:
  val swaggerHtml: String =
    """<!doctype html>
      |<html>
      |<head>
      |  <meta charset="utf-8"/>
      |  <title>Gazprom Scala Test API</title>
      |  <link rel="stylesheet" href="https://unpkg.com/swagger-ui-dist@5/swagger-ui.css"/>
      |</head>
      |<body>
      |  <div id="swagger-ui"></div>
      |  <script src="https://unpkg.com/swagger-ui-dist@5/swagger-ui-bundle.js"></script>
      |  <script>SwaggerUIBundle({ url: '/openapi.yaml', dom_id: '#swagger-ui' });</script>
      |</body>
      |</html>
      |""".stripMargin

  val yaml: String =
    """openapi: 3.0.3
      |info:
      |  title: Gazprom Scala Test API
      |  version: 1.0.0
      |paths:
      |  /health:
      |    get:
      |      responses:
      |        '200': { description: OK }
      |  /passwords:
      |    get:
      |      summary: Search password entries
      |      parameters:
      |        - in: query
      |          name: query
      |          schema: { type: string }
      |        - in: query
      |          name: partial
      |          schema: { type: boolean, default: true }
      |        - in: query
      |          name: includeDeleted
      |          schema: { type: boolean, default: false }
      |      responses:
      |        '200': { description: Entries }
      |    post:
      |      summary: Create password entry
      |      requestBody:
      |        required: true
      |        content:
      |          application/json:
      |            schema:
      |              $ref: '#/components/schemas/CreatePasswordRequest'
      |      responses:
      |        '201': { description: Created }
      |  /passwords/{id}:
      |    get:
      |      parameters:
      |        - $ref: '#/components/parameters/Id'
      |      responses:
      |        '200': { description: Entry }
      |        '404': { description: Not found }
      |    put:
      |      parameters:
      |        - $ref: '#/components/parameters/Id'
      |      responses:
      |        '200': { description: Updated }
      |        '404': { description: Not found }
      |    delete:
      |      parameters:
      |        - $ref: '#/components/parameters/Id'
      |      responses:
      |        '204': { description: Deleted }
      |        '404': { description: Not found }
      |  /passwords/import:
      |    post:
      |      summary: Import CSV rows with name,password,comment
      |      responses:
      |        '201': { description: Imported }
      |  /passwords/export:
      |    get:
      |      summary: Export entries as CSV
      |      responses:
      |        '200': { description: CSV }
      |  /passwords/stats:
      |    get:
      |      summary: Password statistics
      |      responses:
      |        '200': { description: Stats }
      |  /passwords/{id}/history:
      |    get:
      |      parameters:
      |        - $ref: '#/components/parameters/Id'
      |      responses:
      |        '200': { description: History }
      |components:
      |  parameters:
      |    Id:
      |      in: path
      |      name: id
      |      required: true
      |      schema: { type: string, format: uuid }
      |  schemas:
      |    CreatePasswordRequest:
      |      type: object
      |      required: [name, password]
      |      properties:
      |        name: { type: string }
      |        password: { type: string }
      |        comment: { type: string, nullable: true }
      |""".stripMargin
