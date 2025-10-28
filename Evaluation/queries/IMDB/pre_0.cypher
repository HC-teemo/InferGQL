MATCH (m:Movie),(g:Genre)
WITH m, collect(g.name) AS genre_names
WITH m, UDF.textAnalyze(m.overview, genre_names) AS inferred_genres
UNWIND inferred_genres AS ge
WITH m,ge
MATCH (ig:Genre {name: ge})
CREATE (m)-[:hasGenre]->(ig)