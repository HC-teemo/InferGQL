package org.grapheco.infergql.base

import org.grapheco.lynx.infer.cache.core.NoneInferCache.{CacheKey, CacheValue}
import org.grapheco.lynx.infer.cache.core.{CachePolicy, DefaultInferCache, Dep, InferCache}
import org.grapheco.lynx.infer.{Condition, InferAdviser, InferEngine, RemoteInferAdviser}
import org.grapheco.lynx.runner.CypherRunner

class GoldVirtualCacheMemGraphDB(val cache: Option[CachePolicy[CacheKey, CacheValue]], val useDepGraph: Boolean = false) extends VirtualMemGraphDB {

  implicit val _inferCache: InferCache =  InferCache(cache, useDepGraph)

  override val runner: CypherRunner = new CypherRunner(graphModel = model) {
    val adviser: InferAdviser = RemoteInferAdviser()
      .addInfer(Condition(relType = Seq("contains")), new GoldExpandCache)
      .addInfer(Condition(), new GoldLabelCache)
      .addInfers(
        Seq("front", "behind", "left", "right")
          .map(relType => Condition(relType = Seq(relType)) -> GoldLink).toMap
      )
      .addInfers(
        Seq("color", "material", "size")
          .map(prop => Condition(nodeProps = Seq(prop)) -> new GoldPropsCache(prop)).toMap
      )

    {
      val allDepNode = Dep._dep.toList.sortBy(_._2).reverse
      val expand = allDepNode.head._1
      Dep._depGraph.put(expand, allDepNode.drop(1).map(_._1).toSet)
    }

    override protected lazy val inferCache: InferCache = _inferCache

    override protected lazy val inferEngine: InferEngine = InferEngine.remote.withAdviser(adviser)

  }
}
