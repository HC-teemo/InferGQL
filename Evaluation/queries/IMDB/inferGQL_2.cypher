MATCH (d:Director {name: 'Lana Wachowski'})-[:directed]->(m:Movie)-[:hasReview]->(r:Review)//~[:hasSentiment]~~<s:Sentiment {type: 'positive'}>
RETURN m.title AS movie_title, COUNT(r) AS positive_review_count

// 1(1)