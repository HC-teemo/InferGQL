MATCH (i:Image)
WITH UDF.objects(i.file) as objs, i
UNWIND objs AS o
WITH o,i
WHERE UDF.clip(o.file, 'color') = 'yellow'
AND UDF.clip(o.file, 'material') = 'rubber'
AND UDF.size(o.bbox) = 'small'
RETURN DISTINCT i.image_index AS id