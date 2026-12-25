-- =====================================================================
-- vpd.sql  (M3)  -  Virtual Private Database policies (SR04)
-- Run as SYS inside the PDB. Policies apply to SELECT on the base tables, so they also apply
-- to the approved views and to the queries inside ARS_API (the session user stays APP_USER).
-- Default is DENY: with no identity in ARS_CTX, every policy returns "1 = 2" (no rows).
-- Exempt: ARS_OWNER (maintenance, seed) and SYS.
-- TRUST LIMIT: ARS_CTX is set by the application through ARS_SEC. It is not independent proof of
-- identity to the database; VPD narrows the damage of a bug or an IDOR, it does not stop a fully
-- compromised backend. Documented in the report.
-- =====================================================================
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
SET DEFINE OFF

CREATE OR REPLACE PACKAGE ars_owner.ars_vpd AS
  FUNCTION enrollments_pred (p_schema IN VARCHAR2, p_object IN VARCHAR2) RETURN VARCHAR2;
  FUNCTION students_pred    (p_schema IN VARCHAR2, p_object IN VARCHAR2) RETURN VARCHAR2;
  FUNCTION registrar_pred   (p_schema IN VARCHAR2, p_object IN VARCHAR2) RETURN VARCHAR2;
  FUNCTION auditor_pred     (p_schema IN VARCHAR2, p_object IN VARCHAR2) RETURN VARCHAR2;
END ars_vpd;
/
CREATE OR REPLACE PACKAGE BODY ars_owner.ars_vpd AS
  FUNCTION is_owner RETURN BOOLEAN IS
  BEGIN RETURN SYS_CONTEXT('USERENV', 'SESSION_USER') = 'ARS_OWNER'; END;

  FUNCTION enrollments_pred (p_schema IN VARCHAR2, p_object IN VARCHAR2) RETURN VARCHAR2 IS
    v_role VARCHAR2(20) := SYS_CONTEXT('ARS_CTX', 'ROLE');
  BEGIN
    IF is_owner THEN RETURN NULL; END IF;
    IF v_role = 'STUDENT' THEN
      RETURN 'student_id = TO_NUMBER(SYS_CONTEXT(''ARS_CTX'', ''STUDENT_ID''))';
    ELSIF v_role = 'LECTURER' THEN
      RETURN 'offering_id IN (SELECT offering_id FROM ars_owner.course_offerings '
          || 'WHERE lecturer_id = TO_NUMBER(SYS_CONTEXT(''ARS_CTX'', ''LECTURER_ID'')))';
    ELSIF v_role = 'REGISTRAR' THEN
      RETURN NULL;
    END IF;
    RETURN '1 = 2';
  END;

  FUNCTION students_pred (p_schema IN VARCHAR2, p_object IN VARCHAR2) RETURN VARCHAR2 IS
    v_role VARCHAR2(20) := SYS_CONTEXT('ARS_CTX', 'ROLE');
  BEGIN
    IF is_owner THEN RETURN NULL; END IF;
    IF v_role = 'STUDENT' THEN
      RETURN 'student_id = TO_NUMBER(SYS_CONTEXT(''ARS_CTX'', ''STUDENT_ID''))';
    ELSIF v_role = 'LECTURER' THEN      -- only students enrolled in the lecturer's own sections (enrollments VPD applies inside)
      RETURN 'student_id IN (SELECT student_id FROM ars_owner.enrollments)';
    ELSIF v_role = 'REGISTRAR' THEN
      RETURN NULL;
    END IF;
    RETURN '1 = 2';
  END;

  FUNCTION registrar_pred (p_schema IN VARCHAR2, p_object IN VARCHAR2) RETURN VARCHAR2 IS
  BEGIN
    IF is_owner OR SYS_CONTEXT('ARS_CTX', 'ROLE') = 'REGISTRAR' THEN RETURN NULL; END IF;
    RETURN '1 = 2';
  END;

  FUNCTION auditor_pred (p_schema IN VARCHAR2, p_object IN VARCHAR2) RETURN VARCHAR2 IS
  BEGIN
    IF is_owner OR SYS_CONTEXT('ARS_CTX', 'ROLE') = 'AUDITOR' THEN RETURN NULL; END IF;
    RETURN '1 = 2';
  END;
END ars_vpd;
/
SHOW ERRORS

BEGIN
  FOR p IN (SELECT object_name, policy_name FROM dba_policies
             WHERE object_owner = 'ARS_OWNER' AND policy_name LIKE 'ARS_VPD%') LOOP
    DBMS_RLS.DROP_POLICY('ARS_OWNER', p.object_name, p.policy_name);
  END LOOP;

  DBMS_RLS.ADD_POLICY(object_schema => 'ARS_OWNER', object_name => 'ENROLLMENTS', policy_name => 'ARS_VPD_ENROLLMENTS',
    function_schema => 'ARS_OWNER', policy_function => 'ARS_VPD.ENROLLMENTS_PRED', statement_types => 'SELECT', update_check => FALSE, enable => TRUE);
  DBMS_RLS.ADD_POLICY(object_schema => 'ARS_OWNER', object_name => 'STUDENTS', policy_name => 'ARS_VPD_STUDENTS',
    function_schema => 'ARS_OWNER', policy_function => 'ARS_VPD.STUDENTS_PRED', statement_types => 'SELECT', update_check => FALSE, enable => TRUE);
  DBMS_RLS.ADD_POLICY(object_schema => 'ARS_OWNER', object_name => 'GRADE_CHANGE_REQUESTS', policy_name => 'ARS_VPD_GCR',
    function_schema => 'ARS_OWNER', policy_function => 'ARS_VPD.REGISTRAR_PRED', statement_types => 'SELECT', update_check => FALSE, enable => TRUE);
  DBMS_RLS.ADD_POLICY(object_schema => 'ARS_OWNER', object_name => 'GRADE_AUDIT', policy_name => 'ARS_VPD_GRADE_AUDIT',
    function_schema => 'ARS_OWNER', policy_function => 'ARS_VPD.AUDITOR_PRED', statement_types => 'SELECT', update_check => FALSE, enable => TRUE);
  DBMS_RLS.ADD_POLICY(object_schema => 'ARS_OWNER', object_name => 'SECURITY_EVENTS', policy_name => 'ARS_VPD_SEC_EVENTS',
    function_schema => 'ARS_OWNER', policy_function => 'ARS_VPD.AUDITOR_PRED', statement_types => 'SELECT', update_check => FALSE, enable => TRUE);
END;
/
PROMPT vpd.sql done.
