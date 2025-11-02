// 5-20% (17.6%)
MATCH (i:Image)~[:contains]~~<o{size: 'small', color:'blue', material:'rubber'}>
RETURN DISTINCT i.image_index AS id