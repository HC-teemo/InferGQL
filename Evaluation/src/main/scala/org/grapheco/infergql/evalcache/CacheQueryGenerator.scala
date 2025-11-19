package org.grapheco.infergql.evalcache

import scala.util.Random
import scala.math._

object CacheQueryGenerator {

  class ZipfGenerator(n: Int, theta: Double = 1.0) {
    private val random = new Random()
    private val zetaN: Double = (1 to n).map(i => 1.0 / pow(i, theta)).sum

    def next(): Int = {
      val u = random.nextDouble()
      var sum = 0.0
      for (i <- 1 to n) {
        sum += 1.0 / pow(i, theta) / zetaN
        if (sum >= u) return i
      }
      n
    }

    // 获取theta值
    def getTheta: Double = theta
  }

  class QueryGenerator(
                        numImages: Int = 100,
                        queriesPerImage: Int = 10,
                        theta: Double = 1.0,                    // ⭐ Zipf的theta参数
                        burstProbability: Double = 0.3,         // 时间局部性：burst概率
                        burstSize: Int = 5,                     // 时间局部性：burst大小
                        burstTimeInterval: Int = 10,            // 时间局部性：burst内时间间隔
                        normalTimeInterval: Int = 50,           // 正常查询时间间隔
                        spatialLocalityRange: Int = 1           // 空间局部性：邻近范围
                      ) {

    private val totalQueries = numImages * queriesPerImage
    private val zipfGen = new ZipfGenerator(totalQueries, theta)
    private val random = new Random()

    def queryIdToImageAndQuery(queryId: Int): (Int, Int) = {
      val imageId = queryId / queriesPerImage
      val queryInImage = queryId % queriesPerImage
      (imageId, queryInImage)
    }

    def generateQueries(numQueries: Int): List[Query] = {
      var queries = List[Query]()
      var timestamp = 0L
      var i = 0

      while (i < numQueries) {
        if (random.nextDouble() < burstProbability && i + burstSize < numQueries) {
          // Burst模式（时间局部性）
          val hotQueryId = zipfGen.next() - 1

          for (j <- 0 until burstSize if i < numQueries) {
            // 空间局部性：访问邻近查询
            val offset = random.nextInt(2 * spatialLocalityRange + 1) - spatialLocalityRange
            val burstQueryId = (hotQueryId + offset).max(0).min(totalQueries - 1)
            val (bImageId, bQueryId) = queryIdToImageAndQuery(burstQueryId)

            queries = queries :+ Query(
              id = bImageId * 10 + bQueryId,
              imageId = bImageId,
              queryId = bQueryId,
              timestamp = timestamp
            )

            timestamp += random.nextInt(burstTimeInterval) + 1
            i += 1
          }
        } else {
          // 正常Zipf分布查询
          val queryId = zipfGen.next() - 1
          val (imageId, queryInImage) = queryIdToImageAndQuery(queryId)

          queries = queries :+ Query(
            id = imageId * 10 + queryInImage,
            imageId = imageId,
            queryId = queryInImage,
            timestamp = timestamp
          )

          timestamp += random.nextInt(normalTimeInterval) + 10
          i += 1
        }
      }

      queries
    }

    def generateStatistics(queries: List[Query]): Unit = {
      println(s"=== 配置参数 ===")
      println(f"Theta (θ): $theta%.2f")
      println(f"总查询数: ${queries.length}")
      println(f"查询空间大小: $totalQueries (${numImages}图片 × ${queriesPerImage}查询)")

      val frequencyMap = queries.groupBy(_.id).mapValues(_.length)
      val topK = frequencyMap.toList.sortBy(-_._2).take(10)

      println("\n=== 频率分布 (Top 10) ===")
      topK.zipWithIndex.foreach { case ((id, count), rank) =>
        val imageId = id / 10
        val queryId = id % 10
        val percentage = count * 100.0 / queries.length
        println(f"${rank+1}%2d. 查询ID: $id%4d (图片: $imageId%3d, 查询: $queryId%2d) - $count%5d次 ($percentage%5.2f%%)")
      }

      // 计算访问集中度
      val top10Percentage = topK.map(_._2).sum * 100.0 / queries.length
      val top20Percentage = frequencyMap.toList.sortBy(-_._2).take(20).map(_._2).sum * 100.0 / queries.length

      println(f"\n=== 访问集中度 ===")
      println(f"Top 10查询占比: $top10Percentage%.2f%%")
      println(f"Top 20查询占比: $top20Percentage%.2f%%")

      // 时间局部性
      val windowSize = 10
      val timeWindows = queries.sliding(windowSize).toList
      val uniqueInWindows = timeWindows.map(window => window.map(_.id).distinct.length)
      val avgUnique = uniqueInWindows.sum.toDouble / uniqueInWindows.length

      println(f"\n=== 时间局部性 ===")
      println(f"窗口大小: $windowSize")
      println(f"平均唯一查询数: $avgUnique%.2f / $windowSize")
      println(f"重复率: ${(1 - avgUnique/windowSize) * 100}%.2f%%")
    }
  }

  case class Query(id: Int, imageId: Int, queryId: Int, timestamp: Long)

  def main(args: Array[String]): Unit = {
    println("=== 缓存查询序列生成器 ===\n")

    // 测试不同的theta值
    val thetaValues = List(0.6, 0.8, 1.0)

    thetaValues.foreach { theta =>
      println(s"\n${"="*60}")
      println(s"测试 Theta = $theta")
      println("="*60)

      val generator = new QueryGenerator(
        numImages = 10,
        queriesPerImage = 1,
        theta = theta,                    // ⭐ 关键参数
        burstProbability = 0.3,
        burstSize = 5,
        burstTimeInterval = 10,
        normalTimeInterval = 50,
        spatialLocalityRange = 1
      )

      val queries = generator.generateQueries(500)
      generator.generateStatistics(queries)
    }
  }
}

