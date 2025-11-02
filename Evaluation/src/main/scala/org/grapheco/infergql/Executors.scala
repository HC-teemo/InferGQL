package org.grapheco.infergql

import org.grapheco.infergql.ContainsInfer.{cropImage, size}
import org.grapheco.infergql.udfs.VisionClient
import org.grapheco.lynx.LynxException
import org.grapheco.lynx.infer.cache.InferCache
import org.grapheco.lynx.infer.{CacheInferExpandExecutor, CacheInferLabelExecutor, CacheInferPropertyExecutor, CatLynxValue, InferExpandExecutor, InferLabelExecutor, InferLinkExecutor, InferPropertyExecutor, ProbLynxValue}
import org.grapheco.lynx.types.LynxValue
import org.grapheco.lynx.types.composite.LynxList
import org.grapheco.lynx.types.property.{LynxInteger, LynxNumber, LynxString}
import org.grapheco.lynx.types.structural.{LynxNode, LynxNodeLabel, LynxPropertyKey, LynxRelationship, LynxRelationshipType}
import vision.Vision

import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import scala.collection.JavaConverters.asScalaBufferConverter

object Clients {
  val host = "10.0.82.214"
  val port = 50051
  val client = new VisionClient(host, port)
}

object ContainsInfer extends InferExpandExecutor {

  val size_threshold = 20.06

  def size(mask: Vision.SegmentMask): Boolean = {
    val centerY = mask.getBbox.getY + mask.getBbox.getHeight / 2
    mask.getArea / centerY > size_threshold
  }

  implicit def bbox2list: Vision.BoundingBox => List[Int] = b => List(b.getX, b.getY, b.getWidth, b.getHeight).map(_.toInt)

  override def infer(node: LynxNode): Seq[(LynxRelationship, LynxNode)] = inferValue(node)

  def inferValue(node: LynxNode): Seq[(LynxRelationship, LynxNode)] = {
    val file: File = node.property(LynxPropertyKey("file")).map {
      case v: LynxString => new File(v.value)
      case _ => throw new RuntimeException("file property is not a string")
    }.getOrElse(throw new RuntimeException("file property not found"))

    val maybeResult = Clients.client.segment(file).toOption
    val out = maybeResult.map { results =>
      results.map { mask =>
        val outId = TestId.nextId
        val e = TestRelationship(
          TestId.nextId,
          node.id.asInstanceOf[TestId],
          outId,
          Some(LynxRelationshipType("contains")),
          Map.empty
        )
        val str = s"cache/${System.currentTimeMillis()}.png"
        val n = VTNode(
          outId,
          Seq(),
          Map(
            LynxPropertyKey("file") -> LynxString(str),
            LynxPropertyKey("area") -> LynxInteger(mask.getArea),
            LynxPropertyKey("size") -> LynxString(if (size(mask)) "large" else "small"),
            LynxPropertyKey("box") -> LynxList(mask.getBbox.map(LynxValue.apply))
          ),
          getLabels = ShapeInfer.inferValue
        )
        cropImage(file.getAbsolutePath, mask.getBbox, List.empty, str)

        (e, n)
      }
    }
    out.getOrElse(Seq.empty)
  }

  def cropImage(imagePath: String, box: List[Int], mask: List[List[Int]], savePath: String): Unit = {
    // 加载原图
    val originalImage: BufferedImage = ImageIO.read(new File(imagePath))

    // 切割图像
    val croppedImage = originalImage.getSubimage(box(0), box(1), box(2), box(3))
    val outputFile = new File(savePath)

    if (mask != List.empty) {
      // 创建一个新的图像用于保存遮罩效果
      val maskedImage = new BufferedImage(croppedImage.getWidth, croppedImage.getHeight, BufferedImage.TYPE_INT_ARGB)

      // 遍历 mask，进行遮罩处理
      for (y <- mask.indices; x <- mask(y).indices) {
        if (mask(y)(x) == 1) {
          // 如果 mask 中的值为 1，保留原图像素
          maskedImage.setRGB(x, y, croppedImage.getRGB(x, y))
        } else {
          // 如果 mask 中的值为 0，设置为透明
          maskedImage.setRGB(x, y, new Color(0, 0, 0, 0).getRGB)
        }
      }
      ImageIO.write(maskedImage, "png", outputFile)
    } else {
      ImageIO.write(croppedImage, "png", outputFile)
    }
  }
}

case class PropertyInfer(category: String) extends InferPropertyExecutor {

  override def infer(node: LynxNode, props: Seq[LynxPropertyKey] = Seq.empty): LynxNode = inferValue(node, props)

  def inferValue(node: LynxNode, props: Seq[LynxPropertyKey] = Seq.empty): LynxNode = {
    val file: File = node.property(LynxPropertyKey("file")).map {
      case v: LynxString => new File(v.value)
      case _ => throw new RuntimeException("file property is not a string")
    }.getOrElse(throw new RuntimeException("file property not found"))

    Clients.client.classify(file, category).map{ result =>
      val cat = result.getLabelsList.asScala.map{ cl =>
        ProbLynxValue(LynxString(cl.getLabel), cl.getScore.toDouble)
      }.toList
      val n = node.asInstanceOf[VTNode]
      n.update(Map(LynxPropertyKey(category) -> CatLynxValue(cat)))
//      n.update(Map(LynxPropertyKey(category) -> CatLynxValue(cat).best.label))
    }.getOrElse(node)
  }
}

object ColorInfer extends PropertyInfer("color")

object MaterialInfer extends PropertyInfer("material")

object ShapeInfer extends InferLabelExecutor {

  def inferValue(node: LynxNode): Seq[LynxNodeLabel] = {
    val file: File = node.property(LynxPropertyKey("file")).map {
      case v: LynxString => new File(v.value)
      case _ => throw new RuntimeException("file property is not a string")
    }.getOrElse(throw new RuntimeException("file property not found"))

    Clients.client.classify(file, "shape").map{ result =>
      val labels = result.getLabelsList.asScala.map{ cl =>
        (cl.getLabel, cl.getScore.toDouble)
      }.toList.sortBy(- _._2)
      CatLynxValue.selector.select(labels).map(_._1).map{ label => LynxNodeLabel(label) }
    }.getOrElse(Seq.empty)
  } 

  override def infer(node: LynxNode): LynxNode = {
    val n = node.asInstanceOf[VTNode]
    n.update(inferValue(n))
  }
}

class CacheContainsInfer(implicit val cache: InferCache) extends CacheInferExpandExecutor {
  override val relType: Long = "contains".hashCode

  override def _infer(node: LynxNode): Seq[(LynxRelationship, LynxNode)] = ContainsInfer.inferValue(node)
}

class CachePropsInfer(category: String)(implicit val cache: InferCache) extends CacheInferPropertyExecutor {

  override def updateNode(node: LynxNode, props: List[(LynxPropertyKey, LynxValue)]): LynxNode = {
    val n = node.asInstanceOf[VTNode]
    props.foldLeft(n) { case (n, prop) => n.update(Map(prop._1 -> prop._2))}
  }

  override def _infer(node: LynxNode, props: Seq[LynxPropertyKey] = Seq.empty): LynxNode =
    PropertyInfer(category).inferValue(node, props)

}

class CacheShapeInfer(implicit val cache: InferCache) extends CacheInferLabelExecutor {
  override def updateNode(node: LynxNode, label: LynxNodeLabel): LynxNode = {
    node.asInstanceOf[VTNode].update(Seq(label))
  }

  override def _infer(node: LynxNode): LynxNode = ShapeInfer.infer(node)
}

object SentimentInfer extends InferExpandExecutor {

  override def infer(node: LynxNode): Seq[(LynxRelationship, LynxNode)] = inferValue(node)

  def inferValue(node: LynxNode): Seq[(LynxRelationship, LynxNode)] = {
    val text: String = node.property(LynxPropertyKey("content")).map {
      case s: LynxString => s.v
      case _ => throw new RuntimeException("content property is not a string")
    }.getOrElse(throw new RuntimeException("content property not found"))

    val maybeResult = Clients.client.textClassify(text, List("positive", "negative")).toOption
    val out = maybeResult.map { results =>
        val outId = TestId.nextId
        val e = TestRelationship(
          TestId.nextId,
          node.id.asInstanceOf[TestId],
          outId,
          Some(LynxRelationshipType("hasSentiment")),
          Map.empty
        )
        val n = VTNode(
          outId,
          Seq(LynxNodeLabel("Sentiment")),
          Map(LynxPropertyKey("type") -> LynxString(results.getLabels(0).getLabel))
        )
        (e, n)
      }
    out.toSeq
  }
}

object GenreInfer extends InferLinkExecutor {
  override def infer(node: LynxNode, nodes: Seq[LynxNode]): Seq[(LynxNode, LynxRelationship, LynxNode)] = inferValue(node, nodes)

  def inferValue(node: LynxNode, nodes: Seq[LynxNode]): Seq[(LynxNode, LynxRelationship, LynxNode)] = {
    val text: String = node.property(LynxPropertyKey("overview")).map {
      case s: LynxString => s.v
      case _ => throw new RuntimeException("overview property is not a string")
    }.getOrElse(throw new RuntimeException("overview property not found"))

    val genres = nodes.filter(_.labels.contains(LynxNodeLabel("Genre")))
      .flatMap { n =>
        n.property(LynxPropertyKey("name")) collect  {
          case LynxString(name) => name -> n
        }
      }.toMap

    val maybeResult = Clients.client.textClassify(text, genres.keys.toList).toOption
    maybeResult.map{ result =>
      result.getLabelsList.asScala.toList.filter(_.getScore>0.2).map{ cl =>
        val to = genres(cl.getLabel)
        val rel = TestRelationship(
          TestId.nextId,
          node.id.asInstanceOf[TestId],
          to.id.asInstanceOf[TestId],
          Some(LynxRelationshipType("hasGenre")),
          Map.empty
        )
        (node, rel, to)
      }
    }.getOrElse(Seq.empty)
  }
}






