package gazpass.passwords

object CsvCodec:
  def exportEntries(entries: List[PasswordEntry]): String =
    val header = List("id", "name", "password", "comment", "created", "updated", "deleted")
    val rows = entries.map { e =>
      List(
        e.id.toString,
        e.name,
        e.password,
        e.comment.getOrElse(""),
        e.created.toString,
        e.updated.toString,
        e.deleted.fold("")(_.toString)
      )
    }
    (header :: rows).map(_.map(escape).mkString(",")).mkString("", "\n", "\n")

  def parseImport(csv: String): Either[String, List[CreatePasswordRequest]] =
    val lines = csv.linesIterator.toList.filter(_.trim.nonEmpty)
    lines match
      case Nil => Right(Nil)
      case head :: tail =>
        val hasHeader = parseLine(head).exists(_.map(_.trim.toLowerCase).contains("password"))
        val data = if hasHeader then tail else lines
        data.zipWithIndex.traverse { case (line, idx) =>
          parseLine(line).flatMap {
            case name :: password :: comment :: _ =>
              validate(idx + 1, name, password, Option(comment).map(_.trim).filter(_.nonEmpty))
            case name :: password :: Nil =>
              validate(idx + 1, name, password, None)
            case _ =>
              Left(s"line ${idx + 1}: expected name,password,comment")
          }
        }

  private def validate(
      line: Int,
      name: String,
      password: String,
      comment: Option[String]
  ): Either[String, CreatePasswordRequest] =
    (name.trim, password.trim) match
      case ("", _) => Left(s"line $line: name is empty")
      case (_, "") => Left(s"line $line: password is empty")
      case (n, p) => Right(CreatePasswordRequest(n, p, comment))

  private def escape(value: String): String =
    if value.exists(ch => ch == ',' || ch == '"' || ch == '\n' || ch == '\r') then
      "\"" + value.replace("\"", "\"\"") + "\""
    else value

  private def parseLine(line: String): Either[String, List[String]] =
    val fields = List.newBuilder[String]
    val current = StringBuilder()
    var quoted = false
    var i = 0

    while i < line.length do
      line.charAt(i) match
        case '"' if quoted && i + 1 < line.length && line.charAt(i + 1) == '"' =>
          current.append('"')
          i = i + 1
        case '"' =>
          quoted = !quoted
        case ',' if !quoted =>
          fields += current.result()
          current.clear()
        case ch =>
          current.append(ch)
      i = i + 1

    if quoted then Left("unterminated quoted CSV field")
    else
      fields += current.result()
      Right(fields.result())

  extension [A](values: List[A])
    private def traverse[B](f: A => Either[String, B]): Either[String, List[B]] =
      values.foldRight(Right(Nil): Either[String, List[B]]) { (a, acc) =>
        for
          b <- f(a)
          bs <- acc
        yield b :: bs
      }
