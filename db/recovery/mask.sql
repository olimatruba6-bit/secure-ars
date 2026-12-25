-- mask.sql (M4, T12b): masks names, national IDs and phone numbers in the restored copy ARS_TEST ONLY,
-- then proves that the original identifiers are gone and that keys, relationships and constraints are intact.
SET SERVEROUTPUT ON SIZE UNLIMITED
UPDATE ars_test.students
   SET full_name = 'Student ' || student_id,
       national_id = '77' || LPAD(student_id, 8, '0'),
       phone = '0770' || LPAD(MOD(student_id, 1000000), 6, '0');
UPDATE ars_test.lecturers SET full_name = 'Lecturer ' || lecturer_id;
COMMIT;

DECLARE
  n        NUMBER;
  v_fk_orig NUMBER;
  v_ok     BOOLEAN := TRUE;
  PROCEDURE check_zero (p_label VARCHAR2, p_sql VARCHAR2) IS
    c NUMBER;
  BEGIN
    EXECUTE IMMEDIATE p_sql INTO c;
    IF c <> 0 THEN v_ok := FALSE; END IF;
    DBMS_OUTPUT.PUT_LINE(RPAD(p_label, 64) || c || '   (expected 0)  ' || CASE WHEN c = 0 THEN 'OK' ELSE 'PROBLEM' END);
  END;
BEGIN
  DBMS_OUTPUT.PUT_LINE('---- original identifiers must no longer appear in the copy');
  check_zero('students sharing a national ID with the original',
    'SELECT COUNT(*) FROM ars_test.students t WHERE EXISTS (SELECT 1 FROM ars_owner.students o WHERE o.national_id = t.national_id)');
  check_zero('students sharing a name with the original',
    'SELECT COUNT(*) FROM ars_test.students t WHERE EXISTS (SELECT 1 FROM ars_owner.students o WHERE o.full_name = t.full_name)');
  check_zero('students sharing a phone number with the original',
    'SELECT COUNT(*) FROM ars_test.students t WHERE EXISTS (SELECT 1 FROM ars_owner.students o WHERE o.phone = t.phone)');
  check_zero('lecturers sharing a name with the original',
    'SELECT COUNT(*) FROM ars_test.lecturers t WHERE EXISTS (SELECT 1 FROM ars_owner.lecturers o WHERE o.full_name = t.full_name)');
  DBMS_OUTPUT.PUT_LINE('---- the ORIGINAL schema must be untouched');
  check_zero('original students that look masked',
    'SELECT COUNT(*) FROM ars_owner.students WHERE national_id LIKE ''77%'' OR full_name LIKE ''Student %''');
  DBMS_OUTPUT.PUT_LINE('---- relationships: orphan rows in the copy');
  check_zero('enrollments without a student', 'SELECT COUNT(*) FROM ars_test.enrollments e WHERE NOT EXISTS (SELECT 1 FROM ars_test.students s WHERE s.student_id = e.student_id)');
  check_zero('enrollments without a section', 'SELECT COUNT(*) FROM ars_test.enrollments e WHERE NOT EXISTS (SELECT 1 FROM ars_test.course_offerings o WHERE o.offering_id = e.offering_id)');
  check_zero('sections without a lecturer or course', 'SELECT COUNT(*) FROM ars_test.course_offerings o WHERE NOT EXISTS (SELECT 1 FROM ars_test.lecturers l WHERE l.lecturer_id = o.lecturer_id) OR NOT EXISTS (SELECT 1 FROM ars_test.courses c WHERE c.course_id = o.course_id)');
  check_zero('accounts pointing at a missing student or lecturer', 'SELECT COUNT(*) FROM ars_test.app_users u WHERE (u.student_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM ars_test.students s WHERE s.student_id = u.student_id)) OR (u.lecturer_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM ars_test.lecturers l WHERE l.lecturer_id = u.lecturer_id))');
  DBMS_OUTPUT.PUT_LINE('---- constraints in the copy');
  check_zero('constraints that are not ENABLED', 'SELECT COUNT(*) FROM dba_constraints WHERE owner = ''ARS_TEST'' AND status <> ''ENABLED''');
  check_zero('constraints that are not VALIDATED', 'SELECT COUNT(*) FROM dba_constraints WHERE owner = ''ARS_TEST'' AND validated <> ''VALIDATED''');
  check_zero('duplicate national IDs after masking', 'SELECT COUNT(*) FROM (SELECT national_id FROM ars_test.students GROUP BY national_id HAVING COUNT(*) > 1)');
  SELECT COUNT(*) INTO n FROM dba_constraints WHERE owner = 'ARS_TEST' AND constraint_type = 'R';
  SELECT COUNT(*) INTO v_fk_orig FROM dba_constraints WHERE owner = 'ARS_OWNER' AND constraint_type = 'R';
  DBMS_OUTPUT.PUT_LINE('foreign keys present in the copy: ' || n || '   (original: ' || v_fk_orig || ')');
  IF n = 0 OR n <> v_fk_orig THEN v_ok := FALSE; END IF;
  DBMS_OUTPUT.PUT_LINE('---- sample of the masked copy');
  FOR r IN (SELECT * FROM (SELECT student_id, full_name, national_id, phone FROM ars_test.students ORDER BY student_id) WHERE ROWNUM <= 3) LOOP
    DBMS_OUTPUT.PUT_LINE('  ' || r.student_id || ' | ' || r.full_name || ' | ' || r.national_id || ' | ' || r.phone);
  END LOOP;
  DBMS_OUTPUT.PUT_LINE('T12b RESULT: ' || CASE WHEN v_ok THEN 'PASS (original identifiers replaced, keys and relationships intact)' ELSE 'FAIL' END);
END;
/
