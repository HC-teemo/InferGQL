// 20-50% (35.5%)
MATCH (i:Image)-[:contains]->(o{color:'red', material:'metal'})
RETURN DISTINCT i.image_index AS id