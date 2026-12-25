ALTER SESSION SET CONTAINER = FREEPDB1;
ADMINISTER KEY MANAGEMENT SET KEYSTORE OPEN IDENTIFIED BY "&wpwd";
DECLARE
  v_dir VARCHAR2(500);
  v_n   NUMBER;
BEGIN
  SELECT COUNT(*) INTO v_n FROM dba_tablespaces WHERE tablespace_name = 'ARS_SECURE';
  IF v_n = 0 THEN
    SELECT SUBSTR(file_name, 1, INSTR(file_name, '\', -1)) INTO v_dir
      FROM dba_data_files WHERE tablespace_name = 'USERS' AND ROWNUM = 1;
    EXECUTE IMMEDIATE 'CREATE TABLESPACE ars_secure DATAFILE ''' || v_dir || 'ars_secure01.dbf'' SIZE 100M '
      || 'AUTOEXTEND ON NEXT 20M MAXSIZE 1G ENCRYPTION USING ''AES256'' DEFAULT STORAGE (ENCRYPT)';
    DBMS_OUTPUT.PUT_LINE('Encrypted tablespace ARS_SECURE created.');
  ELSE
    DBMS_OUTPUT.PUT_LINE('Tablespace ARS_SECURE already exists.');
  END IF;
END;
/
ALTER USER ars_owner DEFAULT TABLESPACE ars_secure QUOTA UNLIMITED ON ars_secure;
BEGIN
  FOR t IN (SELECT table_name FROM dba_tables WHERE owner = 'ARS_OWNER' AND tablespace_name <> 'ARS_SECURE') LOOP
    EXECUTE IMMEDIATE 'ALTER TABLE ars_owner."' || t.table_name || '" MOVE TABLESPACE ars_secure';
    DBMS_OUTPUT.PUT_LINE('moved table ' || t.table_name);
  END LOOP;
  FOR i IN (SELECT index_name FROM dba_indexes WHERE owner = 'ARS_OWNER' AND tablespace_name <> 'ARS_SECURE') LOOP
    EXECUTE IMMEDIATE 'ALTER INDEX ars_owner."' || i.index_name || '" REBUILD TABLESPACE ars_secure';
    DBMS_OUTPUT.PUT_LINE('rebuilt index ' || i.index_name);
  END LOOP;
END;
/
