ThisBuild / scalaVersion := "3.3.6"
ThisBuild / organization := "gazprom.scala"

lazy val root = (project in file("."))
  .settings(
    name := "gazprom-scala-test",
    Compile / run / fork := true,
    libraryDependencies ++= Seq(
      "org.typelevel" %% "cats-effect" % "3.6.3",
      "org.http4s" %% "http4s-ember-server" % "0.23.30",
      "org.http4s" %% "http4s-ember-client" % "0.23.30",
      "org.http4s" %% "http4s-dsl" % "0.23.30",
      "org.http4s" %% "http4s-circe" % "0.23.30",
      "io.circe" %% "circe-core" % "0.14.14",
      "io.circe" %% "circe-generic" % "0.14.14",
      "io.circe" %% "circe-parser" % "0.14.14",
      "io.circe" %% "circe-literal" % "0.14.14",
      "org.tpolecat" %% "doobie-core" % "1.0.0-RC10",
      "org.tpolecat" %% "doobie-hikari" % "1.0.0-RC10",
      "org.tpolecat" %% "doobie-postgres" % "1.0.0-RC10",
      "org.postgresql" % "postgresql" % "42.7.7",
      "org.flywaydb" % "flyway-core" % "9.22.3",
      "com.github.pureconfig" %% "pureconfig-core" % "0.17.9",
      "org.typelevel" %% "log4cats-slf4j" % "2.7.1",
      "ch.qos.logback" % "logback-classic" % "1.5.18",
      "org.typelevel" %% "munit-cats-effect" % "2.1.0" % Test
    ),
    assembly / assemblyJarName := "gazprom-scala-test.jar",
    assembly / assemblyMergeStrategy := {
      case "module-info.class" => MergeStrategy.discard
      case "reference.conf" => MergeStrategy.concat
      case PathList("META-INF", "services", xs @ _*) => MergeStrategy.concat
      case PathList("META-INF", xs @ _*) => MergeStrategy.discard
      case x => (assembly / assemblyMergeStrategy).value(x)
    }
  )
