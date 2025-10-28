MATCH (i:Image)
WITH UDF.objects(i.file) as objs, i
UNWIND objs AS o
WITH o,i
WHERE UDF.clip(o.file, 'shape') = 'sphere'
AND UDF.clip(o.file, 'material') = 'rubber'
AND UDF.size(o.bbox) = 'small'
AND UDF.clip(o.file, 'color') in ['red', 'blue', 'green', 'yellow', 'gray']
WITH i, count(o) AS obj_count
WHERE obj_count > 2
RETURN DISTINCT i.image_index AS id