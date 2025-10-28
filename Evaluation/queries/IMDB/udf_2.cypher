MATCH (d:Director {name: 'Lana Wachowski'})-[:directed]->(m:Movie)-[:hasReview]->(r:Review)
WHERE UDF.textAnalyze(r.content, ['positive','negative']) = 'positive'
RETURN m.title AS movie_title, COUNT(r) AS positive_review_count
