-- The severity of every finding, looked up by the base score of its vulnerability.
-- The only place where a score is matched to a severity range in a query over findings.

CREATE VIEW finding_severity AS
SELECT f.id     AS finding_id,
       f.status AS finding_status,
       cv.base_score,
       sl.code  AS severity
FROM finding f
JOIN vulnerability v ON v.id = f.vulnerability_id
JOIN cvss_vector cv ON cv.vector = v.cvss_vector
JOIN severity_level sl ON cv.base_score BETWEEN sl.min_score AND sl.max_score;
