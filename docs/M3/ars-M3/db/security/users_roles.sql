-- =====================================================================
-- users_roles.sql  (M3)  -  least privilege for APP_USER (SR03)
-- Run as SYS inside the PDB, AFTER api_packages.sql and vpd.sql, and with the NEW backend deployed.
-- Result: APP_USER has no privilege on any base table; it can only
--   * SELECT the approved views, and * EXECUTE ARS_API and ARS_SEC.
-- =====================================================================
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
SET DEFINE OFF

-- 1. remove every table-level and column-level grant given in M2
BEGIN
  FOR g IN (SELECT DISTINCT table_name, privilege FROM dba_tab_privs
             WHERE grantee = 'APP_USER' AND owner = 'ARS_OWNER') LOOP
    EXECUTE IMMEDIATE 'REVOKE ' || g.privilege || ' ON ars_owner.' || g.table_name || ' FROM app_user';
  END LOOP;
  FOR g IN (SELECT DISTINCT table_name, privilege FROM dba_col_privs
             WHERE grantee = 'APP_USER' AND owner = 'ARS_OWNER') LOOP
    BEGIN
      EXECUTE IMMEDIATE 'REVOKE ' || g.privilege || ' ON ars_owner.' || g.table_name || ' FROM app_user';
    EXCEPTION WHEN OTHERS THEN NULL;        -- already removed together with the table-level grant
    END;
  END LOOP;
END;
/

-- 2. grant only the approved interfaces
GRANT SELECT ON ars_owner.v_students              TO app_user;
GRANT SELECT ON ars_owner.v_student_names         TO app_user;
GRANT SELECT ON ars_owner.v_lecturers             TO app_user;
GRANT SELECT ON ars_owner.v_courses               TO app_user;
GRANT SELECT ON ars_owner.v_course_offerings      TO app_user;
GRANT SELECT ON ars_owner.v_enrollments           TO app_user;
GRANT SELECT ON ars_owner.v_grade_change_requests TO app_user;
GRANT SELECT ON ars_owner.v_app_users             TO app_user;
GRANT SELECT ON ars_owner.v_security_events       TO app_user;
GRANT SELECT ON ars_owner.v_grade_audit           TO app_user;
GRANT EXECUTE ON ars_owner.ars_api TO app_user;
GRANT EXECUTE ON ars_owner.ars_sec TO app_user;
-- the VPD policy functions are evaluated while APP_USER runs a query
GRANT EXECUTE ON ars_owner.ars_vpd TO app_user;

PROMPT users_roles.sql done.
