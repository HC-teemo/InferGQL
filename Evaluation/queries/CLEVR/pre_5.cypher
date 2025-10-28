// <1%, 0.5%
MATCH (i:Image)-[:contains]->(o{shape:'sphere',material:'rubber', size: 'small'})
WHERE o.color in ['red', 'blue', 'green', 'yellow', 'gray']
WITH i.image_index as id, count(o) as count
WHERE count > 2
RETURN DISTINCT id