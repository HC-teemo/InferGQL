MATCH (i:Image)
WITH UDF.objects(i.file) as objs, i
UNWIND objs AS o
WITH o,i
WHERE UDF.clip(o.file, 'shape') = 'cube'
AND UDF.clip(o.file, 'color') = 'red'
AND UDF.clip(o.file, 'material') = 'metal'
AND UDF.size(o.bbox) = 'large'
RETURN DISTINCT i.image_index AS id