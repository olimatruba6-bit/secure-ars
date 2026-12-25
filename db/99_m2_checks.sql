-- =====================================================================
-- 99_m2_checks.sql  -  database-side checks for the M2 test log (cases M05, M06 and the audit trigger).
-- Run as SYS with CURRENT_SCHEMA = ARS_OWNER (run_all_m2.sql does this).
-- Lines marked EXPECTED ORA-xxxxx are negative tests: the error IS the correct result.
-- =====================================================================
SET ECHO ON
WHENEVER SQLERROR CONTINUE
SET LINESIZE 200
SET PAGESIZE 100

PROMPT ---- M05: seed volumes (required: 200 / 15 / 40 / 40 / 400 / 218)
SELECT 'STUDENTS' AS entity, COUNT(*) AS n FROM students
UNION ALL SELECT 'LECTURERS',  COUNT(*) FROM lecturers
UNION ALL SELECT 'COURSES',    COUNT(*) FROM courses
UNION ALL SELECT 'SECTIONS',   COUNT(*) FROM course_offerings
UNION ALL SELECT 'ENROLMENTS', COUNT(*) FROM enrollments
UNION ALL SELECT 'ACCOUNTS',   COUNT(*) FROM app_users;

PROMPT ---- objects: 9 tables expected
SELECT table_name FROM dba_tables WHERE owner = 'ARS_OWNER' ORDER BY 1;

PROMPT ---- objects: package, package body and trigger must all be VALID
SELECT object_name, object_type, status FROM dba_objects
 WHERE owner = 'ARS_OWNER' AND object_type IN ('PACKAGE','PACKAGE BODY','TRIGGER') ORDER BY 2, 1;

PROMPT ---- invalid objects: expected no rows
SELECT object_name, object_type FROM dba_objects WHERE owner = 'ARS_OWNER' AND status <> 'VALID';

PROMPT ---- accounts per role (STUDENT 200, LECTURER 15, REGISTRAR 2, AUDITOR 1) and the disabled one
SELECT app_role, COUNT(*) AS n, SUM(CASE WHEN active = 0 THEN 1 ELSE 0 END) AS disabled FROM app_users GROUP BY app_role ORDER BY 1;

PROMPT ---- sections per status (OPEN 20, SUBMITTED 10, PUBLISHED 10)
SELECT status, COUNT(*) AS n FROM course_offerings GROUP BY status ORDER BY 1;

PROMPT ---- M06: constraint tests (each EXPECTED to fail)
PROMPT EXPECTED ORA-00001: duplicate enrolment (student + section)
INSERT INTO enrollments (student_id, offering_id)
  SELECT student_id, offering_id FROM enrollments FETCH FIRST 1 ROW ONLY;
PROMPT EXPECTED ORA-02290: grade outside 0-100
UPDATE enrollments SET grade = 101 WHERE enrollment_id = (SELECT MIN(enrollment_id) FROM enrollments);
PROMPT EXPECTED ORA-02290: credit hours outside 1-6
INSERT INTO courses (code, title, credit_hours) VALUES ('ZZ999', 'Constraint test', 9);
PROMPT EXPECTED ORA-02292: cannot delete a student that has enrolments (no cascade)
DELETE FROM students WHERE student_id = (SELECT MIN(student_id) FROM enrollments);
PROMPT EXPECTED ORA-02290: student account without a student link (role/identity rule)
INSERT INTO app_users (username, password_hash, app_role) VALUES ('bad.student', 'x', 'STUDENT');
PROMPT EXPECTED ORA-02290: a grade-change request approved by its own requester (four-eyes rule)
INSERT INTO grade_change_requests (enrollment_id, proposed_grade, reason, requested_by, reviewed_by, status, reviewed_at)
  SELECT (SELECT MIN(enrollment_id) FROM enrollments), 50, 'four eyes test', u.user_id, u.user_id, 'APPROVED', SYSTIMESTAMP
    FROM app_users u WHERE u.username = 'reg01';
ROLLBACK;

PROMPT ---- audit trigger: changing a grade must create exactly one GRADE_AUDIT row (then rolled back)
SELECT COUNT(*) AS audit_rows_before FROM grade_audit;
UPDATE enrollments SET grade = grade + 1
 WHERE enrollment_id = (SELECT MIN(enrollment_id) FROM enrollments WHERE grade IS NOT NULL AND grade < 100);
SELECT COUNT(*) AS audit_rows_after FROM grade_audit;
SELECT old_grade, new_grade, actor FROM grade_audit;
ROLLBACK;
SELECT COUNT(*) AS audit_rows_after_rollback FROM grade_audit;

PROMPT ---- checks finished
