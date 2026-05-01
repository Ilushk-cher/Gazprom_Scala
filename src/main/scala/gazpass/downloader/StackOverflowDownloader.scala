package gazpass.downloader

import cats.effect.IO
import cats.effect.syntax.all.*
import cats.syntax.all.*
import gazpass.config.StackOverflowConfig
import org.http4s.Uri
import org.http4s.client.Client
import org.typelevel.log4cats.Logger

import java.nio.charset.StandardCharsets
import java.nio.file.{Files, Path, StandardOpenOption}

final class StackOverflowDownloader(client: Client[IO], config: StackOverflowConfig)(using Logger[IO]):
  def run(tags: List[String]): IO[Unit] =
    tags.distinct
      .filter(_.nonEmpty)
      .parTraverseN(config.maxParallelTags)(downloadTag)
      .void

  private def downloadTag(tag: String): IO[Unit] =
    Logger[IO].info(s"Downloading StackOverflow results for tag '$tag'") *>
      (1 to config.pages).toList.traverse_ { page =>
        val uri = requestUri(tag, page)
        client.expect[String](uri).flatMap { body =>
          writePage(tag, page, body)
        } <* IO.sleep(config.requestDelay)
      }

  private def requestUri(tag: String, page: Int): Uri =
    Uri
      .unsafeFromString("https://api.stackexchange.com/2.3/search")
      .withQueryParams(
        Map(
          "page" -> page.toString,
          "pagesize" -> config.pageSize.toString,
          "order" -> config.order,
          "sort" -> config.sort,
          "tagged" -> tag,
          "filter" -> "default",
          "site" -> "stackoverflow"
        )
      )

  private def writePage(tag: String, page: Int, body: String): IO[Unit] =
    IO.blocking {
      val dir = Path.of(config.outputPath, tag)
      Files.createDirectories(dir)
      val file = dir.resolve(s"page-$page.json")
      Files.writeString(
        file,
        body,
        StandardCharsets.UTF_8,
        StandardOpenOption.CREATE,
        StandardOpenOption.TRUNCATE_EXISTING,
        StandardOpenOption.WRITE
      )
      ()
    } *> Logger[IO].info(s"Saved ${config.outputPath}/$tag/page-$page.json")
