-- Load only in a disposable local demo database, after the roster and session migrations.
-- Put distinct synthetic PNGs at the two object keys in the Swift reference container.
BEGIN;

INSERT INTO official_roster (module_code, version) VALUES ('SYNTHETIC-DEMO', 1);
INSERT INTO official_roster_entry (module_code, version, student_id, list_position) VALUES
    ('SYNTHETIC-DEMO', 1, 'E01', 1),
    ('SYNTHETIC-DEMO', 1, 'E02', 2);

INSERT INTO attendance_session (session_id, module_code, roster_version) VALUES
    ('00000000-0000-4000-8000-000000000001', 'SYNTHETIC-DEMO', 1);

INSERT INTO official_roster_reference (module_code, version, student_id, swift_object_key) VALUES
    ('SYNTHETIC-DEMO', 1, 'E01', '00000000-0000-4000-8000-000000000011'),
    ('SYNTHETIC-DEMO', 1, 'E02', '00000000-0000-4000-8000-000000000012');

COMMIT;
