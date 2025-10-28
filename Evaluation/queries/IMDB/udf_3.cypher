//查找特定演员（例如 'Keanu Reeves'）出演过的所有 'Sci-Fi' 体裁电影。
MATCH (actor:Person {name: 'Keanu Reeves'})-[:acted]->(movie:Movie), (g: Genre)
WITH movie, UDF.textAnalyze(movie.overview, collect(g.name)) AS genre_names
WHERE 'Sci-Fi' IN genre_names
RETURN movie.title AS sci_fi_movies