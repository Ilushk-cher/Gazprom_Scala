package gazpass.config

import cats.effect.IO
import pureconfig.ConfigReader
import pureconfig.ConfigSource
import pureconfig.error.ConfigReaderFailures
import pureconfig.generic.derivation.default.*

import scala.concurrent.duration.FiniteDuration

final case class AppConfig(
    database: DatabaseConfig,
    http: HttpConfig,
    stackoverflow: StackOverflowConfig,
    scheduler: SchedulerConfig
) derives ConfigReader

final case class DatabaseConfig(
    driver: String,
    url: String,
    user: String,
    password: String,
    threads: Int
) derives ConfigReader

final case class HttpConfig(host: String, port: Int) derives ConfigReader

final case class StackOverflowConfig(
    pages: Int,
    pageSize: Int,
    sort: String,
    order: String,
    outputPath: String,
    maxParallelTags: Int,
    requestDelay: FiniteDuration
) derives ConfigReader

final case class SchedulerConfig(
    generationInterval: FiniteDuration,
    statsInterval: FiniteDuration,
    recordsPerType: Int
) derives ConfigReader

object AppConfig:
  def load: IO[AppConfig] =
    IO.fromEither(
      ConfigSource.default
        .at("app")
        .load[AppConfig]
        .left
        .map(ConfigLoadException.apply)
    )

final case class ConfigLoadException(failures: ConfigReaderFailures)
    extends RuntimeException(failures.prettyPrint())
