-- Apply after attendance_finalized_outbox.sql.
BEGIN;

CREATE TABLE attendance_notification (
    event_id uuid PRIMARY KEY,
    session_id uuid NOT NULL REFERENCES attendance_finalization (session_id),
    correlation_id uuid NOT NULL,
    export_version integer NOT NULL CHECK (export_version > 0),
    received_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (session_id, export_version)
);

CREATE FUNCTION record_attendance_notification(source_event uuid, source_session uuid,
        source_correlation uuid, source_version integer) RETURNS text LANGUAGE sql AS $$
    WITH source AS (
        SELECT event_id, session_id, correlation_id, export_version FROM attendance_finalized_outbox
        WHERE event_id = source_event AND session_id = source_session
          AND correlation_id = source_correlation AND export_version = source_version
    ), saved AS (
        INSERT INTO attendance_notification (event_id, session_id, correlation_id, export_version)
        SELECT event_id, session_id, correlation_id, export_version FROM source
        ON CONFLICT DO NOTHING RETURNING event_id
    )
    SELECT CASE WHEN EXISTS (SELECT 1 FROM saved) THEN 'created'
                WHEN EXISTS (SELECT 1 FROM source) THEN 'already_recorded'
                ELSE 'event_not_found' END;
$$;

COMMIT;
