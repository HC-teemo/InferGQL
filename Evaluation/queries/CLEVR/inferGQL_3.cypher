// 5-20% (17.6%)
MATCH (i:Image)~[:contains]~~<o{color:'blue', material:'rubber', size: 'small'}>
RETURN DISTINCT i.image_index AS id