MATCH (i:Image)
WITH UDF.objects(i.file) as objs, i
UNWIND objs AS o
WITH o,i
WHERE UDF.clip(o.file, 'color') = 'yellow'
RETURN DISTINCT i.image_index AS id