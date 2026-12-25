-- =====================================================================
-- m3_checks.sql  (M3)  -  evidence queries. Run as SYS inside the PDB.
-- =====================================================================
SET ECHO ON
SET LINESIZE 200
SET PAGESIZE 100
COLUMN table_name FORMAT A30
COLUMN privilege FORMAT A12
COLUMN object_name FORMAT A30
COLUMN policy_name FORMAT A28
COLUMN pf_owner FORMAT A12
COLUMN function FORMAT A24
COLUMN policy_column FORMAT A14

PROMPT ---- SR03: APP_USER object privileges (expected: SELECT on v_* views, EXECUTE on ARS_API / ARS_SEC / ARS_VPD, NOTHING on base tables)
SELECT table_name, privilege FROM dba_tab_privs WHERE grantee = 'APP_USER' ORDER BY 1, 2;
PROMPT ---- column-level privileges for APP_USER (expected: no rows)
SELECT table_name, column_name, privilege FROM dba_col_privs WHERE grantee = 'APP_USER';
PROMPT ---- system privileges and roles of APP_USER (expected: CREATE SESSION only)
SELECT privilege FROM dba_sys_privs WHERE grantee = 'APP_USER';
SELECT granted_role FROM dba_role_privs WHERE grantee = 'APP_USER';

PROMPT ---- SR04: VPD policies
SELECT object_name, policy_name, pf_owner, function, sel, enable FROM dba_policies WHERE object_owner = 'ARS_OWNER' ORDER BY 1;

PROMPT ---- SR07: enabled Unified Auditing policies
SELECT policy_name, success, failure FROM audit_unified_enabled_policies WHERE policy_name LIKE 'ARS%' ORDER BY 1;
PROMPT ---- SR07: FGA policy
SELECT object_name, policy_name, policy_column, enabled FROM dba_audit_policies WHERE object_schema = 'ARS_OWNER';

PROMPT ---- the four packages must be VALID, and there must be no invalid objects (expected: no rows for the second query)
SELECT object_name, object_type, status FROM dba_objects WHERE owner = 'ARS_OWNER' AND object_name IN ('ARS_API','ARS_SEC','ARS_VPD','ARS_AUDIT_CTX') ORDER BY 1, 2;
PROMPT ---- invalid objects
SELECT object_name, object_type FROM dba_objects WHERE owner = 'ARS_OWNER' AND status <> 'VALID';
