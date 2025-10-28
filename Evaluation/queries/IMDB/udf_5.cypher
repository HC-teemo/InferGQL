//1990年代电影中，War体裁，且好评数量最多的
MATCH (m:Movie), (g: Genre)
WHERE m.releaseYear >= 1990 AND m.releaseYear < 2000
WITH m, UDF.textAnalyze(m.overview, collect(g.name)) AS genre_names
WHERE 'War' IN genre_names
MATCH (m)-[:hasReview]->(r:Review)
WHERE UDF.textAnalyze(r.content, ['positive','negative']) = 'positive'
WITH m, COUNT(r) AS positive_review_count
RETURN m.title AS movie_title, positive_review_count
ORDER BY positive_review_count DESC
LIMIT 1