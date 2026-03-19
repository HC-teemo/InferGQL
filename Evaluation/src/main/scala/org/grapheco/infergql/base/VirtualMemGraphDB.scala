package org.grapheco.infergql.base

import org.grapheco.infergql.udfs.{GoldInferFunctions, InferFunctions}
import org.grapheco.lynx.infer.{Condition, InferAdviser, InferEngine, RemoteInferAdviser}
import org.grapheco.lynx.runner.CypherRunner

class VirtualMemGraphDB extends MemGraphDB {
  override val runner: CypherRunner = new CypherRunner(graphModel = model) {
//    procedures.registerAnnotatedClass(classOf[InferFunctions])
    procedures.registerAnnotatedClass(classOf[GoldInferFunctions])

    val adviser: InferAdviser = RemoteInferAdviser()
      .addInfer(Condition(relType = Seq("contains")), ContainsInfer)
      .addInfer(Condition(nodeProps = Seq("color")), ColorInfer)
      .addInfer(Condition(nodeProps = Seq("material")), MaterialInfer)
      .addInfer(Condition(nodeProps = Seq("shape")), PropertyInfer("shape"))
      .addInfer(Condition(relType = Seq("hasSentiment")), SentimentInfer)
      .addInfer(Condition(relType = Seq("hasGenre")), GenreInfer)
      .addInfer(Condition(), ShapeInfer)

    override protected lazy val inferEngine: InferEngine = InferEngine.remote.withAdviser(adviser)
  }


}


