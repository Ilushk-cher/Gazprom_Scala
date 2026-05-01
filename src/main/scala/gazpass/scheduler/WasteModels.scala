package gazpass.scheduler

import io.circe.Json
import io.circe.syntax.*

import java.time.Instant
import java.util.UUID

enum WasteType(val tableName: String):
  case Plastic extends WasteType("waste_plastic")
  case Glass extends WasteType("waste_glass")
  case Paper extends WasteType("waste_paper")
  case Other extends WasteType("waste_other")

object WasteType:
  val all: List[WasteType] = values.toList

final case class WasteRecord(
    id: UUID,
    wasteType: WasteType,
    data: Json,
    wasted: Instant,
    weight: Float
)

object WasteGenerator:
  def random(wasteType: WasteType): WasteRecord =
    val weight = (BigDecimal(scala.util.Random.between(0.1d, 20.0d)).setScale(3, BigDecimal.RoundingMode.HALF_UP)).toFloat
    WasteRecord(
      id = UUID.randomUUID(),
      wasteType = wasteType,
      data = Json.obj(
        "source" -> s"${wasteType.toString.toLowerCase}-bin".asJson,
        "quality" -> scala.util.Random.between(1, 100).asJson
      ),
      wasted = Instant.now(),
      weight = weight
    )
