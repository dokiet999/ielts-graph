// Nodes from kg/data/nodes.csv. MERGE on id, so running this again does not duplicate anything.
// Empty CSV cells are null (nullIf) so unused properties are not stored.

LOAD CSV WITH HEADERS FROM 'file:///nodes.csv' AS row
WITH row WHERE row.label = 'Skill'
MERGE (n:Skill {id: row.id})
SET n.name_vi = row.name_vi, n.name_en = row.name_en, n.version = row.version;

LOAD CSV WITH HEADERS FROM 'file:///nodes.csv' AS row
WITH row WHERE row.label = 'Criterion'
MERGE (n:Criterion {id: row.id})
SET n.name_vi = row.name_vi, n.name_en = row.name_en, n.version = row.version,
    n.skill = nullIf(row.skill, ''), n.applies_to = nullIf(row.applies_to, '');

LOAD CSV WITH HEADERS FROM 'file:///nodes.csv' AS row
WITH row WHERE row.label = 'SubSkill'
MERGE (n:SubSkill {id: row.id})
SET n.name_vi = row.name_vi, n.name_en = row.name_en, n.version = row.version;

LOAD CSV WITH HEADERS FROM 'file:///nodes.csv' AS row
WITH row WHERE row.label = 'ErrorType'
MERGE (n:ErrorType {id: row.id})
SET n.name_vi = row.name_vi, n.name_en = row.name_en, n.version = row.version,
    n.errant_code = nullIf(row.errant_code, ''), n.category = nullIf(row.category, ''),
    n.remediable = toBoolean(nullIf(row.remediable, '')), n.ai_detected = toBoolean(nullIf(row.ai_detected, ''));

LOAD CSV WITH HEADERS FROM 'file:///nodes.csv' AS row
WITH row WHERE row.label = 'QuestionType'
MERGE (n:QuestionType {id: row.id})
SET n.name_vi = row.name_vi, n.name_en = row.name_en, n.version = row.version,
    n.skill = nullIf(row.skill, ''), n.task = nullIf(row.task, '');

LOAD CSV WITH HEADERS FROM 'file:///nodes.csv' AS row
WITH row WHERE row.label = 'BandLevel'
MERGE (n:BandLevel {id: row.id})
SET n.name_vi = row.name_vi, n.name_en = row.name_en, n.version = row.version,
    n.value = toInteger(row.value);

LOAD CSV WITH HEADERS FROM 'file:///nodes.csv' AS row
WITH row WHERE row.label = 'Resource'
MERGE (n:Resource {id: row.id})
SET n.name_vi = row.name_vi, n.name_en = row.name_en, n.version = row.version,
    n.resource_type = nullIf(row.resource_type, ''), n.sql_ref = nullIf(row.sql_ref, ''),
    n.kind = nullIf(row.kind, ''), n.skill = nullIf(row.skill, ''),
    n.band_min = toInteger(nullIf(row.band_min, '')),
    n.band_max = toInteger(nullIf(row.band_max, ''));

// KG v1
LOAD CSV WITH HEADERS FROM 'file:///nodes.csv' AS row
WITH row WHERE row.label = 'BandDescriptor'
MERGE (n:BandDescriptor {id: row.id})
SET n.name_vi = row.name_vi, n.name_en = row.name_en, n.version = row.version,
    n.criterion = row.criterion, n.band = toInteger(row.band), n.summary_en = row.summary_en,
    n.summary_vi = row.summary_vi, n.source = row.source;

LOAD CSV WITH HEADERS FROM 'file:///nodes.csv' AS row
WITH row WHERE row.label = 'Topic'
MERGE (n:Topic {id: row.id})
SET n.name_vi = row.name_vi, n.name_en = row.name_en, n.version = row.version,
    n.category = nullIf(row.category, '');
