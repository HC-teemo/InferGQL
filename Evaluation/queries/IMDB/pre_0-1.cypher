MATCH (r:Review)
SET r.sentiment = UDF.textAnalyze(r.content, ['positive','negative'])