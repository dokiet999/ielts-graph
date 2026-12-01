// Structural checks on the loaded graph. Every row is one check; `violations` must be 0.
// Run with kg/validation/validate.sh. Each branch counts first (WITH count(..)) and only then names the check,
// so that a check without violations still returns one row with 0.

MATCH (n) WHERE NOT (n)--()
WITH count(n) AS violations
RETURN 'no orphan nodes' AS check, violations
UNION ALL
MATCH (s:SubSkill)-[:PREREQUISITE_OF*1..]->(s)
WITH count(DISTINCT s) AS violations
RETURN 'no PREREQUISITE_OF cycles' AS check, violations
UNION ALL
MATCH (e:ErrorType) WHERE NOT (e)-[:AFFECTS]->(:SubSkill)
WITH count(e) AS violations
RETURN 'every ErrorType has AFFECTS' AS check, violations
UNION ALL
MATCH (s:SubSkill) WHERE NOT (:Criterion)-[:HAS_SUBSKILL]->(s)
WITH count(s) AS violations
RETURN 'every SubSkill belongs to a Criterion' AS check, violations
UNION ALL
MATCH (c:Criterion) WHERE NOT (:Skill)-[:HAS_CRITERION]->(c) OR NOT (c)-[:HAS_SUBSKILL]->(:SubSkill)
WITH count(c) AS violations
RETURN 'every Criterion has a Skill and SubSkills' AS check, violations
UNION ALL
MATCH (q:QuestionType) WHERE NOT (:Skill)-[:HAS_QUESTION_TYPE]->(q)
WITH count(q) AS violations
RETURN 'every QuestionType belongs to a Skill' AS check, violations
UNION ALL
MATCH (n)
WITH n, {Skill: 'SKILL_', Criterion: 'CRIT_', SubSkill: 'SUB_', ErrorType: 'ERR_',
         QuestionType: 'QT_', BandLevel: 'BAND_', Resource: 'RES_', BandDescriptor: 'BD_',
         Topic: 'TOPIC_'}[labels(n)[0]] AS prefix
WHERE prefix IS NULL OR NOT n.id STARTS WITH prefix
WITH count(n) AS violations
RETURN 'IDs have the prefix of their label' AS check, violations
UNION ALL
MATCH (a)-[r]->(b)
WITH type(r) AS t, [labels(a)[0], labels(b)[0]] AS ends
WHERE ends <> {HAS_CRITERION: ['Skill', 'Criterion'], HAS_SUBSKILL: ['Criterion', 'SubSkill'],
               AFFECTS: ['ErrorType', 'SubSkill'], HAS_QUESTION_TYPE: ['Skill', 'QuestionType'],
               PREREQUISITE_OF: ['SubSkill', 'SubSkill'], NEXT_LEVEL: ['BandLevel', 'BandLevel'],
               PRACTICES: ['Resource', 'SubSkill'], FIXES: ['Resource', 'ErrorType'],
               TARGETS: ['Resource', 'QuestionType'], SUITABLE_FOR: ['Resource', 'BandLevel'],
               HAS_DESCRIPTOR: ['Criterion', 'BandDescriptor'], AT_BAND: ['BandDescriptor', 'BandLevel'],
               REQUIRES: ['BandDescriptor', 'SubSkill'], TEACHES: ['Resource', 'SubSkill'],
               ABOUT: ['Resource', 'Topic']}[t]
WITH count(*) AS violations
RETURN 'relationship endpoints match the schema' AS check, violations
UNION ALL
MATCH ()-[r]->()
WHERE NOT r.status IN ['draft', 'verified'] OR coalesce(r.source, '') = '' OR coalesce(r.version, '') = ''
WITH count(r) AS violations
RETURN 'relationships have status, source, version' AS check, violations
UNION ALL
MATCH (r:Resource)
WHERE r.sql_ref IS NULL OR NOT r.sql_ref =~ '^exercises:[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
WITH count(r) AS violations
RETURN 'every Resource has a valid sql_ref' AS check, violations
UNION ALL
MATCH (r:Resource)
WHERE NOT (r)-[:SUITABLE_FOR]->(:BandLevel)
   OR NOT (EXISTS { (r)-[:FIXES]->() } OR EXISTS { (r)-[:PRACTICES]->() } OR EXISTS { (r)-[:TARGETS]->() }
           OR EXISTS { (r)-[:TEACHES]->() } OR EXISTS { (r)-[:ABOUT]->() })
WITH count(r) AS violations
RETURN 'every Resource has a band and a target' AS check, violations
// ---- KG v1
UNION ALL
MATCH (r:Resource)
WHERE NOT r.kind IN ['lesson', 'drill', 'model', 'stretch', 'strategy', 'flashcard']
   OR r.band_min IS NULL OR r.band_max IS NULL OR r.band_min > r.band_max
   OR EXISTS { (r)-[:SUITABLE_FOR]->(b:BandLevel) WHERE b.value < r.band_min OR b.value > r.band_max }
WITH count(r) AS violations
RETURN 'every Resource has a kind and a band range that matches SUITABLE_FOR' AS check, violations
UNION ALL
MATCH (r:Resource) WHERE r.skill IS NOT NULL
  AND (NOT r.skill IN ['SKILL_W', 'SKILL_S']
       OR EXISTS { (r)-[:PRACTICES|TEACHES]->(s:SubSkill)
                   WHERE NOT EXISTS { (:Criterion {skill: r.skill})-[:HAS_SUBSKILL]->(s) } })
WITH count(r) AS violations
RETURN 'a Resource made for one skill practises SubSkills of that skill' AS check, violations
UNION ALL
MATCH (r:Resource {kind: 'lesson'}) WHERE NOT (r)-[:TEACHES]->(:SubSkill)
WITH count(r) AS violations
RETURN 'every lesson TEACHES a SubSkill' AS check, violations
UNION ALL
MATCH (e:ErrorType)
WHERE e.remediable IS NULL OR e.category IS NULL OR e.ai_detected IS NULL
   OR (e.remediable AND NOT EXISTS { (r:Resource)-[:FIXES]->(e) WHERE r.kind IN ['lesson', 'drill'] })
   OR (NOT e.remediable AND NOT EXISTS { (r:Resource {kind: 'strategy'})-[:FIXES]->(e) })
WITH count(e) AS violations
RETURN 'every ErrorType has a lesson/drill (remediable) or a strategy (not remediable)' AS check, violations
UNION ALL
MATCH (s:SubSkill)
WHERE NOT EXISTS { (:Resource)-[:PRACTICES|TEACHES]->(s) }
WITH count(s) AS violations
RETURN 'every SubSkill has a Resource' AS check, violations
UNION ALL
MATCH (b:BandLevel) WHERE NOT EXISTS { (:Resource)-[:SUITABLE_FOR]->(b) }
WITH count(b) AS violations
RETURN 'every BandLevel has a Resource' AS check, violations
UNION ALL
MATCH (c:Criterion), (b:BandLevel) WHERE b.value >= 5
  AND NOT EXISTS { (c)-[:HAS_DESCRIPTOR]->(:BandDescriptor)-[:AT_BAND]->(b) }
WITH count(*) AS violations
RETURN 'every Criterion has a BandDescriptor for bands 5-8' AS check, violations
UNION ALL
MATCH (d:BandDescriptor)
WHERE NOT (d)-[:REQUIRES]->(:SubSkill) OR NOT (d)-[:AT_BAND]->(:BandLevel {value: d.band})
   OR NOT (:Criterion {id: d.criterion})-[:HAS_DESCRIPTOR]->(d)
   OR EXISTS { (d)-[:REQUIRES]->(s:SubSkill) WHERE NOT (:Criterion {id: d.criterion})-[:HAS_SUBSKILL]->(s) }
WITH count(d) AS violations
RETURN 'every BandDescriptor REQUIRES SubSkills of its own Criterion' AS check, violations
UNION ALL
MATCH (t:Topic) WHERE NOT EXISTS { (:Resource {kind: 'lesson'})-[:ABOUT]->(t) }
   OR NOT EXISTS { (:Resource {kind: 'drill'})-[:ABOUT]->(t) }
WITH count(t) AS violations
RETURN 'every Topic has a vocabulary lesson and a drill' AS check, violations;
