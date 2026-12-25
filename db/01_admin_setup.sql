-- =====================================================================
-- 01_admin_setup.sql
-- Run ONCE as an administrator (SYS AS SYSDBA or SYSTEM) connected to the PDB:
--     sql sys@//localhost:1521/FREEPDB1 as sysdba
-- The administrator account is used for lab set-up only, never by the app.
-- Passwords are typed at the prompt; nothing secret is stored in this file.
-- =====================================================================
WHENEVER SQLERROR EXIT FAILURE
SET VERIFY OFF
SET DEFINE ON

BEGIN
  IF SYS_CONTEXT('USERENV','CON_NAME') = 'CDB$ROOT' THEN
    RAISE_APPLICATION_ERROR(-20001, 'Connect to the PDB (e.g. FREEPDB1), not CDB$ROOT.');
  END IF;
END;
/

ACCEPT owner_pwd CHAR PROMPT 'Password for ARS_OWNER (schema owner): ' HIDE
ACCEPT app_pwd   CHAR PROMPT 'Password for APP_USER (application account): ' HIDE

-- Schema owner: owns every table, package and trigger. Never used by the app.
CREATE USER ars_owner IDENTIFIED BY "&owner_pwd"
  DEFAULT TABLESPACE users QUOTA UNLIMITED ON users;
GRANT CREATE SESSION, CREATE TABLE, CREATE VIEW, CREATE SEQUENCE,
      CREATE PROCEDURE, CREATE TRIGGER TO ars_owner;

-- Application account: connect only. Object privileges are granted by the owner
-- (see the end of 02_schema.sql). No SYS/SYSTEM, no system privileges.
CREATE USER app_user IDENTIFIED BY "&app_pwd";
GRANT CREATE SESSION TO app_user;

PROMPT ARS_OWNER and APP_USER created. Next: connect as ARS_OWNER and run 02_schema.sql
