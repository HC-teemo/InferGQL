package org.grapheco.infergql.evalcache

import scala.util.Random

object ZipfWorkloadBuilder {

  def zipfProbs(n: Int, theta: Double): Array[Double] = {
    val w = Array.tabulate(n)(i => 1.0 / math.pow(i + 1, theta))
    val s = w.sum
    w.map(_ / s)
  }

  def sampleIndex(cdf: Array[Double], rnd: Random): Int = {
    val x = rnd.nextDouble()
    var lo = 0; var hi = cdf.length - 1
    while (lo < hi) {
      val mid = (lo + hi) >>> 1
      if (cdf(mid) >= x) hi = mid else lo = mid + 1
    }
    lo
  }

  def buildZipfImageLevel(
                           numImages: Int,
                           totalRequests: Int,
                           theta: Double = 0.9,
                           rnd: Random = new Random(42),
                         ): Seq[(Int, Int)] = {

    val probs = zipfProbs(numImages, theta)
    val cdf = probs.scanLeft(0.0)(_ + _).tail
    (0 until totalRequests).map { t =>
      val img = sampleIndex(cdf, rnd)
      (img, Random.nextInt(10))
    }
  }

}
