package org.grapheco.infergql.evalcache

import com.github.tototoshi.csv.{CSVReader, CSVWriter}
import org.grapheco.infergql.base.{GoldVirtualCacheMemGraphDB, VirtualMemGraphDBWithCache}
import org.grapheco.infergql.evalcache.CacheQueryGenerator.QueryGenerator
import org.grapheco.infergql.helper.{ClevrHelper, ClevrQuestion}
import org.grapheco.lynx.infer.cache.core.CachePolicy
import org.grapheco.lynx.infer.cache.core.NoneInferCache.{CacheKey, CacheValue}
import org.grapheco.lynx.infer.cache.policy.{LCACache, LFUCache, LRUCache, RandomCache}
import org.junit.jupiter.api.{DynamicTest, Test, TestFactory}

import java.io.File
import scala.collection.JavaConverters.asJavaCollectionConverter

class GoldCacheClevr1000 extends ClevrHelper {
  val CAP =  100
//  val cache = new LDCECache[CacheKey, CacheValue](CAP, candidateK = 10, Wc = 1, Wf = 1, Wt = 1)
  val cache = new LRUCache[CacheKey, CacheValue](CAP)
//  val cache = new LFUCache[CacheKey, CacheValue](CAP)
//  val cache = new RandomCache[CacheKey, CacheValue](CAP)
  implicit val cacheDB: VirtualMemGraphDBWithCache = new VirtualMemGraphDBWithCache(cache)

  val qmap = questions.map(q => q.question_index -> q).toMap

  def getZipQuestions(numImages: Int, totalRequests: Int, theta: Double = 0.9): List[ClevrQuestion] = {
    // if exist file (numImages_totalRequests_theta.csv), read from file
    val filePath = s"datasets/zipf_${numImages}_${totalRequests}_$theta.csv"
    if ( new File(filePath).exists()) {
      println("Reading zipf questions from file...")
      val reader = CSVReader.open(filePath)
      val qids = reader.all().flatten.map(_.toInt)
      reader.close()
      qids.map(qmap)
    } else {
      // else generate and write to file
      println("Generating zipf questions...")
//      val qids = ZipfWorkloadBuilder.buildZipfImageLevel(numImages = numImages, totalRequests = totalRequests, theta = theta)
//        .map(k => k._1 * 10 + k._2).toList
      val generator = new QueryGenerator(
        numImages = numImages,
        queriesPerImage = 1,
        theta = theta,
        burstProbability = 0.3,
        burstSize = 5,
        burstTimeInterval = 10,
        normalTimeInterval = 50,
        spatialLocalityRange = 1
      )
      val rnd = new scala.util.Random(42)
      val qids = generator.generateQueries(totalRequests).map(q => q.imageId*10 + rnd.nextInt(10))
      val writer = CSVWriter.open(filePath)
      qids.foreach { qid =>
        writer.writeRow(List(qid))
      }
      writer.close()
      qids.map(qmap)
    }
  }

  private def cacheEvaluationRunner(
                             cacheName: String,
                             capacity: Int,
                             kNumber: Double,
                             W: (Double, Double, Double),
                             theta: Double,
                             numImages:Int = 100,
                             totalRequests:Int = 1000,
                             useDepGraph: Boolean = false
                           ): Seq[String] = {
    val cache: Option[CachePolicy[CacheKey, CacheValue]] = cacheName match {
      case "LRU" => Some(new LRUCache[CacheKey, CacheValue](capacity))
      case "LFU" => Some(new LFUCache[CacheKey, CacheValue](capacity))
      case "Random" => Some(new RandomCache[CacheKey, CacheValue](capacity))
      case "LCA" => Some(new LCACache[CacheKey, CacheValue](capacity, candidateK = kNumber, alpha = W._1, beta = W._2))
      case "None" => None
      case "INF" => Some(new RandomCache[CacheKey, CacheValue](Int.MaxValue))
    }
    val db = new GoldVirtualCacheMemGraphDB(cache, useDepGraph = useDepGraph)
    val out = s"results/cache/${cache.map(_.name).getOrElse("None")}-${capacity}-${theta}${if (useDepGraph) "-DG" else ""}.csv"
    val writer = CSVWriter.open(out)
    var num = 0
    val all = totalRequests
    initDB(1000)(db)
    val time0 = System.currentTimeMillis()
    val shuffled = getZipQuestions(numImages = numImages, totalRequests = totalRequests, theta = theta)
    writer.writeRow(Seq("image_index","question_index", "template_filename", "correct", "time_ms", "cache_size"))
    shuffled.foreach { question =>
      question.eval(Option(writer), Seq(cache.map(_.size.toString).getOrElse("0")))(db)
      num += 1
      if (num % 100 == 0) println(s"[$num/$all]")
    }
    val m = db._inferCache.metrics
    Seq(cache.map(_.name).getOrElse("None"), capacity.toString, theta.toString,
      (System.currentTimeMillis() - time0).toString,
      m.hitRatio.toString,
      m.weightedHitRatio.toString,
      m.gets.toString,
      m.hits.toString,
      m.computeCost.toString,
      m.hitCost.toString,
      m.invalidations.toString,
      m.evictions.toString,
      m.evictionsCost.toString
    )
  }

  @Test
  def cacheEvaluation(): Unit = {
//    val theta = List(0.7)
//    val capacity = List(100, 999999)
    val theta = List(0.9, 0.7, 0.5)
    val capacity = List(10, 20, 30, 40, 50)
    val capBase = 33

    val caches = List("LRU", "LFU", "Random", "LCA", "None", "INF")
    val tests = for {
      cache <- caches
      cap <- capacity
      t <- theta
    } yield (cache, cap, t)
    val writer = CSVWriter.open("results/cache/cache_evaluation.csv", append = true)
    writer.writeRow("cache_name,capacity,theta,time,hitRatio,weightedHR,gets,hits,computeCost,hitCost,invalidations,evictions,evictionsCost".split(","))
    tests.foreach { case (cache, cap, t) =>
      val result = cacheEvaluationRunner(cache,
        cap*capBase,
        kNumber = 0.1,
        W = (0.5, 0.5, 0),
        theta = t)
      println(result.mkString(","))
      writer.writeRow(result)
    }
    writer.close()
  }

  /**
   * RQ 2.2 Effect of Weight Parameters
   */
  @Test
  def testWeight(): Unit = {
    // 50,0.7,9823,0.4859154929577465
    val weight = List(0.1, 0.2, 0.3, 0.4, 0.5)
    val cap = 330
    // make combinations
    val ws = for {
      w1 <- weight
      w2 <- weight
    } yield (w1, w2, 0.0)
    val writer = CSVWriter.open("results/cache/cache_evaluation_weight.csv")
    writer.writeRow("a,b,cache_name,capacity,theta,time,hitRatio,weightedHR,gets,hits,computeCost,hitCost,invalidations,evictions,evictionsCost".split(","))
    ws.foreach{ w =>
      val result = cacheEvaluationRunner("LCA", cap,
        kNumber = 0.1,
        W = w,
        theta = 0.7, numImages = 100, totalRequests = 1000)
      println(result.mkString(","))
      writer.writeRow(Seq(w._1, w._2)++result)
    }
    writer.close()
  }

  /**
   * RQ 2.3 Effect of K
   */
  @Test
  def testK(): Unit = {
    // 50,0.7,9823,0.4859154929577465
    val cap = 330
    val ks = List(0.05, 0.1, 0.15, 0.2, 0.25, 0.3, 0.35, 0.4)
//    val k = List(0.1, 0.3, 0.5, 0.7, 0.9)

    // make combinations
    val writer = CSVWriter.open("results/cache/cache_evaluation_k.csv")
    writer.writeRow("k,cache_name,capacity,theta,time,hitRatio,weightedHR,gets,hits,computeCost,hitCost,invalidations,evictions,evictionsCost".split(","))
    ks.foreach{ k =>
      val result = cacheEvaluationRunner("LCA", cap,
        kNumber = k,
        W = (0.5, 0.4, 0.0),
        theta = 0.7, numImages = 100, totalRequests = 1000)
      println(result.mkString(","))
      writer.writeRow(Seq(k)++result)
    }
    writer.close()
  }

  @Test
  def singleTemp(): Unit = {
    val cap = 660
    val k = 0.1
    val w = (0.2, 0.5, 0.0)
    // make combinations
    val writer = CSVWriter.open("results/cache/cache_evaluation_temp.csv", append = true)
    writer.writeRow("k,a,b,cache_name,capacity,theta,time,hitRatio,weightedHR,gets,hits,computeCost,hitCost,invalidations,evictions,evictionsCost".split(","))
    val result = cacheEvaluationRunner("LFU", cap,
      kNumber = k,
      W = w,
      theta = 0.7, numImages = 100, totalRequests = 1000)
    println(result.mkString(","))
    writer.writeRow(Seq(k, w._1, w._2)++result)
    writer.close()
  }


  /*
    RQ 3.1 Effect of Dep Graph
   */
  @Test
  def testDepGraph(): Unit = {
    val cap = 660
    val w = (0.5, 0.4, 0.0)
    val policy = List("LRU", "LFU", "Random", "LCA")
    // make combinations
    val writer = CSVWriter.open("results/cache/cache_evaluation_depgraph.csv")
    writer.writeRow("useDepGraph,cache_name,capacity,theta,time,hitRatio,weightedHR,gets,hits,computeCost,hitCost,invalidations,evictions,evictionsCost".split(","))
    val test = for {
      p <- policy
      dg <- Seq(true, false)
    } yield (p, dg)
    test.foreach{ case (policy, useDepGraph) =>
      val result = cacheEvaluationRunner(policy, cap,
        kNumber = 0.1,
        W = w,
        theta = 0.7, numImages = 100, totalRequests = 1000, useDepGraph = useDepGraph)
      println(result.mkString(","))
      writer.writeRow(Seq(useDepGraph)++result)
    }
    writer.close()
  }


  @Test
  def multiTest(): Unit = {
    testWeight()
    testK()
  }


  @Test
  def debugTempTest(): Unit = {
    cacheEvaluationRunner("LFU", 66,
      kNumber = 6,
      W = (0.5,0.5,0),
      theta = 0.7,
      numImages = 10,
      totalRequests = 50,
      useDepGraph = true)
  }
}
