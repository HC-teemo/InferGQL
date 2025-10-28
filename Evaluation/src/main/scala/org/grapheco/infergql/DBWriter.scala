package org.grapheco.infergql

import com.github.tototoshi.csv.CSVWriter
import org.grapheco.lynx.infer.{CatLynxValue, ProbLynxValue}
import org.grapheco.lynx.infer.cache.{CacheKey, CacheValue, Meta}
import org.grapheco.lynx.infer.cache.policy.LRUCache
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

    val allEntries = cache.all
    val expandEntries: Iterable[(CacheKey.Expand, CacheValue.ExpandValue)] =
      allEntries.collect { case (k: CacheKey.Expand, v: CacheValue.ExpandValue) => (k, v) }
    val linkEntries: Iterable[(CacheKey.Link, CacheValue.LinkValue)] =
      allEntries.collect { case (k: CacheKey.Link, v: CacheValue.LinkValue) => (k, v) }
    val propEntries: Iterable[(CacheKey.Prop, CacheValue.PropValue)] =
      allEntries.collect { case (k: CacheKey.Prop, v: CacheValue.PropValue) => (k, v) }

    // put expand cache into db
    expandEntries.foreach { case (k, v) =>
      v.values.foreach { case (rel, end) =>
        db.all_nodes.put(end.id.asInstanceOf[TestId], end.value.asInstanceOf[VTNode].toTestNode)
        db.all_rels.put(rel.id.asInstanceOf[TestId], rel.asInstanceOf[TestRelationship])
      }
    }
    // put link cache into db
    linkEntries.foreach { case (k, v) =>
      v.rels.foreach { rel => db.all_rels.put(rel.id.asInstanceOf[TestId], rel.asInstanceOf[TestRelationship]) }
    }
    // put prop cache into db
    propEntries.foreach { case (k, v) =>
      val propKey = Meta.mapper(k.prop.toInt)
      val key = TestId(k.id)
      val n = db.all_nodes(key)
      val value = v.value match {
        case c: CatLynxValue => c.values.head.label
        case ProbLynxValue(label, _) => label
        case other => other
      }
      if (k.prop.toInt == Meta.LABEL) {
        db.all_nodes.update(key, n.copy(labels = Seq(LynxNodeLabel(value.value.toString))))
      } else {
        db.all_nodes.update(key, n.copy(props = n.props + (LynxPropertyKey(propKey) -> value)))
      }
    }
  }
}
