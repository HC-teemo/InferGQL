MATCH (i:Image)
WITH UDF.objects(i.file) as objs, i
UNWIND objs AS o
WITH o,i
CREATE (i)-[:contains]->(:Object{file: o.file, bbox: o.bbox})