-- =====================================================================
-- run_m3.sql  -  applies the whole M3 database layer and records everything in one evidence file.
--     set ORACLE_SID=FREE
--     sqlplus / as sysdba
--     SQL> ALTER SESSION SET CONTAINER = FREEPDB1;
--     SQL> @db/run_m3.sql
-- IMPORTANT: deploy the new backend first (it must call ARS_API), because users_roles.sql removes
-- APP_USER's direct table access.
-- =====================================================================
SET ECHO ON
SET SERVEROUTPUT ON
SET LINESIZE 200
SET PAGESIZE 100
SET TRIMSPOOL ON
SPOOL evidence/sanitized_logs/M3_setup.log
PROMPT ===== M3 database layer =====
SELECT SYS_CONTEXT('USERENV','CON_NAME') AS container, TO_CHAR(SYSDATE,'YYYY-MM-DD HH24:MI') AS run_time FROM dual;
@db/security/api_packages.sql
@db/security/vpd.sql
@db/security/users_roles.sql
@db/security/audit.sql
@db/security/m3_checks.sql
PROMPT ===== end of M3 database layer =====
SPOOL OFF
