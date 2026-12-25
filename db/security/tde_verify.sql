PROMPT ---- the keystore (expected: OPEN, type AUTOLOGIN after the restart)
SELECT con_id, wrl_type, status, wallet_type FROM v$encryption_wallet ORDER BY con_id;
ALTER SESSION SET CONTAINER = FREEPDB1;
PROMPT ---- tablespaces (expected: ARS_SECURE encrypted = YES)
SELECT tablespace_name, encrypted FROM dba_tablespaces WHERE tablespace_name IN ('USERS', 'ARS_SECURE') ORDER BY 1;
PROMPT ---- encryption algorithm
SELECT t.name, e.encryptionalg FROM v$tablespace t JOIN v$encrypted_tablespaces e ON e.ts# = t.ts#;
PROMPT ---- where the data lives (expected: every ARS_OWNER table and index in ARS_SECURE)
SELECT tablespace_name, COUNT(*) AS tables FROM dba_tables WHERE owner = 'ARS_OWNER' GROUP BY tablespace_name;
SELECT tablespace_name, status, COUNT(*) AS indexes FROM dba_indexes WHERE owner = 'ARS_OWNER' GROUP BY tablespace_name, status;
PROMPT ---- LIMIT: TDE is transparent. An authorised database user still reads clear text
SELECT student_id, national_id FROM ars_owner.students ORDER BY student_id FETCH FIRST 3 ROWS ONLY;
DECLARE
  v_ts NUMBER; v_t NUMBER; v_i NUMBER;
BEGIN
  SELECT COUNT(*) INTO v_ts FROM dba_tablespaces WHERE tablespace_name = 'ARS_SECURE' AND encrypted = 'YES';
  SELECT COUNT(*) INTO v_t FROM dba_tables WHERE owner = 'ARS_OWNER' AND tablespace_name <> 'ARS_SECURE';
  SELECT COUNT(*) INTO v_i FROM dba_indexes WHERE owner = 'ARS_OWNER' AND tablespace_name <> 'ARS_SECURE';
  DBMS_OUTPUT.PUT_LINE('T11 RESULT: ' || CASE WHEN v_ts = 1 AND v_t = 0 AND v_i = 0
    THEN 'PASS (all academic tables and indexes are in the AES-256 encrypted tablespace ARS_SECURE)' ELSE 'FAIL' END);
END;
/
