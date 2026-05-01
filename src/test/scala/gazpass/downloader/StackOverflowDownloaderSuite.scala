package gazpass.downloader

import cats.effect.{IO, Resource}
import cats.effect.kernel.Ref
import gazpass.config.StackOverflowConfig
import munit.CatsEffectSuite
import org.http4s.*
import org.http4s.client.Client
import org.http4s.dsl.io.*
import org.typelevel.log4cats.Logger
import org.typelevel.log4cats.noop.NoOpLogger

import java.nio.file.{Files, Path}
import scala.concurrent.duration.*

class StackOverflowDownloaderSuite extends CatsEffectSuite:
  given Logger[IO] = NoOpLogger[IO]

  test("downloads configured pages for distinct non-empty tags and writes JSON files") {
    tempDir.use { dir =>
      Ref.of[IO, List[Uri]](Nil).flatMap { seen =>
        val client = Client.fromHttpApp(HttpRoutes.of[IO] { case req =>
          seen.update(req.uri :: _) *>
            Ok(s"""{"tag":"${req.uri.query.params("tagged")}","page":${req.uri.query.params("page")}}""")
        }.orNotFound)

        val config = StackOverflowConfig(
          pages = 2,
          pageSize = 3,
          sort = "activity",
          order = "desc",
          outputPath = dir.toString,
          maxParallelTags = 4,
          requestDelay = 0.millis
        )

        val downloader = StackOverflowDownloader(client, config)

        for
          _ <- downloader.run(List("scala", "", "cats-effect", "scala"))
          uris <- seen.get.map(_.reverse)
          scalaPage1 <- read(dir.resolve("scala").resolve("page-1.json"))
          scalaPage2 <- read(dir.resolve("scala").resolve("page-2.json"))
          catsPage1 <- read(dir.resolve("cats-effect").resolve("page-1.json"))
        yield
          assertEquals(uris.size, 4)
          assertEquals(uris.map(_.query.params("pagesize")).distinct, List("3"))
          assertEquals(uris.map(_.query.params("site")).distinct, List("stackoverflow"))
          assert(scalaPage1.contains(""""page":1"""))
          assert(scalaPage2.contains(""""page":2"""))
          assert(catsPage1.contains("cats-effect"))
      }
    }
  }

  private def tempDir: Resource[IO, Path] =
    Resource.make(IO.blocking(Files.createTempDirectory("stackoverflow-downloader-test")))(deleteRecursively)

  private def read(path: Path): IO[String] =
    IO.blocking(Files.readString(path))

  private def deleteRecursively(path: Path): IO[Unit] =
    IO.blocking {
      if Files.exists(path) then
        Files
          .walk(path)
          .sorted(java.util.Comparator.reverseOrder())
          .forEach(Files.deleteIfExists)
    }
