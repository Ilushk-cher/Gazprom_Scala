package gazpass.passwords

import io.circe.{Decoder, Encoder}
import io.circe.generic.semiauto.*

import java.time.Instant
import java.util.UUID
import scala.util.Try

final case class PasswordEntry(
    id: UUID,
    name: String,
    password: String,
    comment: Option[String],
    created: Instant,
    updated: Instant,
    deleted: Option[Instant]
)

final case class CreatePasswordRequest(
    name: String,
    password: String,
    comment: Option[String]
)

final case class UpdatePasswordRequest(
    name: Option[String],
    password: Option[String],
    comment: Option[String]
)

final case class PasswordHistory(
    id: UUID,
    entryId: UUID,
    name: String,
    password: String,
    comment: Option[String],
    changedAt: Instant,
    operation: String
)

final case class PasswordStats(
    total: Long,
    active: Long,
    deleted: Long,
    uniquePasswords: Long,
    duplicatedPasswords: Long,
    oldest: List[PasswordEntry]
)

final case class ImportResult(imported: Int, skipped: Int, errors: List[String])

object PasswordJson:
  given Encoder[Instant] = Encoder.encodeString.contramap(_.toString)
  given Decoder[Instant] = Decoder.decodeString.emap { value =>
    Try(Instant.parse(value)).toEither.left.map(_.getMessage)
  }
  given Encoder[UUID] = Encoder.encodeString.contramap(_.toString)
  given Decoder[UUID] = Decoder.decodeString.emap { value =>
    Try(UUID.fromString(value)).toEither.left.map(_.getMessage)
  }

  given Encoder[PasswordEntry] = deriveEncoder
  given Decoder[PasswordEntry] = deriveDecoder
  given Decoder[CreatePasswordRequest] = deriveDecoder
  given Encoder[CreatePasswordRequest] = deriveEncoder
  given Decoder[UpdatePasswordRequest] = deriveDecoder
  given Encoder[UpdatePasswordRequest] = deriveEncoder
  given Encoder[PasswordHistory] = deriveEncoder
  given Decoder[PasswordHistory] = deriveDecoder
  given Encoder[PasswordStats] = deriveEncoder
  given Decoder[PasswordStats] = deriveDecoder
  given Encoder[ImportResult] = deriveEncoder
  given Decoder[ImportResult] = deriveDecoder
