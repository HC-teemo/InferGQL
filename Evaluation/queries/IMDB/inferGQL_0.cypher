CREATE LINK INFER ON (m:Movie),(g:Genre )
CALL UDF.textAnalyze(m.overview, collect(g.name)) YIELD genres
UNWIND genres AS genre
CREATE (m)~[:hasGenre]~~(:Genre{name: genre})

CREATE EXPAND INFER ON (r:Review)
CALL UDF.textAnalyze(r.content, ['positive','negative']) YIELD s
CREATE (r)~[:hasSentiment]~~<:Sentiment{type: s}>