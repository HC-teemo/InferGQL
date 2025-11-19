package org.grapheco.infergql.evalgql

import com.github.tototoshi.csv.CSVWriter
import org.grapheco.infergql.base.{MemGraphDB, TestId, TestRelationship, VTNode}
import org.grapheco.lynx.infer.cache.core.Meta
import org.grapheco.lynx.infer.cache.core.NoneInferCache.{CacheKey, CacheValue, CacheValueExpand, CacheValueLink, CacheValueProp}
import org.grapheco.lynx.infer.cache.policy.LRUCache
import org.grapheco.lynx.infer.{CatLynxValue, ProbLynxValue}
import org.grapheco.lynx.types.LynxValue
import org.grapheco.lynx.types.structural.{LynxNodeLabel, LynxPropertyKey}

object DBWriter {
  def db2csv(outPath: String)(implicit db: MemGraphDB): Unit = {
    val nodes = CSVWriter.open(outPath + "_nodes.csv")
    nodes.writeRow(Seq("id", "label", "properties"))
    db.all_nodes.values.foreach { n =>
      nodes.writeRow(Seq(
        n.id.value,
        n.labels.map(_.value),
        n.props.map { case (k, v) => s"${k.value}:${v.value}" }.mkString("{", ",", "}")))
    }
    nodes.close()
    val edges = CSVWriter.open(outPath + "_edges.csv")
    edges.writeRow(Seq("id", "from", "to", "label", "properties"))
    db.all_rels.values.foreach { r =>
      edges.writeRow(Seq(
        r.id.value,
        r.startNodeId.value,
        r.endNodeId.value,
        r.relationType.map(_.value).getOrElse(""),
        r.props.map { case (k, v) => s"${k.value}:${v.value}" }.mkString("{", ",", "}")))
    }
    edges.close()
  }

  def putCacheInto(cache: LRUCache[CacheKey, CacheValue])(implicit db: MemGraphDB): Unit = {

    val allEntries = cache.all.foreach{
      case (key, p:CacheValueProp) => {
        val id = TestId(key._2)
        val n = db.all_nodes(id)
        p.foreach{ case (string, v) =>
          val value: LynxValue = v match {
            case c: CatLynxValue => c.values.head.label
            case ProbLynxValue(label, _) => label
            case other => other
          }
          if (string.v == "$LABEL") {
            db.all_nodes.update(id, n.copy(labels = Seq(LynxNodeLabel(string.v))))
          } else {
            db.all_nodes.update(id, n.copy(props = n.props + (LynxPropertyKey(string.v) -> value)))
          }
        }
      }
      case (key, e: CacheValueExpand) => {
        e.foreach { case (rel, end) =>
          db.all_nodes.put(end.id.asInstanceOf[TestId], end.value.asInstanceOf[VTNode].toTestNode)
          db.all_rels.put(rel.id.asInstanceOf[TestId], rel.asInstanceOf[TestRelationship])
        }
      }
      case (key, l: CacheValueLink) => {
        l.foreach { case (rel,_) => db.all_rels.put(rel.id.asInstanceOf[TestId], rel.asInstanceOf[TestRelationship]) }
      }
    }

  }
}
