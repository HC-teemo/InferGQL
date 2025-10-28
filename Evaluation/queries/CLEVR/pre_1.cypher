// >50% (56.5%)
MATCH (i:Image)-[:contains]->(o{color:'blue'})
RETURN DISTINCT i.image_index AS id