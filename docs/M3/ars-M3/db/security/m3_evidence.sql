-- =====================================================================
-- m3_evidence.sql  (M3)  -  evidence for T4/T5 (refused attempts) and T10 (FGA). Run as SYS.
-- =====================================================================
WHENEVER SQLERROR CONTINUE
SET LINESIZE 200 PAGESIZE 100
COLUMN t FORMAT A14
COLUMN actor FORMAT A10
COLUMN event_type FORMAT A14
COLUMN outcome FORMAT A8
COLUMN details FORMAT A80
COLUMN client_identifier FORMAT A18
ALTER SESSION SET CONTAINER = FREEPDB1;

SPOOL evidence/sanitized_logs/M3_denied_events.log
PROMPT ---- T4 / T5: refused attempts written to SECURITY_EVENTS (newest first)
SELECT TO_CHAR(event_time, 'MM-DD HH24:MI:SS') AS t, actor, event_type, outcome, SUBSTR(details, 1, 80) AS details
  FROM ars_owner.security_events WHERE event_type = 'ACCESS_DENIED' ORDER BY event_id DESC FETCH FIRST 10 ROWS ONLY;
SPOOL OFF

SPOOL evidence/sanitized_logs/M3_fga_after_fix.log
PROMPT ---- T10: reads of national_id recorded by FGA in the last 15 minutes, per user
PROMPT ---- (expected: reg01 appears; lec06 does NOT appear any more, because class lists use V_STUDENT_NAMES)
SELECT client_identifier, COUNT(*) AS reads FROM unified_audit_trail
 WHERE fga_policy_name = 'ARS_FGA_NATIONAL_ID' AND event_timestamp > SYSTIMESTAMP - INTERVAL '15' MINUTE
 GROUP BY client_identifier ORDER BY 1;
SPOOL OFF
EXIT
