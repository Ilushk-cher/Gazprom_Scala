package gazpass.scheduler

import cats.effect.IO
import cats.effect.syntax.all.*
import cats.syntax.all.*
import gazpass.config.SchedulerConfig
import org.typelevel.log4cats.Logger

final class WasteScheduler(repo: WasteRepository, config: SchedulerConfig)(using Logger[IO]):
  def run: IO[Unit] =
    (generateLoop, statsLoop).parTupled.void

  def generateOnce: IO[Unit] =
    generateBatch

  def saveStatsOnce: IO[Unit] =
    repo.saveCurrentStats *> Logger[IO].info("Saved waste statistics snapshot")

  private def generateLoop: IO[Unit] =
    (generateBatch *> IO.sleep(config.generationInterval)).foreverM

  private def statsLoop: IO[Unit] =
    (saveStatsOnce *> IO.sleep(config.statsInterval)).foreverM

  private def generateBatch: IO[Unit] =
    WasteType.all.parTraverse_ { wasteType =>
      List.fill(config.recordsPerType)(WasteGenerator.random(wasteType))
        .parTraverse_(repo.insert)
    } *> Logger[IO].info(s"Generated ${config.recordsPerType} records for each waste type")
