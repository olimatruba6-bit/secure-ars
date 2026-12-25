-- =====================================================================
-- 00_lab_reset.sql  -  LAB ONLY. Run as an administrator connected to the PDB.
-- Drops ONLY the two project users (and everything they own).
-- Stop the Spring Boot backend first (open sessions block DROP USER).
-- =====================================================================
SET SERVEROUTPUT ON
WHENEVER SQLERROR EXIT FAILURE
BEGIN
  IF SYS_CONTEXT('USERENV','CON_NAME') = 'CDB$ROOT' THEN
    RAISE_APPLICATION_ERROR(-20001, 'Connect to the PDB (e.g. FREEPDB1), not CDB$ROOT.');
  END IF;
  FOR u IN (SELECT username FROM dba_users WHERE username IN ('APP_USER','ARS_OWNER')) LOOP
    EXECUTE IMMEDIATE 'DROP USER ' || u.username || ' CASCADE';
    DBMS_OUTPUT.PUT_LINE('Dropped user ' || u.username);
  END LOOP;
END;
/
