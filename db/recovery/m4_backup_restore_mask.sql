-- =====================================================================
-- m4_backup_restore_mask.sql  (M4, SR11 + SR12, tests T12a / T12b)
-- Run as SYS (run-m4.bat does it). Exports ARS_OWNER with Data Pump, restores it into the TEST schema
-- ARS_TEST, compares row counts and content hashes BEFORE masking (T12a), then masks the COPY ONLY (T12b).
-- =====================================================================
SET ECHO OFF
SET DEFINE OFF
SET SERVEROUTPUT ON SIZE UNLIMITED
SET LINESIZE 220 PAGESIZE 100 TRIMSPOOL ON
WHENEVER SQLERROR CONTINUE
ALTER SESSION SET CONTAINER = FREEPDB1;
SPOOL evidence/sanitized_logs/M4_backup_restore_mask.log
PROMPT ===== M4: export, restore into a test schema, verify, mask =====
SELECT TO_CHAR(SYSDATE,'YYYY-MM-DD HH24:MI') AS run_time FROM dual;

PROMPT ---- 1. Fresh test schema ARS_TEST (schema-only account, no login)
BEGIN
  FOR u IN (SELECT username FROM dba_users WHERE username = 'ARS_TEST') LOOP
    EXECUTE IMMEDIATE 'DROP USER ars_test CASCADE';
  END LOOP;
END;
/
CREATE USER ars_test NO AUTHENTICATION DEFAULT TABLESPACE users QUOTA UNLIMITED ON users;

PROMPT ---- 2. Export of ARS_OWNER (Data Pump, DATA_PUMP_DIR)
DECLARE
  h  NUMBER;
  st VARCHAR2(30);
BEGIN
  h := DBMS_DATAPUMP.OPEN('EXPORT', 'SCHEMA', NULL, 'ARS_EXP_' || TO_CHAR(SYSDATE, 'HH24MISS'));
  DBMS_DATAPUMP.ADD_FILE(h, 'ars_export.dmp', 'DATA_PUMP_DIR', filetype => DBMS_DATAPUMP.KU$_FILE_TYPE_DUMP_FILE, reusefile => 1);
  DBMS_DATAPUMP.ADD_FILE(h, 'ars_export.log', 'DATA_PUMP_DIR', filetype => DBMS_DATAPUMP.KU$_FILE_TYPE_LOG_FILE,  reusefile => 1);
  DBMS_DATAPUMP.METADATA_FILTER(h, 'SCHEMA_EXPR', 'IN (''ARS_OWNER'')');
  DBMS_DATAPUMP.START_JOB(h);
  DBMS_DATAPUMP.WAIT_FOR_JOB(h, st);
  DBMS_OUTPUT.PUT_LINE('Export job finished with state: ' || st);
EXCEPTION WHEN OTHERS THEN
  DBMS_OUTPUT.PUT_LINE('EXPORT ERROR: ' || SQLERRM);
END;
/

PROMPT ---- 3. Import into ARS_TEST (tables, indexes and constraints only: no triggers, packages, views, grants or VPD policies)
DECLARE
  h  NUMBER;
  st VARCHAR2(30);
BEGIN
  h := DBMS_DATAPUMP.OPEN('IMPORT', 'SCHEMA', NULL, 'ARS_IMP_' || TO_CHAR(SYSDATE, 'HH24MISS'));
  DBMS_DATAPUMP.ADD_FILE(h, 'ars_export.dmp', 'DATA_PUMP_DIR', filetype => DBMS_DATAPUMP.KU$_FILE_TYPE_DUMP_FILE);
  DBMS_DATAPUMP.ADD_FILE(h, 'ars_import.log', 'DATA_PUMP_DIR', filetype => DBMS_DATAPUMP.KU$_FILE_TYPE_LOG_FILE, reusefile => 1);
  DBMS_DATAPUMP.METADATA_FILTER(h, 'SCHEMA_EXPR', 'IN (''ARS_OWNER'')');
  DBMS_DATAPUMP.METADATA_REMAP(h, 'REMAP_SCHEMA', 'ARS_OWNER', 'ARS_TEST');
  DBMS_DATAPUMP.METADATA_REMAP(h, 'REMAP_TABLESPACE', 'ARS_SECURE', 'USERS');
  DBMS_DATAPUMP.METADATA_FILTER(h, 'EXCLUDE_PATH_EXPR', 'LIKE ''%TRIGGER%''');
  DBMS_DATAPUMP.METADATA_FILTER(h, 'EXCLUDE_PATH_EXPR', 'LIKE ''%PACKAGE%''');
  DBMS_DATAPUMP.METADATA_FILTER(h, 'EXCLUDE_PATH_EXPR', 'LIKE ''%VIEW%''');
  DBMS_DATAPUMP.METADATA_FILTER(h, 'EXCLUDE_PATH_EXPR', 'LIKE ''%GRANT%''');
  DBMS_DATAPUMP.METADATA_FILTER(h, 'EXCLUDE_PATH_EXPR', 'LIKE ''%RLS%''');
  DBMS_DATAPUMP.METADATA_FILTER(h, 'EXCLUDE_PATH_EXPR', 'LIKE ''%USER%''');
  DBMS_DATAPUMP.START_JOB(h);
  DBMS_DATAPUMP.WAIT_FOR_JOB(h, st);
  DBMS_OUTPUT.PUT_LINE('Import job finished with state: ' || st);
EXCEPTION WHEN OTHERS THEN
  DBMS_OUTPUT.PUT_LINE('IMPORT ERROR: ' || SQLERRM);
END;
/

PROMPT ---- 4. T12a: row counts and content hashes, original against restored copy (BEFORE masking)
@db/recovery/verify.sql

PROMPT ---- 5. T12b: masking the COPY only
@db/recovery/mask.sql

PROMPT ===== end of M4 backup / restore / masking =====
SPOOL OFF
EXIT
