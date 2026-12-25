-- Rights of the user the running application connects with (DB_APP_USER).
-- It does not own the schema, so it cannot create, change or drop tables.

GRANT SELECT, INSERT, UPDATE, DELETE
    ON app_user, asset, vulnerability, cvss_vector, severity_level, finding, remediation_task,
       spring_session, spring_session_attributes
    TO "${app_user}";

-- The audit log and the task history are append-only.
GRANT SELECT, INSERT ON audit_log, task_status_history TO "${app_user}";

GRANT SELECT ON finding_severity TO "${app_user}";
