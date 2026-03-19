package org.grapheco.infergql.evalgqlautogen

import com.github.tototoshi.csv.{CSVReader, CSVWriter}
import org.grapheco.infergql.base.{GoldVirtualMemGraphDB, VirtualMemGraphDB}
import org.grapheco.infergql.evalgql.DBWriter
import org.grapheco.infergql.helper.ClevrHelper
import org.grapheco.lynx.types.LynxValue
import org.grapheco.lynx.types.property.LynxNull
import org.junit.jupiter.api.Test

class CLEVREval extends ClevrHelper{

  @Test
  def eval(): Unit = {
    val maxTimeMs = 5000L
    implicit val db: VirtualMemGraphDB = new GoldVirtualMemGraphDB
    initDB(200)
    val resultPath = "/Users/huchuan/Github/AutoInferGQL/evaluation/outputs"
    val outPath = "/Users/huchuan/Github/AutoInferGQL/evaluation/outputs/evaluated/"
    // list all result files in the result path
    val resultFiles = new java.io.File(resultPath).listFiles()
      .filter(_.getName.endsWith(".csv"))
      .sortBy(_.getName).toList
    resultFiles.foreach{ file =>
      // read the result csv file
      println("Start evaluating file: " + file.getName)
      val fileName = file.getName
      val outFile = outPath + fileName
      // writer
      val writer = CSVWriter.open(outFile)
      val questions = CSVReader.open(file).allWithHeaders()
      var number = 0
      val result = questions.map{ q =>
        println(s"Evaluation number: ${number}/${questions.length}")
        number += 1
        val query = q.get("query").get.replaceAll("\\n", " ").replace('\\','#').replaceAll("#n", " ")
        val answer = q.get("answer").get.toLowerCase

        try {
            val fut = scala.concurrent.Future {
              db.runner.run(query, Map.empty).records().flatMap(_.get(0)).toList.headOption.getOrElse(LynxNull)
            }(scala.concurrent.ExecutionContext.Implicits.global)
            val res = scala.concurrent.Await.result(fut, scala.concurrent.duration.Duration(maxTimeMs, "millis"))
            val correct = res.value.toString.toLowerCase.equals(answer)
            q + ("correct" -> correct.toString) + ("result" -> res.toString) + ("parseable"-> true) + ("runnable" -> "true") + ("error" -> "")
          } catch {
            case e: scala.concurrent.TimeoutException =>
              q + ("correct" -> "false") + ("result" -> "") + ("parseable"-> true) + ("runnable" -> "timeout") + ("error" -> e.getMessage)
            case e: org.opencypher.v9_0.util.SyntaxException =>
              q + ("correct" -> "false") + ("result" -> "") + ("parseable"-> false) + ("runnable" -> "false") + ("error" -> e.getMessage)
            case e: Exception =>
              q + ("correct" -> "false") + ("result" -> "") + ("parseable"-> true) + ("runnable" -> "false") + ("error" -> e.getMessage)
          }
      }
      val headers = result.headOption.map(_.keys.toSeq).getOrElse(Seq.empty[String])
      val rows = result.map { map =>
        headers.map { header =>
          map.getOrElse(header, "") // Handle cases where a key might be missing
        }
      }
      writer.writeRow(headers) // Write the header row
      writer.writeAll(rows)
      writer.close()
    }
  }

  @Test
  def test(): Unit = {
    implicit val db: VirtualMemGraphDB = new GoldVirtualMemGraphDB
    initDB(2)
    db.runner.run(
      """
        |MAH (i:Image{image_index: 1})
        |WITH UDF.objects(i.file) AS objs, i
        |UNWIND objs AS o1
        |WITH o1, i
        |WHERE UDF.clip(o1.file, 'color') = 'purple'
        |WITH o1 AS purple_things, i
        |WITH UDF.objects(i.file) AS objs2, purple_things
        |UNWIND objs2 AS o2
        |WITH o2, purple_things, i
        |WHERE UDF.clip(o2.file, 'color') = 'blue' AND UDF.clip(o2.file, 'shape') = 'cylinder'
        |WITH o2 AS blue_cylinders, purple_things
        |WHERE 'right' IN UDF.direction(purple_things.bbox, blue_cylinders.bbox)
        |WITH blue_cylinders, i
        |WITH UDF.objects(i.file) AS objs3, blue_cylinders
        |UNWIND objs3 AS o3
        |WHERE UDF.clip(o3.file, 'size') = 'large' AND UDF.clip(o3.file, 'color') = 'purple' AND UDF.clip(o3.file, 'material') = 'metal'
        |WITH o3 AS large_purple_shiny_objects, blue_cylinders
        |WHERE 'right' IN UDF.direction(blue_cylinders.bbox, large_purple_shiny_objects.bbox)
        |RETURN COUNT(large_purple_shiny_objects) > 0 AS answer
        |""".stripMargin, Map.empty, profile = true).show()
  }
}
