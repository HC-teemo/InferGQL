package org.grapheco.infergql.helper

import com.github.tototoshi.csv.CSVWriter
import org.grapheco.infergql.base.VirtualMemGraphDB
import org.grapheco.lynx.infer.{CatLynxValue, ProbLynxValue}
import org.junit.jupiter.api.function.Executable

//image_index, question, query, answer,template_filename,question_family_index,question_index
case class ClevrQuestion(image_index: Int,
                         question: String,
                         query: String,
                         answer: Any,
                         template_filename: String,
                         question_family_index: Int,
                         question_index: Int) {
  val prefix = s"MATCH (i:Image{image_index: $image_index})"
  private val url = s"http://10.0.82.214:12306/CLEVR_val_${image_index.toString.reverse.padTo(6, '0').reverse}.png"

  val id = s"$image_index-$question_index($template_filename)"
  private val withPrefix: String = query.replace("MATCH (i)", prefix)

  def executable(profile: Boolean = false,
                 writer: Option[CSVWriter] = None)
                 (implicit db: VirtualMemGraphDB,
                 gold: Option[VirtualMemGraphDB]=None): Executable = new Executable {
    override def execute(): Unit = {
      var correct = false
      println(s"Test: $id\n Image: $url \n question: $question\n query: ${withPrefix}\n answer: $answer")
      val _res = db.runner.run(withPrefix, Map.empty, profile = profile).records().map(_.get(0).get).toList.headOption
      val should = answer.toString
      val res = _res match {
        case Some(v: CatLynxValue) => Some(v.best.label)
        case Some(v: ProbLynxValue) => Some(v.label)
        case Some(value) => Some(value)
        case None => None
      }
      println(s"Should be: $should, but get: ${res.getOrElse(None)}")
      correct = res.map(_.toString) == Some(should)
      writer.foreach {
        _.writeRow(image_index.toString :: question_index.toString :: template_filename :: correct.toString :: Nil)
      }
      if (!correct && gold.isDefined) {
        gold.get.runner.run(withPrefix, Map.empty, profile = true).cache()
      }
      assert(correct)
    }
  }

  def eval(writer: Option[CSVWriter] = None, other: Seq[String] = Seq.empty)(implicit db: VirtualMemGraphDB): Unit = {
    var correct = false
    db.runner.compile(withPrefix)
    val time0 = System.currentTimeMillis()
    try {
      val res = db.runner.run(withPrefix, Map.empty, profile = false).records().map(_.get(0).get).toList.headOption
      val should = answer.toString
      correct = res.map(_.toString) == Some(should)
    } catch {
      case e => println(e)
    } finally {
      val time = System.currentTimeMillis() - time0
      writer.foreach {
        _.writeRow(image_index.toString
          :: question_index.toString
          :: template_filename
          :: correct.toString
          :: time
          :: Nil ++ other)
      }
    }
  }

  def toCypher: String = {
    query.replaceAll("<([^>]+)>", "($1)")
      .replaceAll("~\\[([^\\[\\]]+)\\]~~", "-[$1]->")
      .replaceAll("~~\\[([^\\[\\]]+)\\]~", "<-[$1]-")
  }
}
