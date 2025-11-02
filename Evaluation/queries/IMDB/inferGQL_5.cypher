//1990年代电影中，War体裁，且好评数量最多的
MATCH (m:Movie)~[:hasGenre]~~(g:Genre {name: 'War'})
WHERE m.releaseYear >= 1990 AND m.releaseYear < 2000
MATCH (m)-[:hasReview]->(r:Review)~[:hasSentiment]~~<s:Sentiment {type: 'positive'}>
WITH m, COUNT(r) AS positive_review_count
RETURN m.title AS movie_title, positive_review_count
ORDER BY positive_review_count DESC
LIMIT 1

// 34, 4