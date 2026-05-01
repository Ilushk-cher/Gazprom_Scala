package gazpass

import gazpass.passwords.CsvCodec
import munit.FunSuite

class CsvCodecSuite extends FunSuite:
  test("imports csv with header and quoted values") {
    val csv = "name,password,comment\nGitHub,\"p,ass\",\"two \"\"quotes\"\"\"\nMail,secret,\n"

    val parsed = CsvCodec.parseImport(csv)

    assertEquals(parsed.map(_.map(_.name)), Right(List("GitHub", "Mail")))
    assertEquals(parsed.map(_.head.password), Right("p,ass"))
    assertEquals(parsed.map(_.head.comment), Right(Some("two \"quotes\"")))
  }

  test("rejects empty password") {
    assert(CsvCodec.parseImport("name,password\nService,").isLeft)
  }
