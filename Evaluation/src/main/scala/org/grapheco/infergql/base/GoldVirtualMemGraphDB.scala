package org.grapheco.infergql.base

import org.grapheco.infergql.udfs.GoldInferFunctions
import org.grapheco.lynx.infer.{Condition, InferAdviser, InferEngine, RemoteInferAdviser}
import org.grapheco.lynx.runner.CypherRunner

class GoldVirtualMemGraphDB extends VirtualMemGraphDB {
  override val runner: CypherRunner = new CypherRunner(graphModel = model) {
    procedures.registerAnnotatedClass(classOf[GoldInferFunctions])

    val adviser: InferAdviser = RemoteInferAdviser()
      .addInfer(Condition(relType = Seq("contains")), GoldExpand)
      .addInfer(Condition(), GoldLabel)
      .addInfers(Seq("color", "material", "size", "shape")
        .map(prop => Condition(nodeProps = Seq(prop)) -> GoldProps).toMap)
      .addInfers(
        Seq("front", "behind", "left", "right")
          .map(relType => Condition(relType = Seq(relType)) -> GoldLink).toMap)

    override protected lazy val inferEngine: InferEngine = InferEngine.remote.withAdviser(adviser)
  }


}
