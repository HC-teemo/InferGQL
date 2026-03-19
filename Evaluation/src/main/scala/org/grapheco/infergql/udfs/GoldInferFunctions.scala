package org.grapheco.infergql.udfs

import org.grapheco.infergql.base.ContainsInfer.{bbox2list, cropImage}
import org.grapheco.infergql.base.GoldProps.data
import org.grapheco.infergql.base.{Clients, GoldData, GoldLabel, ShapeInfer, TestId, TestRelationship, VTNode}
import org.grapheco.lynx.func.LynxProcedure
import org.grapheco.lynx.infer.{CatLynxValue, ProbLynxValue}
import org.grapheco.lynx.types.LynxValue
import org.grapheco.lynx.types.composite.{LynxList, LynxMap}
import org.grapheco.lynx.types.property.{LynxBoolean, LynxFloat, LynxInteger, LynxNull, LynxString}
import org.grapheco.lynx.types.structural.{LynxPropertyKey, LynxRelationshipType}

import java.io.File
import scala.collection.JavaConverters.asScalaBufferConverter

class GoldInferFunctions {

  @LynxProcedure(name = "UDF.clip")
  def clip(path: LynxString, property: LynxString): LynxValue = {
    val id: Int =  path.v.toInt
    val obj = data(id)
    return property.v match {
      case "material" => LynxString(obj.material)
      case "size" => LynxString(obj.size)
      case "color" => LynxString(obj.color)
      case "shape" => LynxString(obj.shape)
      case _ => LynxNull
    }
  }

  @LynxProcedure(name = "UDF.objects")
  def objects(path: LynxString): LynxList = {
    val image_index: Int = path.v.split("/").last.substring(10,16).toInt
    val out = GoldData.contains.getOrElse(image_index, List.empty)
      .map { o =>
        LynxMap(Map(
          "file" -> LynxString(o.toString),
          "area" -> LynxInteger(o),
          "bbox" -> LynxList(List(LynxInteger(o)))
        ))
      }
    LynxList(out)
  }

  @LynxProcedure(name = "UDF.direction")
  def direction(bbox1: LynxList, bbox2: LynxList): LynxList = {
    val id1 = bbox1.value.head.asInstanceOf[LynxInteger].value.toInt
    val id2 = bbox2.value.head.asInstanceOf[LynxInteger].value.toInt
    val obj = data(id1)
    LynxList((obj.behind.contains(id2) -> "behind" ::
      obj.front.contains(id2) -> "front" ::
      obj.left.contains(id2) -> "left" ::
      obj.right.contains(id2) -> "right" :: Nil)
      .filter(_._1).map(_._2).map(LynxString))
  }


}

