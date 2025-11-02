// <1%, 0.5%
MATCH (i:Image)~[:contains]~~<o{size: 'small', material:'rubber', shape: 'sphere'}>
WHERE o.color in ['red', 'blue', 'green', 'yellow', 'gray']
WITH i.image_index as id, count(o) as count
WHERE count > 2
RETURN DISTINCT id