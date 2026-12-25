-- =====================================================================
-- tde_setup.sql  (M4, SR09, test T11)  -  Transparent Data Encryption of the academic data at rest.
-- Run as SYS in the CDB root: sqlplus / as sysdba @db\security\tde_setup.sql <wallet folder>
-- Steps: keystore + master key, an AES-256 encrypted tablespace ARS_SECURE, move every ARS_OWNER table and index
-- into it, auto-login keystore (so the database still opens after a restart), verification.
-- The database is restarted (the wallet location is a static parameter). The wallet is kept OUTSIDE the repository.
-- =====================================================================
SET ECHO ON
SET DEFINE ON
SET VERIFY OFF
SET SERVEROUTPUT ON SIZE UNLIMITED
SET LINESIZE 200 PAGESIZE 100 TRIMSPOOL ON
WHENEVER SQLERROR CONTINUE
DEFINE wallet_dir = &1
ACCEPT wpwd CHAR PROMPT 'Wallet password: ' HIDE
SPOOL evidence/sanitized_logs/M4_tde_setup.log
PROMPT ===== M4: TDE =====
SELECT TO_CHAR(SYSDATE,'YYYY-MM-DD HH24:MI') AS run_time, SYS_CONTEXT('USERENV','CON_NAME') AS container FROM dual;

COLUMN need_restart NEW_VALUE need_restart NOPRINT
SELECT CASE WHEN LOWER(NVL(value,'x')) LIKE LOWER('&wallet_dir%') THEN 'NO' ELSE 'YES' END AS need_restart
  FROM v$parameter WHERE name = 'wallet_root';
COLUMN restart_script NEW_VALUE restart_script NOPRINT
SELECT CASE '&need_restart' WHEN 'YES' THEN 'db/security/tde_restart.sql' ELSE 'db/security/tde_noop.sql' END AS restart_script FROM dual;

PROMPT ---- 1. wallet location (restarts the database once if it is not set yet)
@&restart_script

PROMPT ---- 2. keystore and master key
@db/security/tde_keys.sql

PROMPT ---- 3. encrypted tablespace and moving the data
@db/security/tde_encrypt.sql

PROMPT ---- 4. auto-login keystore and restart (the database must open the keystore by itself)
@db/security/tde_autologin.sql

PROMPT ---- 5. verification
@db/security/tde_verify.sql

PROMPT ===== end of TDE set-up =====
SPOOL OFF
EXIT
