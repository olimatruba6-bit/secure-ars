-- =====================================================================
-- 02_schema.sql  -  run as ARS_OWNER:
--     sql ars_owner@//localhost:1521/FREEPDB1 @db/02_schema.sql
-- Tables, constraints, indexes, audit package + trigger, M2 grants.
-- No ON DELETE CASCADE anywhere (BR09). Identity columns for all keys.
-- =====================================================================
WHENEVER SQLERROR EXIT FAILURE
SET DEFINE OFF

CREATE TABLE students (
  student_id   NUMBER GENERATED ALWAYS AS IDENTITY,
  full_name    VARCHAR2(100) NOT NULL,
  national_id  VARCHAR2(10)  NOT NULL,
  dob          DATE          NOT NULL,
  phone        VARCHAR2(15),
  CONSTRAINT pk_students PRIMARY KEY (student_id),
  CONSTRAINT uq_students_national_id UNIQUE (national_id),
  CONSTRAINT ck_students_national_id CHECK (REGEXP_LIKE(national_id, '^[0-9]{10}$')),
  CONSTRAINT ck_students_phone CHECK (phone IS NULL OR REGEXP_LIKE(phone, '^07[0-9]{8}$'))
);

CREATE TABLE lecturers (
  lecturer_id  NUMBER GENERATED ALWAYS AS IDENTITY,
  full_name    VARCHAR2(100) NOT NULL,
  department   VARCHAR2(80)  NOT NULL,
  CONSTRAINT pk_lecturers PRIMARY KEY (lecturer_id)
);

CREATE TABLE courses (
  course_id    NUMBER GENERATED ALWAYS AS IDENTITY,
  code         VARCHAR2(12)  NOT NULL,
  title        VARCHAR2(120) NOT NULL,
  credit_hours NUMBER(1)     NOT NULL,
  CONSTRAINT pk_courses PRIMARY KEY (course_id),
  CONSTRAINT uq_courses_code UNIQUE (code),
  CONSTRAINT ck_courses_credit CHECK (credit_hours BETWEEN 1 AND 6)
);

CREATE TABLE app_users (
  user_id         NUMBER GENERATED ALWAYS AS IDENTITY,
  username        VARCHAR2(50)  NOT NULL,
  password_hash   VARCHAR2(100) NOT NULL,
  app_role        VARCHAR2(20)  NOT NULL,
  active          NUMBER(1)     DEFAULT 1 NOT NULL,
  failed_attempts NUMBER(3)     DEFAULT 0 NOT NULL,
  locked_until    TIMESTAMP,
  student_id      NUMBER,
  lecturer_id     NUMBER,
  created_at      TIMESTAMP DEFAULT SYSTIMESTAMP NOT NULL,
  CONSTRAINT pk_app_users PRIMARY KEY (user_id),
  CONSTRAINT uq_app_users_username UNIQUE (username),
  CONSTRAINT uq_app_users_student UNIQUE (student_id),
  CONSTRAINT uq_app_users_lecturer UNIQUE (lecturer_id),
  CONSTRAINT fk_app_users_student  FOREIGN KEY (student_id)  REFERENCES students (student_id),
  CONSTRAINT fk_app_users_lecturer FOREIGN KEY (lecturer_id) REFERENCES lecturers (lecturer_id),
  CONSTRAINT ck_app_users_username CHECK (username = LOWER(username)),
  CONSTRAINT ck_app_users_role CHECK (app_role IN ('STUDENT','LECTURER','REGISTRAR','AUDITOR')),
  CONSTRAINT ck_app_users_active CHECK (active IN (0,1)),
  CONSTRAINT ck_app_users_identity CHECK (
       (app_role = 'STUDENT'  AND student_id IS NOT NULL AND lecturer_id IS NULL)
    OR (app_role = 'LECTURER' AND lecturer_id IS NOT NULL AND student_id IS NULL)
    OR (app_role IN ('REGISTRAR','AUDITOR') AND student_id IS NULL AND lecturer_id IS NULL))
);

CREATE TABLE course_offerings (
  offering_id  NUMBER GENERATED ALWAYS AS IDENTITY,
  course_id    NUMBER       NOT NULL,
  lecturer_id  NUMBER       NOT NULL,
  term         VARCHAR2(10) NOT NULL,
  section_no   NUMBER(2)    NOT NULL,
  status       VARCHAR2(12) DEFAULT 'OPEN' NOT NULL,
  CONSTRAINT pk_course_offerings PRIMARY KEY (offering_id),
  CONSTRAINT fk_offerings_course   FOREIGN KEY (course_id)   REFERENCES courses (course_id),
  CONSTRAINT fk_offerings_lecturer FOREIGN KEY (lecturer_id) REFERENCES lecturers (lecturer_id),
  CONSTRAINT uq_offerings_section UNIQUE (course_id, term, section_no),
  CONSTRAINT ck_offerings_status CHECK (status IN ('OPEN','SUBMITTED','PUBLISHED')),
  CONSTRAINT ck_offerings_section CHECK (section_no >= 1)
);

CREATE TABLE enrollments (
  enrollment_id NUMBER GENERATED ALWAYS AS IDENTITY,
  student_id    NUMBER NOT NULL,
  offering_id   NUMBER NOT NULL,
  grade         NUMBER(5,2),
  CONSTRAINT pk_enrollments PRIMARY KEY (enrollment_id),
  CONSTRAINT fk_enroll_student  FOREIGN KEY (student_id)  REFERENCES students (student_id),
  CONSTRAINT fk_enroll_offering FOREIGN KEY (offering_id) REFERENCES course_offerings (offering_id),
  CONSTRAINT uq_enroll_student_offering UNIQUE (student_id, offering_id),
  CONSTRAINT ck_enroll_grade CHECK (grade BETWEEN 0 AND 100)
);

CREATE TABLE grade_change_requests (
  request_id     NUMBER GENERATED ALWAYS AS IDENTITY,
  enrollment_id  NUMBER        NOT NULL,
  proposed_grade NUMBER(5,2)   NOT NULL,
  reason         VARCHAR2(400) NOT NULL,
  requested_by   NUMBER        NOT NULL,
  reviewed_by    NUMBER,
  status         VARCHAR2(10)  DEFAULT 'PENDING' NOT NULL,
  requested_at   TIMESTAMP     DEFAULT SYSTIMESTAMP NOT NULL,
  reviewed_at    TIMESTAMP,
  CONSTRAINT pk_grade_change_requests PRIMARY KEY (request_id),
  CONSTRAINT fk_gcr_enrollment FOREIGN KEY (enrollment_id) REFERENCES enrollments (enrollment_id),
  CONSTRAINT fk_gcr_requested_by FOREIGN KEY (requested_by) REFERENCES app_users (user_id),
  CONSTRAINT fk_gcr_reviewed_by  FOREIGN KEY (reviewed_by)  REFERENCES app_users (user_id),
  CONSTRAINT ck_gcr_grade CHECK (proposed_grade BETWEEN 0 AND 100),
  CONSTRAINT ck_gcr_reason CHECK (LENGTH(TRIM(reason)) >= 5),
  CONSTRAINT ck_gcr_status CHECK (status IN ('PENDING','APPROVED','REJECTED')),
  CONSTRAINT ck_gcr_four_eyes CHECK (requested_by <> reviewed_by),
  CONSTRAINT ck_gcr_review_state CHECK (
       (status = 'PENDING' AND reviewed_by IS NULL AND reviewed_at IS NULL)
    OR (status <> 'PENDING' AND reviewed_by IS NOT NULL AND reviewed_at IS NOT NULL))
);

CREATE TABLE grade_audit (
  event_id      NUMBER GENERATED ALWAYS AS IDENTITY,
  enrollment_id NUMBER      NOT NULL,
  old_grade     NUMBER(5,2),
  new_grade     NUMBER(5,2),
  actor         VARCHAR2(100) NOT NULL,
  event_time    TIMESTAMP DEFAULT SYSTIMESTAMP NOT NULL,
  reason        VARCHAR2(400),
  CONSTRAINT pk_grade_audit PRIMARY KEY (event_id),
  CONSTRAINT fk_grade_audit_enrollment FOREIGN KEY (enrollment_id) REFERENCES enrollments (enrollment_id)
);

CREATE TABLE security_events (
  event_id    NUMBER GENERATED ALWAYS AS IDENTITY,
  actor       VARCHAR2(100),
  event_type  VARCHAR2(30) NOT NULL,
  outcome     VARCHAR2(10) NOT NULL,
  event_time  TIMESTAMP DEFAULT SYSTIMESTAMP NOT NULL,
  source_ip   VARCHAR2(45),
  details     VARCHAR2(200),
  CONSTRAINT pk_security_events PRIMARY KEY (event_id),
  CONSTRAINT ck_sec_events_type CHECK (event_type IN
     ('LOGIN','LOGOUT','ACCOUNT_LOCKED','ACCESS_DENIED','GRADE_CHANGE','ACCOUNT_STATUS')),
  CONSTRAINT ck_sec_events_outcome CHECK (outcome IN ('SUCCESS','FAILURE','DENIED'))
);

-- Indexes on foreign keys / frequent filters
CREATE INDEX ix_offerings_lecturer ON course_offerings (lecturer_id);
CREATE INDEX ix_enroll_offering    ON enrollments (offering_id);
CREATE INDEX ix_gcr_enrollment     ON grade_change_requests (enrollment_id, status);
CREATE INDEX ix_gcr_requested_by   ON grade_change_requests (requested_by);
CREATE INDEX ix_gcr_reviewed_by    ON grade_change_requests (reviewed_by);
CREATE INDEX ix_grade_audit_enroll ON grade_audit (enrollment_id);
CREATE INDEX ix_sec_events_time    ON security_events (event_time);

-- ---------------------------------------------------------------------
-- Audit context: lets the backend tell the trigger WHO changed a grade and WHY.
-- LIMITATION (documented for M3): the value is supplied by the application,
-- so it is not independent proof of identity to the database.
-- ---------------------------------------------------------------------
CREATE OR REPLACE PACKAGE ars_audit_ctx AS
  PROCEDURE set_context (p_actor IN VARCHAR2, p_reason IN VARCHAR2);
  PROCEDURE clear_context;
  FUNCTION  actor  RETURN VARCHAR2;
  FUNCTION  reason RETURN VARCHAR2;
END ars_audit_ctx;
/
CREATE OR REPLACE PACKAGE BODY ars_audit_ctx AS
  g_actor  VARCHAR2(100);
  g_reason VARCHAR2(400);
  PROCEDURE set_context (p_actor IN VARCHAR2, p_reason IN VARCHAR2) IS
  BEGIN
    g_actor  := SUBSTR(p_actor, 1, 64);
    g_reason := SUBSTR(p_reason, 1, 400);
    DBMS_SESSION.SET_IDENTIFIER(g_actor);   -- CLIENT_IDENTIFIER, used later by Unified Auditing/FGA
  END;
  PROCEDURE clear_context IS
  BEGIN
    g_actor  := NULL;
    g_reason := NULL;
    DBMS_SESSION.CLEAR_IDENTIFIER;
  END;
  FUNCTION actor  RETURN VARCHAR2 IS BEGIN RETURN g_actor;  END;
  FUNCTION reason RETURN VARCHAR2 IS BEGIN RETURN g_reason; END;
END ars_audit_ctx;
/

-- Grade-change log: written only by this trigger (owner schema).
CREATE OR REPLACE TRIGGER trg_enrollments_grade_audit
AFTER INSERT OR UPDATE OF grade ON enrollments
FOR EACH ROW
WHEN (NVL(OLD.grade, -1) <> NVL(NEW.grade, -1))
BEGIN
  INSERT INTO grade_audit (enrollment_id, old_grade, new_grade, actor, reason)
  VALUES (:NEW.enrollment_id, :OLD.grade, :NEW.grade,
          NVL(ars_audit_ctx.actor, SYS_CONTEXT('USERENV','SESSION_USER')),
          ars_audit_ctx.reason);
END;
/

-- ---------------------------------------------------------------------
-- M2 GRANTS (TEMPORARY). In M2 the backend reads/writes through JDBC with
-- bind variables. In M3 these grants are REVOKED (db/security/users_roles.sql)
-- and replaced by EXECUTE on the ARS_API package + VPD (SR03, SR04).
-- GRADE_AUDIT and SECURITY_EVENTS stay append-only: no UPDATE/DELETE grant.
-- ---------------------------------------------------------------------
GRANT SELECT ON students               TO app_user;
GRANT SELECT ON lecturers              TO app_user;
GRANT SELECT ON courses                TO app_user;
GRANT SELECT ON course_offerings       TO app_user;
GRANT SELECT ON enrollments            TO app_user;
GRANT SELECT ON grade_change_requests  TO app_user;
GRANT SELECT ON grade_audit            TO app_user;
GRANT SELECT ON security_events        TO app_user;
GRANT SELECT ON app_users              TO app_user;
GRANT UPDATE (active, failed_attempts, locked_until) ON app_users TO app_user;
GRANT INSERT, UPDATE ON students           TO app_user;
GRANT INSERT, UPDATE ON courses            TO app_user;
GRANT INSERT, UPDATE ON course_offerings   TO app_user;
GRANT INSERT ON enrollments                TO app_user;
GRANT UPDATE (grade) ON enrollments        TO app_user;
GRANT INSERT ON grade_change_requests      TO app_user;
GRANT UPDATE (status, reviewed_by, reviewed_at) ON grade_change_requests TO app_user;
GRANT INSERT ON security_events            TO app_user;
GRANT EXECUTE ON ars_audit_ctx             TO app_user;

PROMPT Schema created. Next: run db/03_seed.sql (as ARS_OWNER).
