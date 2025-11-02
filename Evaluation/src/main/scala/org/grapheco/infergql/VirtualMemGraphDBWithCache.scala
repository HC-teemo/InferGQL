package org.grapheco.infergql

import org.grapheco.lynx.infer.cache.core.CachePolicy
import org.grapheco.lynx.infer.cache.depgraph.DepGraph
import org.grapheco.lynx.infer.cache.{CacheKey, CacheValue, DefaultInferCache, InferCache}
import org.grapheco.lynx.infer.{Condition, InferAdviser, InferEngine, RemoteInferAdviser}
import org.grapheco.lynx.runner.CypherRunner

class VirtualMemGraphDBWithCache(val cache: CachePolicy[CacheKey, CacheValue]) extends VirtualMemGraphDB {

  val dependencyGraph: DepGraph = DepGraph.empty

  implicit val _inferCache: InferCache =  new DefaultInferCache(cache, dependencyGraph)

  override val runner: CypherRunner = new CypherRunner(graphModel = model) {
    val adviser: InferAdviser = RemoteInferAdviser()
      .addInfer(Condition(relType = Seq("contains")), new CacheContainsInfer)
      .addInfer(Condition(), new CacheShapeInfer)
      .addInfers(Seq("color", "material", "size", "shape")
        .map(prop => Condition(nodeProps = Seq(prop)) -> new CachePropsInfer(prop)).toMap)

    override protected lazy val inferCache: InferCache = _inferCache

    override protected lazy val inferEngine: InferEngine = InferEngine.remote.withAdviser(adviser)

  }
}
