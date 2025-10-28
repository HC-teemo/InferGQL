// 查找Christopher Nolan导演的电影，按这些电影的平均正面评论比例排序，返回前5名。
MATCH (d:Director {name: 'Christopher Nolan'})-[:directed]->(m:Movie)-[:hasReview]->(r:Review)
WITH m, UDF.textAnalyze(r.content, ['positive','negative']) AS sentiment_type
WITH m, SUM(CASE WHEN sentiment_type = 'positive' THEN 1 ELSE 0 END) AS positive_count, COUNT(sentiment_type) AS total_count
RETURN m.title AS movie_title, toFloat(positive_count) / total_count AS positive_ratio
ORDER BY positive_ratio DESC
LIMIT 5