-- Apply after official_roster.sql. Swift retains the image bytes.
CREATE TABLE official_roster_reference (
    module_code text NOT NULL,
    version integer NOT NULL,
    student_id text NOT NULL,
    swift_object_key uuid NOT NULL,
    PRIMARY KEY (module_code, version, student_id),
    FOREIGN KEY (module_code, version, student_id)
        REFERENCES official_roster_entry (module_code, version, student_id)
);
