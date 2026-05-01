package gazpass.db

import cats.effect.{IO, Resource}
import com.zaxxer.hikari.HikariConfig
import doobie.hikari.HikariTransactor
import gazpass.config.DatabaseConfig
import org.flywaydb.core.Flyway

object Database:
  def transactor(config: DatabaseConfig): Resource[IO, HikariTransactor[IO]] =
    for
      hikari <- Resource.eval(IO.delay {
        val hc = HikariConfig()
        hc.setDriverClassName(config.driver)
        hc.setJdbcUrl(config.url)
        hc.setUsername(config.user)
        hc.setPassword(config.password)
        hc.setMaximumPoolSize(config.threads)
        hc
      })
      xa <- HikariTransactor.fromHikariConfig[IO](hikari)
    yield xa

  def migrate(config: DatabaseConfig): IO[Unit] =
    IO.blocking {
      Flyway
        .configure()
        .dataSource(config.url, config.user, config.password)
        .locations("classpath:db/migration")
        .load()
        .migrate()
      ()
    }
