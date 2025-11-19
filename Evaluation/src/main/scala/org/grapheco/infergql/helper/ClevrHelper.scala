package org.grapheco.infergql.helper

import com.github.tototoshi.csv.CSVWriter
import org.grapheco.infergql.base.{TestId, TestNode, VirtualMemGraphDB}
import org.grapheco.lynx.infer.{CatLynxValue, ProbLynxValue}
import org.grapheco.lynx.types.LynxValue
import org.grapheco.lynx.types.composite.LynxList
import org.grapheco.lynx.types.structural.{LynxNodeLabel, LynxPropertyKey}
import org.json4s._
import org.json4s.native.JsonParser
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.function.Executable

import java.io.File
import scala.io.Source

object ClevrHelper {
  implicit val formats: DefaultFormats.type = DefaultFormats
  private val clevr_1000_small: List[File] = new java.io.File("datasets/CLEVR1000FULL").listFiles().filterNot(_.getName.startsWith(".")).sortBy(_.getName.substring(10,16)).toList

  def initDB(take: Int = 1000)(implicit db: VirtualMemGraphDB): Unit = {
    if (db.all_nodes.isEmpty) {
      clevr_1000_small.take(take).zipWithIndex.map{ case (f,i) =>
        db.all_nodes.put(
          TestId(i),
          TestNode(TestId(i), Seq(LynxNodeLabel("Image")),
            Map(
              LynxPropertyKey("file") -> LynxValue(f.getPath),
              LynxPropertyKey("image_index") -> LynxValue(f.getName.substring(10,16).toInt),
              LynxPropertyKey("id") -> LynxValue(i))
          )
        )
      }
    }
  }

  val questions: List[ClevrQuestion] = {
    val source = Source.fromFile("datasets/CLEVR_questions.json")
    val questions = JsonParser.parse(source.mkString).\("questions").extract[List[ClevrQuestion]]
    source.close()
    questions
  }
}

trait ClevrHelper {
  def questions: List[ClevrQuestion] = ClevrHelper.questions

  def initDB(take: Int = 1000)(implicit db: VirtualMemGraphDB): Unit = ClevrHelper.initDB(take)(db)
}


