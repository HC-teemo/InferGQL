// Infer objects in images
CREATE EXPAND INFER ON (p:Image)
CALL UDF.objects(p.file) YIELD objects
UNWIND objects AS obj
CREATE (p)~[:contains]~~<:Object{file:obj.cropped, bbox:obj.bbox, size: UDF.size(obj.bbox)}>
// Infer object attributes
UNWIND ["color", "material", "shape"] AS attr
CREATE PROPERTY INFER ON (r:Object)
CALL UDF.clip(r.text, attr) YIELD label
SET r[attr] = label