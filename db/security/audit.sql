-- =====================================================================
-- audit.sql  (M3)  -  Unified Auditing policies and Fine-Grained Auditing (SR07)
-- Run as SYS inside the PDB.
-- =====================================================================
WHENEVER SQLERROR CONTINUE
SET DEFINE OFF

-- start clean (ignore errors on the first run)
NOAUDIT POLICY ars_data_changes_pol;
DROP AUDIT POLICY ars_data_changes_pol;
NOAUDIT POLICY ars_logon_fail_pol;
DROP AUDIT POLICY ars_logon_fail_pol;
NOAUDIT POLICY ars_user_admin_pol;
DROP AUDIT POLICY ars_user_admin_pol;
WHENEVER SQLERROR EXIT FAILURE ROLLBACK

-- 1. changes to grades, and any attempt to tamper with the two append-only logs
CREATE AUDIT POLICY ars_data_changes_pol
  ACTIONS UPDATE ON ars_owner.enrollments,
          UPDATE ON ars_owner.grade_audit,     DELETE ON ars_owner.grade_audit,
          UPDATE ON ars_owner.security_events, DELETE ON ars_owner.security_events;
AUDIT POLICY ars_data_changes_pol;

-- 2. failed database logons
CREATE AUDIT POLICY ars_logon_fail_pol ACTIONS LOGON;
AUDIT POLICY ars_logon_fail_pol WHENEVER NOT SUCCESSFUL;

-- 3. account and privilege administration
CREATE AUDIT POLICY ars_user_admin_pol ACTIONS CREATE USER, ALTER USER, DROP USER, GRANT, REVOKE;
AUDIT POLICY ars_user_admin_pol;

-- 4. FGA: every read of the national ID column (the condition NULL means "always")
BEGIN
  BEGIN
    DBMS_FGA.DROP_POLICY(object_schema => 'ARS_OWNER', object_name => 'STUDENTS', policy_name => 'ARS_FGA_NATIONAL_ID');
  EXCEPTION WHEN OTHERS THEN NULL;
  END;
  DBMS_FGA.ADD_POLICY(object_schema => 'ARS_OWNER', object_name => 'STUDENTS', policy_name => 'ARS_FGA_NATIONAL_ID',
    audit_column => 'NATIONAL_ID', statement_types => 'SELECT', enable => TRUE);
END;
/
PROMPT audit.sql done.
