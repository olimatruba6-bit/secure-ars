-- =====================================================================
-- api_packages.sql  (M3)  -  approved views + the ARS_API interface
-- Run as SYS inside the PDB (run_m3.sql does it). Every object is created in ARS_OWNER.
-- =====================================================================
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
SET DEFINE OFF

-- ---------------------------------------------------------------------
-- 1. Approved read-only views (APP_USER reads ONLY these, never the base tables).
--    Row-level rules are added by VPD (vpd.sql) on the base tables underneath.
-- ---------------------------------------------------------------------
-- sensitive columns are returned only to a student (own row, by VPD) and to registrars; other roles get NULL
CREATE OR REPLACE VIEW ars_owner.v_students AS
  SELECT student_id, full_name,
         CASE WHEN SYS_CONTEXT('ARS_CTX', 'ROLE') IN ('STUDENT', 'REGISTRAR') THEN national_id END AS national_id,
         CASE WHEN SYS_CONTEXT('ARS_CTX', 'ROLE') IN ('STUDENT', 'REGISTRAR') THEN dob END         AS dob,
         CASE WHEN SYS_CONTEXT('ARS_CTX', 'ROLE') IN ('STUDENT', 'REGISTRAR') THEN phone END       AS phone
    FROM ars_owner.students;
-- names only: used for class lists; it never references national_id, so FGA does not report these reads
CREATE OR REPLACE VIEW ars_owner.v_student_names AS
  SELECT student_id, full_name FROM ars_owner.students;
CREATE OR REPLACE VIEW ars_owner.v_lecturers AS
  SELECT lecturer_id, full_name, department FROM ars_owner.lecturers;
CREATE OR REPLACE VIEW ars_owner.v_courses AS
  SELECT course_id, code, title, credit_hours FROM ars_owner.courses;
CREATE OR REPLACE VIEW ars_owner.v_course_offerings AS
  SELECT offering_id, course_id, lecturer_id, term, section_no, status FROM ars_owner.course_offerings;
CREATE OR REPLACE VIEW ars_owner.v_enrollments AS
  SELECT enrollment_id, student_id, offering_id, grade FROM ars_owner.enrollments;
CREATE OR REPLACE VIEW ars_owner.v_grade_change_requests AS
  SELECT request_id, enrollment_id, proposed_grade, reason, requested_by, reviewed_by, status, requested_at, reviewed_at
    FROM ars_owner.grade_change_requests;
-- no password_hash here; visible to registrars only
CREATE OR REPLACE VIEW ars_owner.v_app_users AS
  SELECT user_id, username, app_role, active, failed_attempts, locked_until, student_id, lecturer_id
    FROM ars_owner.app_users
   WHERE SYS_CONTEXT('ARS_CTX', 'ROLE') = 'REGISTRAR';
CREATE OR REPLACE VIEW ars_owner.v_security_events AS
  SELECT event_id, actor, event_type, outcome, event_time, source_ip, details FROM ars_owner.security_events;
CREATE OR REPLACE VIEW ars_owner.v_grade_audit AS
  SELECT event_id, enrollment_id, old_grade, new_grade, actor, event_time, reason FROM ars_owner.grade_audit;

-- ---------------------------------------------------------------------
-- 2. ARS_SEC: sets the session identity (Application Context ARS_CTX).
--    The backend passes ONLY a user id; role and student/lecturer ids are read from APP_USERS here,
--    so the role is never taken from the client or the request.
--    TRUST LIMIT: a compromised backend could still ask for any user id (see report).
-- ---------------------------------------------------------------------
CREATE OR REPLACE PACKAGE ars_owner.ars_sec AS
  PROCEDURE set_identity (p_user_id IN NUMBER);
  PROCEDURE clear_identity;
END ars_sec;
/
CREATE OR REPLACE PACKAGE BODY ars_owner.ars_sec AS
  PROCEDURE set_identity (p_user_id IN NUMBER) IS
    v_name   VARCHAR2(50);
    v_role   VARCHAR2(20);
    v_stu    NUMBER;
    v_lec    NUMBER;
  BEGIN
    DBMS_SESSION.CLEAR_ALL_CONTEXT('ARS_CTX');
    SELECT username, app_role, student_id, lecturer_id
      INTO v_name, v_role, v_stu, v_lec
      FROM ars_owner.app_users
     WHERE user_id = p_user_id AND active = 1;
    DBMS_SESSION.SET_CONTEXT('ARS_CTX', 'USER_ID',     TO_CHAR(p_user_id));
    DBMS_SESSION.SET_CONTEXT('ARS_CTX', 'USERNAME',    v_name);
    DBMS_SESSION.SET_CONTEXT('ARS_CTX', 'ROLE',        v_role);
    DBMS_SESSION.SET_CONTEXT('ARS_CTX', 'STUDENT_ID',  TO_CHAR(v_stu));
    DBMS_SESSION.SET_CONTEXT('ARS_CTX', 'LECTURER_ID', TO_CHAR(v_lec));
    DBMS_SESSION.SET_IDENTIFIER(SUBSTR(v_name, 1, 64));   -- CLIENT_IDENTIFIER for Unified Auditing / FGA
  EXCEPTION
    WHEN NO_DATA_FOUND THEN              -- unknown or disabled user: no identity at all
      DBMS_SESSION.CLEAR_IDENTIFIER;
  END set_identity;

  PROCEDURE clear_identity IS
  BEGIN
    DBMS_SESSION.CLEAR_ALL_CONTEXT('ARS_CTX');
    DBMS_SESSION.CLEAR_IDENTIFIER;
  END clear_identity;
END ars_sec;
/

CREATE OR REPLACE CONTEXT ars_ctx USING ars_owner.ars_sec;

-- ---------------------------------------------------------------------
-- 3. ARS_AUDIT_CTX (replaces the M2 version): carries the reason for the grade-change trigger.
--    The CLIENT_IDENTIFIER is now managed by ARS_SEC and is no longer touched here.
-- ---------------------------------------------------------------------
CREATE OR REPLACE PACKAGE ars_owner.ars_audit_ctx AS
  PROCEDURE set_context (p_actor IN VARCHAR2, p_reason IN VARCHAR2);
  PROCEDURE clear_context;
  FUNCTION  actor  RETURN VARCHAR2;
  FUNCTION  reason RETURN VARCHAR2;
END ars_audit_ctx;
/
CREATE OR REPLACE PACKAGE BODY ars_owner.ars_audit_ctx AS
  g_actor  VARCHAR2(100);
  g_reason VARCHAR2(400);
  PROCEDURE set_context (p_actor IN VARCHAR2, p_reason IN VARCHAR2) IS
  BEGIN g_actor := SUBSTR(p_actor, 1, 64); g_reason := SUBSTR(p_reason, 1, 400); END;
  PROCEDURE clear_context IS BEGIN g_actor := NULL; g_reason := NULL; END;
  FUNCTION actor  RETURN VARCHAR2 IS BEGIN RETURN g_actor;  END;
  FUNCTION reason RETURN VARCHAR2 IS BEGIN RETURN g_reason; END;
END ars_audit_ctx;
/

-- ---------------------------------------------------------------------
-- 4. ARS_API: the ONLY way APP_USER changes data. Each write checks the role from ARS_CTX.
--    Error -20010 = not authorised, -20011..-20019 = not allowed in the current state.
-- ---------------------------------------------------------------------
CREATE OR REPLACE PACKAGE ars_owner.ars_api AS
  -- before login (no identity yet)
  FUNCTION  get_login (p_username IN VARCHAR2) RETURN SYS_REFCURSOR;
  PROCEDURE reset_failures (p_user_id IN NUMBER);
  PROCEDURE save_failure (p_user_id IN NUMBER, p_attempts IN NUMBER, p_locked_until IN TIMESTAMP);
  FUNCTION  is_active (p_user_id IN NUMBER) RETURN NUMBER;
  PROCEDURE log_event (p_actor IN VARCHAR2, p_type IN VARCHAR2, p_outcome IN VARCHAR2, p_ip IN VARCHAR2, p_details IN VARCHAR2);
  -- registrar
  FUNCTION  set_user_active (p_user_id IN NUMBER, p_active IN NUMBER) RETURN NUMBER;
  FUNCTION  create_student (p_name IN VARCHAR2, p_nid IN VARCHAR2, p_dob IN DATE, p_phone IN VARCHAR2) RETURN NUMBER;
  FUNCTION  update_student (p_id IN NUMBER, p_name IN VARCHAR2, p_nid IN VARCHAR2, p_dob IN DATE, p_phone IN VARCHAR2) RETURN NUMBER;
  FUNCTION  create_course (p_code IN VARCHAR2, p_title IN VARCHAR2, p_credits IN NUMBER) RETURN NUMBER;
  FUNCTION  update_course (p_id IN NUMBER, p_code IN VARCHAR2, p_title IN VARCHAR2, p_credits IN NUMBER) RETURN NUMBER;
  FUNCTION  create_offering (p_course IN NUMBER, p_lecturer IN NUMBER, p_term IN VARCHAR2, p_section IN NUMBER) RETURN NUMBER;
  FUNCTION  update_open_offering (p_id IN NUMBER, p_course IN NUMBER, p_lecturer IN NUMBER, p_term IN VARCHAR2, p_section IN NUMBER) RETURN NUMBER;
  FUNCTION  enroll_if_open (p_student IN NUMBER, p_offering IN NUMBER) RETURN NUMBER;
  FUNCTION  create_grade_change (p_enrollment IN NUMBER, p_proposed IN NUMBER, p_reason IN VARCHAR2) RETURN NUMBER;
  FUNCTION  mark_reviewed (p_request IN NUMBER, p_status IN VARCHAR2) RETURN NUMBER;
  FUNCTION  apply_approved_grade (p_enrollment IN NUMBER, p_grade IN NUMBER, p_reason IN VARCHAR2) RETURN NUMBER;
  -- lecturer
  FUNCTION  set_grade_lecturer (p_enrollment IN NUMBER, p_offering IN NUMBER, p_grade IN NUMBER) RETURN NUMBER;
  -- lecturer (OPEN -> SUBMITTED) or registrar (SUBMITTED -> PUBLISHED)
  FUNCTION  change_status (p_offering IN NUMBER, p_from IN VARCHAR2, p_to IN VARCHAR2) RETURN NUMBER;
END ars_api;
/
CREATE OR REPLACE PACKAGE BODY ars_owner.ars_api AS
  FUNCTION ctx_role RETURN VARCHAR2 IS BEGIN RETURN SYS_CONTEXT('ARS_CTX', 'ROLE'); END;
  FUNCTION ctx_user RETURN NUMBER   IS BEGIN RETURN TO_NUMBER(SYS_CONTEXT('ARS_CTX', 'USER_ID')); END;
  FUNCTION ctx_lecturer RETURN NUMBER IS BEGIN RETURN TO_NUMBER(SYS_CONTEXT('ARS_CTX', 'LECTURER_ID')); END;
  PROCEDURE require_role (p_role IN VARCHAR2) IS
  BEGIN
    IF ctx_role IS NULL OR ctx_role <> p_role THEN
      RAISE_APPLICATION_ERROR(-20010, 'Not authorised');
    END IF;
  END;

  -- ---- before login --------------------------------------------------
  FUNCTION get_login (p_username IN VARCHAR2) RETURN SYS_REFCURSOR IS
    c SYS_REFCURSOR;
  BEGIN
    OPEN c FOR
      SELECT user_id, username, password_hash, app_role, active, failed_attempts, locked_until, student_id, lecturer_id
        FROM ars_owner.app_users WHERE username = p_username;
    RETURN c;
  END;

  PROCEDURE reset_failures (p_user_id IN NUMBER) IS
  BEGIN
    UPDATE ars_owner.app_users SET failed_attempts = 0, locked_until = NULL WHERE user_id = p_user_id;
  END;

  PROCEDURE save_failure (p_user_id IN NUMBER, p_attempts IN NUMBER, p_locked_until IN TIMESTAMP) IS
  BEGIN
    UPDATE ars_owner.app_users SET failed_attempts = p_attempts, locked_until = p_locked_until WHERE user_id = p_user_id;
  END;

  FUNCTION is_active (p_user_id IN NUMBER) RETURN NUMBER IS
    n NUMBER;
  BEGIN
    SELECT COUNT(*) INTO n FROM ars_owner.app_users WHERE user_id = p_user_id AND active = 1;
    RETURN n;
  END;

  PROCEDURE log_event (p_actor IN VARCHAR2, p_type IN VARCHAR2, p_outcome IN VARCHAR2, p_ip IN VARCHAR2, p_details IN VARCHAR2) IS
  BEGIN
    INSERT INTO ars_owner.security_events (actor, event_type, outcome, source_ip, details)
    VALUES (SUBSTR(p_actor, 1, 100), p_type, p_outcome, SUBSTR(p_ip, 1, 45), SUBSTR(p_details, 1, 200));
  END;

  -- ---- registrar -----------------------------------------------------
  FUNCTION set_user_active (p_user_id IN NUMBER, p_active IN NUMBER) RETURN NUMBER IS
  BEGIN
    require_role('REGISTRAR');
    UPDATE ars_owner.app_users SET active = p_active, failed_attempts = 0, locked_until = NULL WHERE user_id = p_user_id;
    RETURN SQL%ROWCOUNT;
  END;

  FUNCTION create_student (p_name IN VARCHAR2, p_nid IN VARCHAR2, p_dob IN DATE, p_phone IN VARCHAR2) RETURN NUMBER IS
  BEGIN
    require_role('REGISTRAR');
    INSERT INTO ars_owner.students (full_name, national_id, dob, phone) VALUES (p_name, p_nid, p_dob, p_phone);
    RETURN SQL%ROWCOUNT;
  END;

  FUNCTION update_student (p_id IN NUMBER, p_name IN VARCHAR2, p_nid IN VARCHAR2, p_dob IN DATE, p_phone IN VARCHAR2) RETURN NUMBER IS
  BEGIN
    require_role('REGISTRAR');
    UPDATE ars_owner.students SET full_name = p_name, national_id = p_nid, dob = p_dob, phone = p_phone WHERE student_id = p_id;
    RETURN SQL%ROWCOUNT;
  END;

  FUNCTION create_course (p_code IN VARCHAR2, p_title IN VARCHAR2, p_credits IN NUMBER) RETURN NUMBER IS
  BEGIN
    require_role('REGISTRAR');
    INSERT INTO ars_owner.courses (code, title, credit_hours) VALUES (UPPER(TRIM(p_code)), TRIM(p_title), p_credits);
    RETURN SQL%ROWCOUNT;
  END;

  FUNCTION update_course (p_id IN NUMBER, p_code IN VARCHAR2, p_title IN VARCHAR2, p_credits IN NUMBER) RETURN NUMBER IS
  BEGIN
    require_role('REGISTRAR');
    UPDATE ars_owner.courses SET code = UPPER(TRIM(p_code)), title = TRIM(p_title), credit_hours = p_credits WHERE course_id = p_id;
    RETURN SQL%ROWCOUNT;
  END;

  FUNCTION create_offering (p_course IN NUMBER, p_lecturer IN NUMBER, p_term IN VARCHAR2, p_section IN NUMBER) RETURN NUMBER IS
  BEGIN
    require_role('REGISTRAR');
    INSERT INTO ars_owner.course_offerings (course_id, lecturer_id, term, section_no) VALUES (p_course, p_lecturer, p_term, p_section);
    RETURN SQL%ROWCOUNT;
  END;

  FUNCTION update_open_offering (p_id IN NUMBER, p_course IN NUMBER, p_lecturer IN NUMBER, p_term IN VARCHAR2, p_section IN NUMBER) RETURN NUMBER IS
  BEGIN
    require_role('REGISTRAR');
    UPDATE ars_owner.course_offerings
       SET course_id = p_course, lecturer_id = p_lecturer, term = p_term, section_no = p_section
     WHERE offering_id = p_id AND status = 'OPEN';
    RETURN SQL%ROWCOUNT;
  END;

  FUNCTION enroll_if_open (p_student IN NUMBER, p_offering IN NUMBER) RETURN NUMBER IS
  BEGIN
    require_role('REGISTRAR');
    INSERT INTO ars_owner.enrollments (student_id, offering_id)
      SELECT p_student, offering_id FROM ars_owner.course_offerings WHERE offering_id = p_offering AND status = 'OPEN';
    RETURN SQL%ROWCOUNT;
  END;

  FUNCTION create_grade_change (p_enrollment IN NUMBER, p_proposed IN NUMBER, p_reason IN VARCHAR2) RETURN NUMBER IS
    v_status VARCHAR2(12);
    v_user   NUMBER;
  BEGIN
    require_role('REGISTRAR');
    v_user := ctx_user;
    BEGIN
      SELECT o.status INTO v_status
        FROM ars_owner.enrollments e JOIN ars_owner.course_offerings o ON o.offering_id = e.offering_id
       WHERE e.enrollment_id = p_enrollment;
    EXCEPTION WHEN NO_DATA_FOUND THEN
      RAISE_APPLICATION_ERROR(-20011, 'Enrollment not found');
    END;
    IF v_status = 'OPEN' THEN
      RAISE_APPLICATION_ERROR(-20012, 'Section is still OPEN');
    END IF;
    INSERT INTO ars_owner.grade_change_requests (enrollment_id, proposed_grade, reason, requested_by)
    VALUES (p_enrollment, p_proposed, TRIM(p_reason), v_user);
    RETURN SQL%ROWCOUNT;
  END;

  FUNCTION mark_reviewed (p_request IN NUMBER, p_status IN VARCHAR2) RETURN NUMBER IS
    v_user NUMBER;
  BEGIN
    require_role('REGISTRAR');
    v_user := ctx_user;
    UPDATE ars_owner.grade_change_requests
       SET status = p_status, reviewed_by = v_user, reviewed_at = SYSTIMESTAMP
     WHERE request_id = p_request AND status = 'PENDING' AND requested_by <> v_user;   -- four-eyes rule
    RETURN SQL%ROWCOUNT;
  END;

  FUNCTION apply_approved_grade (p_enrollment IN NUMBER, p_grade IN NUMBER, p_reason IN VARCHAR2) RETURN NUMBER IS
    n NUMBER;
  BEGIN
    require_role('REGISTRAR');
    ars_audit_ctx.set_context(SYS_CONTEXT('ARS_CTX', 'USERNAME'), p_reason);
    BEGIN
      UPDATE ars_owner.enrollments SET grade = p_grade WHERE enrollment_id = p_enrollment;
      n := SQL%ROWCOUNT;
    EXCEPTION WHEN OTHERS THEN
      ars_audit_ctx.clear_context;
      RAISE;
    END;
    ars_audit_ctx.clear_context;
    RETURN n;
  END;

  -- ---- lecturer ------------------------------------------------------
  FUNCTION set_grade_lecturer (p_enrollment IN NUMBER, p_offering IN NUMBER, p_grade IN NUMBER) RETURN NUMBER IS
    v_owner  NUMBER;
    v_status VARCHAR2(12);
    n        NUMBER;
  BEGIN
    require_role('LECTURER');
    BEGIN
      SELECT lecturer_id, status INTO v_owner, v_status FROM ars_owner.course_offerings WHERE offering_id = p_offering;
    EXCEPTION WHEN NO_DATA_FOUND THEN
      RAISE_APPLICATION_ERROR(-20010, 'Not authorised');
    END;
    IF v_owner <> ctx_lecturer THEN
      RAISE_APPLICATION_ERROR(-20010, 'Not authorised');          -- not this lecturer's section
    END IF;
    IF v_status <> 'OPEN' THEN
      RAISE_APPLICATION_ERROR(-20013, 'Grade entry is closed');
    END IF;
    ars_audit_ctx.set_context(SYS_CONTEXT('ARS_CTX', 'USERNAME'), 'Grade entry by lecturer, offering ' || p_offering);
    BEGIN
      UPDATE ars_owner.enrollments SET grade = p_grade WHERE enrollment_id = p_enrollment AND offering_id = p_offering;
      n := SQL%ROWCOUNT;
    EXCEPTION WHEN OTHERS THEN
      ars_audit_ctx.clear_context;
      RAISE;
    END;
    ars_audit_ctx.clear_context;
    RETURN n;
  END;

  FUNCTION change_status (p_offering IN NUMBER, p_from IN VARCHAR2, p_to IN VARCHAR2) RETURN NUMBER IS
    v_owner NUMBER;
    n       NUMBER;
  BEGIN
    IF p_from = 'OPEN' AND p_to = 'SUBMITTED' THEN
      require_role('LECTURER');
      BEGIN
        SELECT lecturer_id INTO v_owner FROM ars_owner.course_offerings WHERE offering_id = p_offering;
      EXCEPTION WHEN NO_DATA_FOUND THEN
        RAISE_APPLICATION_ERROR(-20010, 'Not authorised');
      END;
      IF v_owner <> ctx_lecturer THEN
        RAISE_APPLICATION_ERROR(-20010, 'Not authorised');
      END IF;
      SELECT COUNT(*) INTO n FROM ars_owner.enrollments WHERE offering_id = p_offering AND grade IS NULL;
      IF n > 0 THEN
        RAISE_APPLICATION_ERROR(-20015, 'Every enrolled student must have a grade');
      END IF;
    ELSIF p_from = 'SUBMITTED' AND p_to = 'PUBLISHED' THEN
      require_role('REGISTRAR');
    ELSE
      RAISE_APPLICATION_ERROR(-20014, 'Invalid status change');
    END IF;
    UPDATE ars_owner.course_offerings SET status = p_to WHERE offering_id = p_offering AND status = p_from;
    RETURN SQL%ROWCOUNT;
  END;
END ars_api;
/
SHOW ERRORS PACKAGE BODY ars_owner.ars_api
PROMPT api_packages.sql done.
