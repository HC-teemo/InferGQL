package org.grapheco.infergql.base

import org.grapheco.lynx.infer.cache.core.NoneInferCache.{CacheKey, CacheValue}
import org.grapheco.lynx.infer.cache.core.{CachePolicy, DefaultInferCache, InferCache}
import org.grapheco.lynx.infer.{Condition, InferAdviser, InferEngine, RemoteInferAdviser}
import org.grapheco.lynx.runner.CypherRunner

class VirtualMemGraphDBWithCache(val cache: CachePolicy[CacheKey, CacheValue]) extends VirtualMemGraphDB {

  implicit val _inferCache: InferCache =  new DefaultInferCache(cache)

  override val runner: CypherRunner = new CypherRunner(graphModel = model) {
    val adviser: InferAdviser = RemoteInferAdviser()
      .addInfer(Condition(relType = Seq("contains")), new GoldExpandCache())
      .addInfer(Condition(), new GoldLabelCache())
      .addInfers(Seq("color", "material", "size", "shape")
        .map(prop => Condition(nodeProps = Seq(prop)) -> new GoldPropsCache(prop)).toMap)
      .addInfers(
        Seq("front", "behind", "left", "right")
          .map(relType => Condition(relType = Seq(relType)) -> GoldLink).toMap
      )

    override protected lazy val inferCache: InferCache = _inferCache

    override protected lazy val inferEngine: InferEngine = InferEngine.remote.withAdviser(adviser)

  }
}
