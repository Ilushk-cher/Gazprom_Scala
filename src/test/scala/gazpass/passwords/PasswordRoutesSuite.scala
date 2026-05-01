package gazpass.passwords

import cats.effect.IO
import io.circe.Json
import io.circe.parser.decode
import munit.CatsEffectSuite
import org.http4s.*
import org.http4s.circe.CirceEntityCodec.*
import org.http4s.implicits.*
import org.http4s.EntityEncoder.stringEncoder

import PasswordJson.given

class PasswordRoutesSuite extends CatsEffectSuite:
  private def app(repo: PasswordRepository): HttpApp[IO] =
    PasswordRoutes(repo).routes.orNotFound

  test("creates, reads, updates and deletes password entries through HTTP") {
    InMemoryPasswordRepository.create.flatMap { repo =>
      val http = app(repo)
      for
        createdResponse <- http.run(
          Request[IO](Method.POST, uri"/passwords")
            .withEntity(CreatePasswordRequest("GitHub", "secret-1", Some("work")))
        )
        created <- createdResponse.as[PasswordEntry]
        fetchedResponse <- http.run(Request[IO](Method.GET, Uri.unsafeFromString(s"/passwords/${created.id}")))
        fetched <- fetchedResponse.as[PasswordEntry]
        updatedResponse <- http.run(
          Request[IO](Method.PUT, Uri.unsafeFromString(s"/passwords/${created.id}"))
            .withEntity(UpdatePasswordRequest(name = Some("GitHub main"), password = None, comment = Some("updated")))
        )
        updated <- updatedResponse.as[PasswordEntry]
        deleteResponse <- http.run(Request[IO](Method.DELETE, Uri.unsafeFromString(s"/passwords/${created.id}")))
        missingAfterDelete <- http.run(Request[IO](Method.GET, uri"/passwords?query=GitHub&partial=true"))
        activeEntries <- missingAfterDelete.as[List[PasswordEntry]]
      yield
        assertEquals(createdResponse.status, Status.Created)
        assertEquals(fetched.name, "GitHub")
        assertEquals(updatedResponse.status, Status.Ok)
        assertEquals(updated.name, "GitHub main")
        assertEquals(deleteResponse.status, Status.NoContent)
        assertEquals(activeEntries, Nil)
    }
  }

  test("searches by partial and exact matches") {
    InMemoryPasswordRepository.create.flatMap { repo =>
      val http = app(repo)
      for
        _ <- repo.create(CreatePasswordRequest("GitLab", "same-pass", None))
        _ <- repo.create(CreatePasswordRequest("Mail", "same-pass", Some("personal inbox")))
        partialResponse <- http.run(Request[IO](Method.GET, uri"/passwords?query=git&partial=true"))
        partial <- partialResponse.as[List[PasswordEntry]]
        exactResponse <- http.run(Request[IO](Method.GET, uri"/passwords?query=same-pass&partial=false"))
        exact <- exactResponse.as[List[PasswordEntry]]
      yield
        assertEquals(partial.map(_.name), List("GitLab"))
        assertEquals(exact.map(_.name).toSet, Set("GitLab", "Mail"))
    }
  }

  test("imports and exports CSV through HTTP") {
    InMemoryPasswordRepository.create.flatMap { repo =>
      val http = app(repo)
      val csv = "name,password,comment\nMail,secret,personal\nBank,pin,\n"
      for
        importResponse <- http.run(Request[IO](Method.POST, uri"/passwords/import").withEntity(csv)(stringEncoder[IO]))
        imported <- importResponse.as[ImportResult]
        exportResponse <- http.run(Request[IO](Method.GET, uri"/passwords/export"))
        exported <- exportResponse.bodyText.compile.string
      yield
        assertEquals(importResponse.status, Status.Created)
        assertEquals(imported.imported, 2)
        assert(exported.contains("Mail,secret,personal"))
        assert(exported.contains("Bank,pin,"))
    }
  }

  test("exposes stats, history, OpenAPI and validation errors") {
    InMemoryPasswordRepository.create.flatMap { repo =>
      val http = app(repo)
      for
        created <- repo.create(CreatePasswordRequest("Service", "one", None))
        _ <- repo.update(created.id, UpdatePasswordRequest(None, Some("two"), None))
        statsResponse <- http.run(Request[IO](Method.GET, uri"/passwords/stats"))
        stats <- statsResponse.as[PasswordStats]
        historyResponse <- http.run(Request[IO](Method.GET, Uri.unsafeFromString(s"/passwords/${created.id}/history")))
        history <- historyResponse.as[List[PasswordHistory]]
        openApiResponse <- http.run(Request[IO](Method.GET, uri"/openapi.yaml"))
        openApi <- openApiResponse.bodyText.compile.string
        badCreate <- http.run(
          Request[IO](Method.POST, uri"/passwords")
            .withEntity(CreatePasswordRequest("", "x", None))
        )
        missing <- http.run(Request[IO](Method.GET, uri"/passwords/not-a-uuid"))
      yield
        assertEquals(statsResponse.status, Status.Ok)
        assertEquals(stats.total, 1L)
        assertEquals(history.map(_.operation).toSet, Set("created", "updated"))
        assertEquals(openApiResponse.status, Status.Ok)
        assert(openApi.contains("/passwords/export"))
        assertEquals(badCreate.status, Status.BadRequest)
        assertEquals(missing.status, Status.NotFound)
    }
  }

  test("encodes and decodes password JSON payloads") {
    val json =
      """{
        |  "name": "Vault",
        |  "password": "secret",
        |  "comment": "json"
        |}""".stripMargin

    val decoded = decode[CreatePasswordRequest](json)

    assertEquals(decoded, Right(CreatePasswordRequest("Vault", "secret", Some("json"))))
    assert(Json.fromString("Vault").isString)
  }
