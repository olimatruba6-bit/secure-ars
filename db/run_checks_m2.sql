-- =====================================================================
-- run_checks_m2.sql  -  runs the database checks and saves them in ONE evidence file.
-- Does NOT delete anything. Run as SYS inside the PDB:
--     set ORACLE_SID=FREE
--     sqlplus / as sysdba
--     SQL> ALTER SESSION SET CONTAINER = FREEPDB1;
--     SQL> @db/run_checks_m2.sql
-- Output: evidence/sanitized_logs/M2_db_checks.log
-- =====================================================================
SET ECHO ON
SET LINESIZE 200
SET PAGESIZE 100
SET TRIMSPOOL ON
SPOOL evidence/sanitized_logs/M2_db_checks.log
PROMPT ===== M2 database checks =====
SELECT SYS_CONTEXT('USERENV','CON_NAME') AS container, TO_CHAR(SYSDATE,'YYYY-MM-DD HH24:MI') AS run_time FROM dual;
ALTER SESSION SET CURRENT_SCHEMA = ARS_OWNER;
@db/99_m2_checks.sql
PROMPT ===== end of checks =====
SPOOL OFF
