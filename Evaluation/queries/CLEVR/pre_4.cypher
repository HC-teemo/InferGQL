// 1-5% (4.8%)
MATCH (i:Image)-[:contains]->(objects{shape:':cylinder', color:'red', material:'metal', size:'large'})
RETURN DISTINCT i.image_index AS id