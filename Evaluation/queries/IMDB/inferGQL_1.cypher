//查找评分大于9分的电影的，所有负面评论。
MATCH (m:Movie)-[:hasReview]->(r:Review)~[:hasSentiment]~~<s:Sentiment {type: 'negative'}>
WHERE m.rating > 9
RETURN r
