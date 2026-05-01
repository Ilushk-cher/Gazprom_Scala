package gazpass.scheduler

import cats.effect.{IO, Ref}
import gazpass.config.SchedulerConfig
import munit.CatsEffectSuite
import org.typelevel.log4cats.Logger
import org.typelevel.log4cats.noop.NoOpLogger

import scala.concurrent.duration.*

class WasteSchedulerSuite extends CatsEffectSuite:
  given Logger[IO] = NoOpLogger[IO]

  test("generates configured number of records for every waste type") {
    for
      repo <- RecordingWasteRepository.create
      scheduler = WasteScheduler(repo, SchedulerConfig(1.second, 1.second, recordsPerType = 3))
      _ <- scheduler.generateOnce
      records <- repo.records
    yield
      assertEquals(records.size, WasteType.all.size * 3)
      assertEquals(records.groupBy(_.wasteType).view.mapValues(_.size).toMap, WasteType.all.map(_ -> 3).toMap)
      assert(records.forall(_.weight > 0))
      assert(records.forall(_.data.hcursor.get[String]("source").isRight))
  }

  test("saves one stats snapshot when requested") {
    for
      repo <- RecordingWasteRepository.create
      scheduler = WasteScheduler(repo, SchedulerConfig(1.second, 1.second, recordsPerType = 1))
      _ <- scheduler.saveStatsOnce
      statsCalls <- repo.statsCalls
    yield assertEquals(statsCalls, 1)
  }

final class RecordingWasteRepository private (
    stored: Ref[IO, List[WasteRecord]],
    savedStats: Ref[IO, Int]
) extends WasteRepository:
  override def insert(record: WasteRecord): IO[Unit] =
    stored.update(record :: _)

  override def saveCurrentStats: IO[Unit] =
    savedStats.update(_ + 1)

  def records: IO[List[WasteRecord]] =
    stored.get.map(_.reverse)

  def statsCalls: IO[Int] =
    savedStats.get

object RecordingWasteRepository:
  def create: IO[RecordingWasteRepository] =
    for
      records <- Ref.of[IO, List[WasteRecord]](Nil)
      stats <- Ref.of[IO, Int](0)
    yield RecordingWasteRepository(records, stats)
