// 20-50% (35.5%)
MATCH (i:Image)~[:contains]~~<o{material:'metal', color:'red'}>
RETURN DISTINCT i.image_index AS id