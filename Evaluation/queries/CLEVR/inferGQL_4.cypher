// 1-5% (4.8%)
MATCH (i:Image)~[:contains]~~<objects{size:'large', color:'red', material:'metal', shape:'cube'}>
RETURN DISTINCT i.image_index AS id