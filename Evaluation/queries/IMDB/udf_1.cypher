//查找评分大于9分的电影的，所有负面评论。
MATCH (m:Movie)-[:hasReview]->(r:Review)
WHERE m.rating > 9 AND UDF.textAnalyze(r.content, ['positive','negative']) = 'negative'
RETURN r
