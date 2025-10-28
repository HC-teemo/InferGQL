MATCH (object:Object)
SET object.color = UDF.clip(object.file, 'color')
SET object.shape = UDF.clip(object.file, 'shape')
SET object.material = UDF.clip(object.file, 'material')
SET object.size = UDF.size(object.bbox)
RETURN count(*) AS id