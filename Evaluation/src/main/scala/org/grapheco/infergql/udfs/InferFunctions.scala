package org.grapheco.infergql.udfs

import org.grapheco.infergql.base.ContainsInfer.{bbox2list, cropImage}
import org.grapheco.infergql.base.{Clients, ShapeInfer, TestId, TestRelationship, VTNode}
import org.grapheco.lynx.func.LynxProcedure
import org.grapheco.lynx.infer.{CatLynxValue, ProbLynxValue}
import org.grapheco.lynx.types.LynxValue
import org.grapheco.lynx.types.composite.{LynxList, LynxMap}
import org.grapheco.lynx.types.property.{LynxBoolean, LynxFloat, LynxInteger, LynxNull, LynxString}
import org.grapheco.lynx.types.structural.{LynxPropertyKey, LynxRelationshipType}

import java.io.File
import scala.collection.JavaConverters.asScalaBufferConverter

class InferFunctions {

  @LynxProcedure(name = "UDF.clip")
  def clip(path: LynxString, property: LynxString): LynxValue = {
    val file: File = try {
      new File(path.value)
    } catch {
      case e: Exception => throw new RuntimeException("file path is invalid")
    }
    Clients.client.classify(file, property.value).map{ result =>
      result.getLabelsList.asScala.head.getLabel
    }.map(LynxString).getOrElse(LynxNull)
  }

  @LynxProcedure(name = "UDF.objects")
  def objects(path: LynxString): LynxList = {
    val file: File = try {
      new File(path.value)
    } catch {
      case e: Exception => throw new RuntimeException("file path is invalid")
    }

    val maybeResult = Clients.client.segment(file).toOption
    val out = maybeResult.map { results =>
      results.map { mask =>
        val str = s"cache/${System.currentTimeMillis()}.png"
        cropImage(file.getAbsolutePath, mask.getBbox, List.empty, str)
        LynxMap(Map(
          "file" -> LynxString(str),
          "area" -> LynxInteger(mask.getArea),
          "bbox" -> LynxList(mask.getBbox.map(LynxValue.apply))
        ))
      }
    }
    LynxList(out.getOrElse(Seq.empty).toList)
  }

  @LynxProcedure(name = "UDF.textAnalyze")
  def textAnalyze(text: LynxString, label: List[LynxString]): LynxValue = {
    Clients.client.textClassify(text.v, label.map(_.v)).map{ result =>
      result.getLabelsList.asScala.head.getLabel
    }.map(LynxString).getOrElse(LynxNull)
  }

  @LynxProcedure(name = "UDF.size")
  def size(bbox: LynxList): LynxString = {
    val box = bbox.value.map {
      case LynxInteger(i) => i.toDouble
      case LynxFloat(f)   => f
      case _              => throw new RuntimeException("bbox should be a list of numbers")
    }
    if (box.size != 4) throw new RuntimeException("bbox should have 4 elements")
    val size_threshold = 20
    val centerY = box(1) + box(3) / 2
    if (box(2)*box(3) / centerY > size_threshold) LynxString("large")
    else LynxString("small")
  }
}
