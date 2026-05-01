package gazpass

import cats.effect.{ExitCode, IO, IOApp}
import com.comcast.ip4s.{Host, Port}
import gazpass.config.AppConfig
import gazpass.db.Database
import gazpass.downloader.StackOverflowDownloader
import gazpass.passwords.{DoobiePasswordRepository, PasswordRoutes}
import gazpass.scheduler.{DoobieWasteRepository, WasteScheduler}
import org.http4s.ember.client.EmberClientBuilder
import org.http4s.ember.server.EmberServerBuilder
import org.typelevel.log4cats.Logger
import org.typelevel.log4cats.slf4j.Slf4jLogger

object Main extends IOApp:
  given Logger[IO] = Slf4jLogger.getLogger[IO]

  override def run(args: List[String]): IO[ExitCode] =
    AppConfig.load.flatMap { config =>
      args.headOption.getOrElse("api") match
        case "api" | "server" =>
          runApi(config).as(ExitCode.Success)
        case "download" =>
          val tags = args.drop(1)
          if tags.isEmpty then
            IO.println("Usage: sbt \"run download scala cats-effect\"").as(ExitCode.Error)
          else runDownloader(config, tags).as(ExitCode.Success)
        case "scheduler" =>
          runScheduler(config).as(ExitCode.Success)
        case "migrate" =>
          Database.migrate(config.database).as(ExitCode.Success)
        case other =>
          IO.println(s"Unknown mode '$other'. Use api, download, scheduler or migrate.").as(ExitCode.Error)
    }

  private def runApi(config: AppConfig): IO[Unit] =
    Database.migrate(config.database) *>
      Database.transactor(config.database).use { xa =>
        val repo = DoobiePasswordRepository(xa)
        val httpApp = PasswordRoutes(repo).routes.orNotFound
        val host = Host.fromString(config.http.host).getOrElse(sys.error(s"Invalid host ${config.http.host}"))
        val port = Port.fromInt(config.http.port).getOrElse(sys.error(s"Invalid port ${config.http.port}"))

        EmberServerBuilder
          .default[IO]
          .withHost(host)
          .withPort(port)
          .withHttpApp(httpApp)
          .build
          .use { _ =>
            Logger[IO].info(s"HTTP API is running on http://${config.http.host}:${config.http.port}") *>
              IO.never
          }
      }

  private def runDownloader(config: AppConfig, tags: List[String]): IO[Unit] =
    EmberClientBuilder.default[IO].build.use { client =>
      StackOverflowDownloader(client, config.stackoverflow).run(tags)
    }

  private def runScheduler(config: AppConfig): IO[Unit] =
    Database.migrate(config.database) *>
      Database.transactor(config.database).use { xa =>
        WasteScheduler(DoobieWasteRepository(xa), config.scheduler).run
      }
