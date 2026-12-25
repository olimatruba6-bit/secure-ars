-- =====================================================================
-- lab_setup.sql  -  creates the SEPARATE LAB schema for the SQL-injection demonstration (SR05).
-- Run as SYS inside the PDB (FREEPDB1). LAB_DEMO has NO access to ARS_OWNER objects.
--     SQL> ALTER SESSION SET CONTAINER = FREEPDB1;
--     SQL> @lab/isolated_SQLi_demo/lab_setup.sql
-- All data is fictional. Never point this lab at the academic schema.
-- =====================================================================
SET ECHO ON
SET DEFINE ON
SET VERIFY OFF
WHENEVER SQLERROR EXIT FAILURE
BEGIN
  IF SYS_CONTEXT('USERENV','CON_NAME') = 'CDB$ROOT' THEN
    RAISE_APPLICATION_ERROR(-20001, 'Connect to the PDB (FREEPDB1), not CDB$ROOT.');
  END IF;
  FOR u IN (SELECT username FROM dba_users WHERE username = 'LAB_DEMO') LOOP
    EXECUTE IMMEDIATE 'DROP USER lab_demo CASCADE';
  END LOOP;
END;
/
ACCEPT lab_pwd CHAR PROMPT 'Password for LAB_DEMO (lab only): ' HIDE
CREATE USER lab_demo IDENTIFIED BY "&lab_pwd" DEFAULT TABLESPACE users QUOTA 10M ON users;
GRANT CREATE SESSION, CREATE TABLE TO lab_demo;
SET DEFINE OFF

CREATE TABLE lab_demo.lab_students (
  id          NUMBER PRIMARY KEY,
  full_name   VARCHAR2(100) NOT NULL,
  national_id VARCHAR2(10)  NOT NULL
);
-- a second table the search function should NEVER expose (the target of the attack)
CREATE TABLE lab_demo.lab_users (
  username      VARCHAR2(50) PRIMARY KEY,
  password_hash VARCHAR2(64) NOT NULL
);

INSERT INTO lab_demo.lab_students VALUES (1,  'Omar Haddad',   '9800000001');
INSERT INTO lab_demo.lab_students VALUES (2,  'Layla Nasser',  '9800000002');
INSERT INTO lab_demo.lab_students VALUES (3,  'Yazan Khoury',  '9800000003');
INSERT INTO lab_demo.lab_students VALUES (4,  'Lina Saleh',    '9800000004');
INSERT INTO lab_demo.lab_students VALUES (5,  'Khaled Mansour','9800000005');
INSERT INTO lab_demo.lab_students VALUES (6,  'Dana Qasem',    '9800000006');
INSERT INTO lab_demo.lab_students VALUES (7,  'Hamza Barakat', '9800000007');
INSERT INTO lab_demo.lab_students VALUES (8,  'Rana Daoud',    '9800000008');
INSERT INTO lab_demo.lab_users VALUES ('admin',     '9f2c7e41d0aa5b3c8e17f6049a2b1d55');
INSERT INTO lab_demo.lab_users VALUES ('registrar', '3b1a6c9d7e2f40581a9c3d6e7f0b2a14');
COMMIT;
PROMPT LAB_DEMO created with fictional data. Next: run LabSqli.java (see README_SAFETY.md).
