//查找特定演员（例如 'Keanu Reeves'）出演过的所有 'Sci-Fi' 体裁电影。
MATCH (actor:Person {name: 'Keanu Reeves'})-[:acted]->(movie:Movie)//~[:hasGenre]~~(genre:Genre {name: 'Sci-Fi'})
RETURN movie.title AS sci_fi_movies