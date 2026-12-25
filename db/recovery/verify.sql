-- verify.sql (M4, T12a): compares ARS_OWNER with the restored ARS_TEST: row counts and a content hash per table.
SET SERVEROUTPUT ON SIZE UNLIMITED
DECLARE
  v_expr  VARCHAR2(4000);
  n1 NUMBER; h1 NUMBER; n2 NUMBER; h2 NUMBER;
  v_ok    BOOLEAN := TRUE;
  v_count NUMBER := 0;
BEGIN
  DBMS_OUTPUT.PUT_LINE(RPAD('TABLE', 24) || RPAD('ROWS ORIGINAL', 15) || RPAD('ROWS COPY', 12) || RPAD('HASH ORIGINAL', 20) || RPAD('HASH COPY', 20) || 'RESULT');
  FOR t IN (SELECT table_name FROM dba_tables WHERE owner = 'ARS_OWNER' ORDER BY table_name) LOOP
    v_expr := NULL;
    FOR c IN (SELECT column_name FROM dba_tab_columns WHERE owner = 'ARS_OWNER' AND table_name = t.table_name ORDER BY column_id) LOOP
      v_expr := v_expr || CASE WHEN v_expr IS NOT NULL THEN '||''|''||' END || 'NVL(TO_CHAR("' || c.column_name || '"),''~'')';
    END LOOP;
    EXECUTE IMMEDIATE 'SELECT COUNT(*), NVL(SUM(ORA_HASH(' || v_expr || ')), 0) FROM ars_owner."' || t.table_name || '"' INTO n1, h1;
    BEGIN
      EXECUTE IMMEDIATE 'SELECT COUNT(*), NVL(SUM(ORA_HASH(' || v_expr || ')), 0) FROM ars_test."' || t.table_name || '"' INTO n2, h2;
    EXCEPTION WHEN OTHERS THEN n2 := -1; h2 := -1;
    END;
    v_count := v_count + 1;
    IF n1 <> n2 OR h1 <> h2 THEN v_ok := FALSE; END IF;
    DBMS_OUTPUT.PUT_LINE(RPAD(t.table_name, 24) || RPAD(n1, 15) || RPAD(n2, 12) || RPAD(h1, 20) || RPAD(h2, 20) || CASE WHEN n1 = n2 AND h1 = h2 THEN 'MATCH' ELSE 'DIFFERENT' END);
  END LOOP;
  DBMS_OUTPUT.PUT_LINE('T12a RESULT: ' || CASE WHEN v_ok AND v_count > 0 THEN 'PASS (' || v_count || ' tables: counts and content hashes identical)' ELSE 'FAIL' END);
END;
/
