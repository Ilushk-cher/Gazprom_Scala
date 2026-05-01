package gazpass.scheduler

import cats.effect.IO
import cats.syntax.all.*
import doobie.*
import doobie.implicits.*
import doobie.postgres.implicits.*

import java.time.Instant
import java.util.UUID

trait WasteRepository:
  def insert(record: WasteRecord): IO[Unit]
  def saveCurrentStats: IO[Unit]

final class DoobieWasteRepository(xa: Transactor[IO]) extends WasteRepository:
  override def insert(record: WasteRecord): IO[Unit] =
    val table = Fragment.const(record.wasteType.tableName)
    val data = record.data.noSpaces
    (fr"insert into" ++ table ++
      fr"(id, data, wasted, weight) values (${record.id}, $data::jsonb, ${record.wasted}, ${record.weight})").update.run
      .transact(xa)
      .void

  override def saveCurrentStats: IO[Unit] =
    WasteType.all.traverse_(saveStatsFor)

  private def saveStatsFor(wasteType: WasteType): IO[Unit] =
    val table = Fragment.const(wasteType.tableName)
    val now = Instant.now()
    val readTotal =
      (fr"select coalesce(sum(weight), 0)::real from" ++ table)
        .query[Float]
        .unique

    val program =
      for
        total <- readTotal
        _ <- sql"""
          insert into waste_stats(id, waste_type, total_weight, created_at)
          values (${UUID.randomUUID()}, ${wasteType.toString.toLowerCase}, $total, $now)
        """.update.run
      yield ()

    program.transact(xa)
