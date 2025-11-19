package org.grapheco.infergql.evalgql

import com.github.tototoshi.csv.{CSVReader, CSVWriter}
import org.grapheco.infergql._
import org.grapheco.infergql.base.{Clients, TestId, TestRelationship, VirtualMemGraphDB, VirtualMemGraphDBWithCache}
import org.grapheco.lynx.infer.cache.core.NoneInferCache.{CacheKey, CacheValue}
import org.grapheco.lynx.infer.cache.policy.LRUCache
import org.grapheco.lynx.types.structural.{LynxNodeLabel, LynxPropertyKey, LynxRelationshipType}
import org.junit.jupiter.api.Test

import java.io.File

class IMDBEvaluation {

  val queries = new File("queries/IMDB").listFiles()
    .filterNot(_.getName.startsWith("."))
    .sortBy(_.getName).toList
    .map{f =>
      val s = scala.io.Source.fromFile(f)
      val t = s.getLines().mkString("\n")
      s.close()
      f.getName -> t
    }

  val outPath = "results/IMDB/"

  private def inferGQL_queries: List[(String, String)] = queries.filter(_._1.startsWith("inferGQL"))

  private def udf_queries: List[(String, String)] = queries.filter(_._1.startsWith("udf"))

  private def pre_queries: List[(String, String)] = queries.filter(_._1.startsWith("pre"))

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

  def initDB(i: Int = 1000)(implicit db: VirtualMemGraphDB): Unit = {
    // read csv files from 'Evaluation/datasets/IMDB/genre.csv'
    val genres = CSVReader.open(new File("datasets/IMDB/genre.csv")).all().drop(1)
    val actors = CSVReader.open(new File("datasets/IMDB/actors.csv")).all().drop(1)
    val directors = CSVReader.open(new File("datasets/IMDB/directors.csv")).all().drop(1)
    // load genres
    genres.map(_.head).foreach { g =>db.runner.run("CREATE (:Genre {name: $g})", Map("g" -> g)) }
    // load actors
    actors.map(_.head).foreach { a =>db.runner.run("CREATE (:Actor {name: $a})", Map("a" -> a)) }
    // load directors
    directors.map(_.head).foreach { d =>db.runner.run(s"CREATE (:Director {name: '$d'})", Map.empty) }
    val movies = CSVReader.open(new File("datasets/IMDB/imdb_top_1000.csv")).allWithHeaders()
    movies.take(i).foreach{ props =>
      db.runner.run(
        """
          |CREATE (m:Movie {
          | title: $Series_Title,
          | year: toInt($Released_Year),
          | rating: toFloat($IMDB_Rating),
          | overview: $Overview,
          | director: $Director,
          | star1: $Star1,
          | star2: $Star2,
          | star3: $Star3,
          | star4: $Star4
          |})
          |""".stripMargin, props )
    }
    // create relationships
    val actorsMap = db.all_nodes.values.collect{
      case n if n.labels.contains(LynxNodeLabel("Actor")) =>
        n.property(LynxPropertyKey("name")).get.value.toString -> n.id
    }.toMap
    val directorsMap = db.all_nodes.values.collect{
      case n if n.labels.contains(LynxNodeLabel("Director")) =>
        n.property(LynxPropertyKey("name")).get.value.toString -> n.id
    }.toMap
    var relId = 0
    db.all_nodes.values.filter(_.labels.contains(LynxNodeLabel("Movie"))).foreach { m =>
      val directorName = m.property(LynxPropertyKey("director")).get.value.toString
      directorsMap.get(directorName).foreach { dId =>
        db.all_rels.put(
          TestId(relId),
          TestRelationship(
            TestId(relId),
            dId,
            m.id,
            Some(LynxRelationshipType("directed")),
            Map.empty
          )
        )
        relId += 1
      }
      (1 to 4).foreach { i =>
        val starName = m.property(LynxPropertyKey(s"star$i")).get.value.toString
        actorsMap.get(starName).foreach { aId =>
          db.all_rels.put(
            TestId(relId),
            TestRelationship(
              TestId(relId),
              aId,
              m.id,
              Some(LynxRelationshipType("acted")),
              Map.empty
            )
          )
          relId += 1
        }
      }
    }
  }

  @Test
  def rpcTest(): Unit = {
    val client = Clients.client
    client.test("1")
    client.textClassify("Once again Mr. Costner has dragged out a movie for far longer than necessary. Aside from the terrific sea rescue sequences, of which there are very few I just did not care about any of the characters. Most of us have ghosts in the closet, and Costner's character are realized early on, and then forgotten until much later, by which time I did not care. The character we should really care about is a very cocky, overconfident Ashton Kutcher. The problem is he comes off as kid who thinks he's better than anyone else around him and shows no signs of a cluttered closet. His only obstacle appears to be winning over Costner. Finally when we are well past the half way point of this stinker, Costner tells us all about Kutcher's ghosts. We are told why Kutcher is driven to be the best with no prior inkling or foreshadowing. No magic here, it was all I could do to keep from turning it off an hour in.", List("positive", "negative")).foreach(println(_))
  }

  @Test
  def initTest(): Unit = {
    implicit val db: VirtualMemGraphDB = new VirtualMemGraphDB
    initDB(1000)
    println("Nodes:")
    db.all_nodes.values.foreach(println(_))
    println("Rels:")
    db.all_rels.values.foreach(println(_))
  }

  @Test
  def temp(): Unit = {
    val db: VirtualMemGraphDB = new VirtualMemGraphDB
    initDB(1000)(db)
    db.runner.run(
      """
        |MATCH (m:Movie)  //33
        |WHERE m.rating > 8
        |RETURN collect(m.id)
        |""".stripMargin, Map.empty).show()
    db.runner.run(
      """
        |MATCH (d:Director {name: 'Lana Wachowski'})-[:directed]->(m:Movie) //1(1)
        |RETURN collect(m.id)
        |""".stripMargin, Map.empty).show()
    db.runner.run(
      """
        |MATCH (actor:Person {name: 'Keanu Reeves'})-[:acted]->(movie:Movie) //1(1)
        |RETURN collect(movie.id)
        |""".stripMargin, Map.empty).show()
    db.runner.run(
      """
        |MATCH (d:Director {name: 'Christopher Nolan'})-[:directed]->(m:Movie) //8(3)
        |RETURN collect(m.id)
        |""".stripMargin, Map.empty).show()
    db.runner.run(
      """
        |MATCH (m:Movie) // 34， 4
        |WHERE m.year >= 1998 AND m.year < 2000 //
        |RETURN collect(m.id)
        |""".stripMargin, Map.empty).show()
  }

  @Test
  def evaluationInferGQL(): Unit = {
    implicit val db: VirtualMemGraphDB = new VirtualMemGraphDB
    initDB(1000)
    evaluateQuery(inferGQL_queries.drop(1), outPath+"[Result]@inferGQL.csv", db = db)
    DBWriter.db2csv(outPath+"[DB]inferGQL")
  }

  @Test // with cache
  def evaluationInferGQL_cache(): Unit = {
    val cache = new LRUCache[CacheKey, CacheValue](Int.MaxValue) // unlimited cache
    val db = new VirtualMemGraphDBWithCache(cache)
    initDB(1000)(db)
    evaluateQuery(inferGQL_queries.drop(1), outPath+"[Result]@inferGQL+cache.csv", db = db)
    DBWriter.putCacheInto(cache)(db)
    DBWriter.db2csv(outPath+"[DB]inferGQL+cache")(db)
  }

  @Test
  def evaluationUDF(): Unit = {
    implicit val db: VirtualMemGraphDB = new VirtualMemGraphDB
    initDB(1000)
    evaluateQuery(udf_queries, outPath+"[Result]@udf.csv", db = db)
    DBWriter.db2csv(outPath+"[DB]udf")
  }

  @Test
  def evaluationPre(): Unit = {
    implicit val db: VirtualMemGraphDB = new VirtualMemGraphDB
    initDB(1000)
    evaluateQuery(pre_queries, outPath+"[Result]@pre.csv", db = db, profile = true)
    DBWriter.db2csv(outPath+"[DB]pre")
  }
}


