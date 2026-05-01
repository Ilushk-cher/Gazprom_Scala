package gazpass.passwords

import cats.effect.IO
import cats.syntax.all.*
import doobie.*
import doobie.implicits.*
import doobie.postgres.implicits.*

import java.time.Instant
import java.util.UUID

trait PasswordRepository:
  def create(request: CreatePasswordRequest): IO[PasswordEntry]
  def update(id: UUID, request: UpdatePasswordRequest): IO[Option[PasswordEntry]]
  def delete(id: UUID): IO[Boolean]
  def get(id: UUID): IO[Option[PasswordEntry]]
  def search(query: Option[String], partial: Boolean, includeDeleted: Boolean): IO[List[PasswordEntry]]
  def history(id: UUID): IO[List[PasswordHistory]]
  def stats: IO[PasswordStats]

final class DoobiePasswordRepository(xa: Transactor[IO]) extends PasswordRepository:
  override def create(request: CreatePasswordRequest): IO[PasswordEntry] =
    val now = Instant.now()
    val entry = PasswordEntry(UUID.randomUUID(), request.name, request.password, request.comment, now, now, None)
    (insertEntry(entry) *> insertHistory(entry, "created")).transact(xa).as(entry)

  override def update(id: UUID, request: UpdatePasswordRequest): IO[Option[PasswordEntry]] =
    val now = Instant.now()
    val program =
      getSql(id).option.flatMap {
        case None => FC.pure(None)
        case Some(current) if current.deleted.nonEmpty => FC.pure(None)
        case Some(current) =>
          val updated = current.copy(
            name = request.name.getOrElse(current.name),
            password = request.password.getOrElse(current.password),
            comment = request.comment.orElse(current.comment),
            updated = now
          )
          sql"""
            update password_entries
            set name = ${updated.name}, password = ${updated.password}, comment = ${updated.comment},
                updated = ${updated.updated}
            where id = $id and deleted is null
          """.update.run *> insertHistory(updated, "updated").as(Some(updated))
      }
    program.transact(xa)

  override def delete(id: UUID): IO[Boolean] =
    val now = Instant.now()
    val program =
      getSql(id).option.flatMap {
        case None => FC.pure(false)
        case Some(entry) if entry.deleted.nonEmpty => FC.pure(false)
        case Some(entry) =>
          sql"update password_entries set deleted = $now, updated = $now where id = $id and deleted is null".update.run *>
            insertHistory(entry.copy(deleted = Some(now), updated = now), "deleted").as(true)
      }
    program.transact(xa)

  override def get(id: UUID): IO[Option[PasswordEntry]] =
    getSql(id).option.transact(xa)

  override def search(query: Option[String], partial: Boolean, includeDeleted: Boolean): IO[List[PasswordEntry]] =
    val base = fr"select id, name, password, comment, created, updated, deleted from password_entries"
    val live = Option.when(!includeDeleted)(fr"deleted is null")
    val byQuery = query.filter(_.nonEmpty).map { q =>
      if partial then
        val like = s"%${q.toLowerCase}%"
        fr"(lower(name) like $like or lower(password) like $like or lower(coalesce(comment, '')) like $like)"
      else fr"(name = $q or password = $q or coalesce(comment, '') = $q)"
    }
    val where = List(live, byQuery).flatten
    val whereFragment = where match
      case Nil => Fragment.empty
      case head :: tail => fr"where" ++ tail.foldLeft(head)((acc, item) => acc ++ fr"and" ++ item)
    val fragment =
      base ++ whereFragment ++ fr"order by created desc"
    fragment.query[PasswordEntry].to[List].transact(xa)

  override def history(id: UUID): IO[List[PasswordHistory]] =
    sql"""
      select id, entry_id, name, password, comment, changed_at, operation
      from password_history
      where entry_id = $id
      order by changed_at desc
    """.query[PasswordHistory].to[List].transact(xa)

  override def stats: IO[PasswordStats] =
    val program =
      for
        total <- sql"select count(*) from password_entries".query[Long].unique
        active <- sql"select count(*) from password_entries where deleted is null".query[Long].unique
        deleted <- sql"select count(*) from password_entries where deleted is not null".query[Long].unique
        unique <- sql"select count(distinct password) from password_entries where deleted is null".query[Long].unique
        duplicated <- sql"""
          select count(*) from (
            select password
            from password_entries
            where deleted is null
            group by password
            having count(*) > 1
          ) duplicates
        """.query[Long].unique
        oldest <- sql"""
          select id, name, password, comment, created, updated, deleted
          from password_entries
          where deleted is null
          order by created asc
          limit 5
        """.query[PasswordEntry].to[List]
      yield PasswordStats(total, active, deleted, unique, duplicated, oldest)
    program.transact(xa)

  private def insertEntry(entry: PasswordEntry): ConnectionIO[Int] =
    sql"""
      insert into password_entries(id, name, password, comment, created, updated, deleted)
      values (${entry.id}, ${entry.name}, ${entry.password}, ${entry.comment}, ${entry.created}, ${entry.updated}, ${entry.deleted})
    """.update.run

  private def insertHistory(entry: PasswordEntry, operation: String): ConnectionIO[Int] =
    sql"""
      insert into password_history(id, entry_id, name, password, comment, changed_at, operation)
      values (${UUID.randomUUID()}, ${entry.id}, ${entry.name}, ${entry.password}, ${entry.comment}, ${Instant.now()}, $operation)
    """.update.run

  private def getSql(id: UUID): Query0[PasswordEntry] =
    sql"""
      select id, name, password, comment, created, updated, deleted
      from password_entries
      where id = $id
    """.query[PasswordEntry]
