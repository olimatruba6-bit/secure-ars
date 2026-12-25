-- =====================================================================
-- m3_patch_names.sql  (M3)  -  applies the names-only view without re-running the whole M3 script.
-- Run as SYS (run-m3-finish.bat does it).
-- =====================================================================
SET ECHO OFF
WHENEVER SQLERROR EXIT FAILURE
ALTER SESSION SET CONTAINER = FREEPDB1;
CREATE OR REPLACE VIEW ars_owner.v_students AS
  SELECT student_id, full_name,
         CASE WHEN SYS_CONTEXT('ARS_CTX', 'ROLE') IN ('STUDENT', 'REGISTRAR') THEN national_id END AS national_id,
         CASE WHEN SYS_CONTEXT('ARS_CTX', 'ROLE') IN ('STUDENT', 'REGISTRAR') THEN dob END         AS dob,
         CASE WHEN SYS_CONTEXT('ARS_CTX', 'ROLE') IN ('STUDENT', 'REGISTRAR') THEN phone END       AS phone
    FROM ars_owner.students;
CREATE OR REPLACE VIEW ars_owner.v_student_names AS
  SELECT student_id, full_name FROM ars_owner.students;
GRANT SELECT ON ars_owner.v_student_names TO app_user;
PROMPT Names-only view created.
EXIT
