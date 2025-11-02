package org.grapheco.infergql

import com.github.tototoshi.csv.CSVWriter
import org.grapheco.infergql.udfs.VisionClient
import org.grapheco.lynx.infer.{CatLynxValue, ProbLynxValue}
import org.grapheco.lynx.infer.cache.core.CachePolicy
import org.grapheco.lynx.infer.cache.{CacheKey, CacheValue, Meta}
import org.grapheco.lynx.infer.cache.policy.LRUCache
import org.grapheco.lynx.types.composite.LynxList
import org.grapheco.lynx.types.structural.{LynxId, LynxNodeLabel, LynxPropertyKey}
import org.junit.jupiter.api.Test

import java.io.File

class CLEVREvaluation extends Clevr1000 {

  // read .cypher file from /queries/CLEVR and make a List of String
  val CLEVR_queries = new File("queries/CLEVR").listFiles()
    .filterNot(_.getName.startsWith("."))
    .sortBy(_.getName).toList
    .map{f =>
      val s = scala.io.Source.fromFile(f)
      val t = s.getLines().mkString("\n")
      s.close()
      f.getName -> t
    }

  val outPath = "results/CLEVR/"

  private def inferGQL_queries: List[(String, String)] = CLEVR_queries.filter(_._1.startsWith("inferGQL"))

  private def udf_queries: List[(String, String)] = CLEVR_queries.filter(_._1.startsWith("udf"))

  private def pre_queries: List[(String, String)] = CLEVR_queries.filter(_._1.startsWith("pre"))

  def evaluateQuery(queries: List[(String, String)], out: String, db: VirtualMemGraphDB, profile:Boolean = false): Unit = {
    val writer = CSVWriter.open(out)
    var allTime = 0L
    var allInfer = 0
    writer.writeRow(Seq("test", "result", "time(ms)", "infer")) //header
    queries.foreach { case (name, question) =>
      val t0 = System.currentTimeMillis()
      val i0 = Clients.client.getInferTimes
      val res = db.runner.run(question, Map.empty, profile = profile)
        .records().flatMap(_.getAsInt("id")).toList.map(_.value)
      val time = System.currentTimeMillis() - t0
      val i    = Clients.client.getInferTimes - i0
      allTime += time
      allInfer += i
      writer.writeRow(Seq(name, res.sorted.mkString("[",",","]"), time, i))
      println("Finished: " + name, " Time: " + time + " ms", " Infer: " + i)
    }
    writer.writeRow(Seq("Total", "", allTime, allInfer))
    println("Finished all tests. Total Time: " + allTime + " ms" + " Total Infer: " + allInfer)
    writer.close()
  }

  @Test
  def evaluationInferGQL(): Unit = {
    implicit val db: VirtualMemGraphDB = new VirtualMemGraphDB
    initDB(200)
    evaluateQuery(inferGQL_queries.drop(1), outPath+"[Result]@inferGQL.csv", db = db)
    DBWriter.db2csv(outPath+"[DB]inferGQL")
  }

  @Test // with cache
  def evaluationInferGQL_cache(): Unit = {
    val cache = new LRUCache[CacheKey, CacheValue](Int.MaxValue) // unlimited cache
    val db = new VirtualMemGraphDBWithCache(cache)
    initDB(200)(db)
    evaluateQuery(inferGQL_queries.drop(1), outPath+"[Result]@inferGQL+cache.csv", db = db)
    DBWriter.putCacheInto(cache)(db)
    DBWriter.db2csv(outPath+"[DB]inferGQL+cache")(db)
  }

  @Test // with optimization
  def evaluationInferGQL_opt(): Unit = {
    implicit val db: VirtualMemGraphDB = new VirtualMemGraphDB
    initDB(200)
    evaluateQuery(inferGQL_queries.drop(1), outPath+"[Result]@inferGQL+opt.csv", db = db)
    DBWriter.db2csv(outPath+"[DB]inferGQL+opt")
  }

  @Test // with cache and optimization
  def evaluationInferGQL_cache_opt(): Unit = {
    val cache = new LRUCache[CacheKey, CacheValue](Int.MaxValue) // unlimited cache
    val db = new VirtualMemGraphDBWithCache(cache)
    initDB(200)(db)
    evaluateQuery(inferGQL_queries.drop(1), outPath+"[Result]@inferGQL+cache+opt.csv", db = db)
    DBWriter.putCacheInto(cache)(db)
    DBWriter.db2csv(outPath+"[DB]inferGQL+cache+opt")(db)
  }

  @Test
  def evaluationUDF(): Unit = {
    implicit val db: VirtualMemGraphDB = new VirtualMemGraphDB
    initDB(200)
    evaluateQuery(udf_queries, outPath+"[Result]@udf.csv", db = db)
    DBWriter.db2csv(outPath+"[DB]udf")
  }

  @Test
  def evaluationPre(): Unit = {
    implicit val db: VirtualMemGraphDB = new VirtualMemGraphDB
    initDB(200)
    evaluateQuery(pre_queries, outPath+"[Result]@pre.csv", db = db, profile = true)
    DBWriter.db2csv(outPath+"[DB]pre")
  }

}


