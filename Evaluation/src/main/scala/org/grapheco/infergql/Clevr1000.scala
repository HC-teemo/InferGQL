package org.grapheco.infergql

import com.github.tototoshi.csv.CSVWriter
import org.grapheco.lynx.types.LynxValue
import org.grapheco.lynx.types.structural.{LynxNodeLabel, LynxPropertyKey}
import org.json4s._

import java.io.File
class Clevr1000 {
  implicit val formats: DefaultFormats.type = DefaultFormats
  implicit val db: VirtualMemGraphDB = new VirtualMemGraphDB()

  val clevr_1000_small: List[File] = new java.io.File("datasets/CLEVR1000FULL").listFiles().filterNot(_.getName.startsWith(".")).sortBy(_.getName.substring(10,16)).toList

  def initDB(take: Int = 1000)(implicit db: VirtualMemGraphDB): Unit = {
    if (db.all_nodes.isEmpty) {
      clevr_1000_small.take(take).zipWithIndex.map{ case (f,i) =>
        db.runner.run(
          s"""
            |Create (:Image{file: '${f.getPath}', image_index: ${f.getName.substring(10,16).toInt}, id: $i})
            |""".stripMargin, Map.empty)
//        db.all_nodes.put(
//          TestId(i),
//          TestNode(TestId(i), Seq(LynxNodeLabel("Image")),
//            Map(
//              LynxPropertyKey("file") -> LynxValue(f.getPath),
//              LynxPropertyKey("image_index") -> LynxValue(f.getName.substring(10,16).toInt),
//              LynxPropertyKey("id") -> LynxValue(i))
//          )
//        )
      }
    }
  }


  def singleRun(query: String, init: Int = 100, profile: Boolean = false): Unit = {
    initDB(init)
    println(toCypher(query))
    db.runner.compile(query)
    db.runner.run(query, Map.empty, profile = profile).show()
  }

  def toCypher(query: String): String = {
    query.replaceAll("<([^>]+)>", "($1)")
      .replaceAll("~\\[([^\\[\\]]+)\\]~~", "-[$1]->")
      .replaceAll("~~\\[([^\\[\\]]+)\\]~", "<-[$1]-")
  }

}


