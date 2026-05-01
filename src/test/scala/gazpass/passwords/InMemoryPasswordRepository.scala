package gazpass.passwords

import cats.effect.{IO, Ref}

import java.time.Instant
import java.util.UUID

final class InMemoryPasswordRepository private (
    state: Ref[IO, InMemoryPasswordRepository.State]
) extends PasswordRepository:
  override def create(request: CreatePasswordRequest): IO[PasswordEntry] =
    val now = Instant.now()
    val entry = PasswordEntry(UUID.randomUUID(), request.name, request.password, request.comment, now, now, None)
    val history = PasswordHistory(UUID.randomUUID(), entry.id, entry.name, entry.password, entry.comment, now, "created")
    state.update(s => s.copy(entries = s.entries.updated(entry.id, entry), history = history :: s.history)).as(entry)

  override def update(id: UUID, request: UpdatePasswordRequest): IO[Option[PasswordEntry]] =
    state.modify { s =>
      s.entries.get(id).filter(_.deleted.isEmpty) match
        case None => s -> None
        case Some(current) =>
          val now = Instant.now()
          val updated = current.copy(
            name = request.name.getOrElse(current.name),
            password = request.password.getOrElse(current.password),
            comment = request.comment.orElse(current.comment),
            updated = now
          )
          val history = PasswordHistory(UUID.randomUUID(), updated.id, updated.name, updated.password, updated.comment, now, "updated")
          s.copy(entries = s.entries.updated(id, updated), history = history :: s.history) -> Some(updated)
    }

  override def delete(id: UUID): IO[Boolean] =
    state.modify { s =>
      s.entries.get(id).filter(_.deleted.isEmpty) match
        case None => s -> false
        case Some(current) =>
          val now = Instant.now()
          val deleted = current.copy(deleted = Some(now), updated = now)
          val history = PasswordHistory(UUID.randomUUID(), deleted.id, deleted.name, deleted.password, deleted.comment, now, "deleted")
          s.copy(entries = s.entries.updated(id, deleted), history = history :: s.history) -> true
    }

  override def get(id: UUID): IO[Option[PasswordEntry]] =
    state.get.map(_.entries.get(id))

  override def search(query: Option[String], partial: Boolean, includeDeleted: Boolean): IO[List[PasswordEntry]] =
    state.get.map { s =>
      s.entries.values.toList
        .filter(entry => includeDeleted || entry.deleted.isEmpty)
        .filter(matchesQuery(_, query, partial))
        .sortBy(_.created)(Ordering[Instant].reverse)
    }

  override def history(id: UUID): IO[List[PasswordHistory]] =
    state.get.map(_.history.filter(_.entryId == id).sortBy(_.changedAt)(Ordering[Instant].reverse))

  override def stats: IO[PasswordStats] =
    state.get.map { s =>
      val entries = s.entries.values.toList
      val active = entries.filter(_.deleted.isEmpty)
      val duplicated = active.groupBy(_.password).count { case (_, values) => values.size > 1 }
      PasswordStats(
        total = entries.size.toLong,
        active = active.size.toLong,
        deleted = entries.count(_.deleted.nonEmpty).toLong,
        uniquePasswords = active.map(_.password).distinct.size.toLong,
        duplicatedPasswords = duplicated.toLong,
        oldest = active.sortBy(_.created).take(5)
      )
    }

  private def matchesQuery(entry: PasswordEntry, query: Option[String], partial: Boolean): Boolean =
    query.filter(_.nonEmpty) match
      case None => true
      case Some(q) if partial =>
        val needle = q.toLowerCase
        List(entry.name, entry.password, entry.comment.getOrElse("")).exists(_.toLowerCase.contains(needle))
      case Some(q) =>
        List(entry.name, entry.password, entry.comment.getOrElse("")).contains(q)

object InMemoryPasswordRepository:
  final case class State(
      entries: Map[UUID, PasswordEntry],
      history: List[PasswordHistory]
  )

  def create: IO[InMemoryPasswordRepository] =
    Ref.of[IO, State](State(Map.empty, Nil)).map(InMemoryPasswordRepository(_))
