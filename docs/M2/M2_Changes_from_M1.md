# Changes from the M1 design (reflected in `docs/M2/M2_ERD.png`)

| Change | Why |
|---|---|
| `SECURITY_EVENTS.details VARCHAR2(200)` added | The auditor needs to see *what* was refused (e.g. `IDOR attempt: student id 57`), not only that something was. |
| `SECURITY_EVENTS.event_type` restricted by CHECK to `LOGIN, LOGOUT, ACCOUNT_LOCKED, ACCESS_DENIED, GRADE_CHANGE, ACCOUNT_STATUS`; `outcome` to `SUCCESS, FAILURE, DENIED` | Fixed vocabulary for filtering and reports. |
| `APP_USERS.created_at` added; `failed_attempts NUMBER(3)`, `locked_until TIMESTAMP` implemented | Lockout after 5 failed logins (BR11). |
| `CK ck_app_users_identity` | Student account => `student_id` only; lecturer account => `lecturer_id` only; registrar/auditor => neither (BR01). |
| `CK ck_app_users_username` (`username = LOWER(username)`) | Usernames are compared case-insensitively. |
| `GRADE_CHANGE_REQUESTS` extra CHECK `ck_gcr_review_state` | A PENDING request has no reviewer; an APPROVED/REJECTED one always has reviewer + time. |
| `LECTURERS.department NOT NULL` | Required attribute. |
| Primary keys are `GENERATED ALWAYS AS IDENTITY` | No application-side key generation. |
| Package `ARS_AUDIT_CTX` + trigger `TRG_ENROLLMENTS_GRADE_AUDIT` (in `02_schema.sql`) | `GRADE_AUDIT` is written only by the trigger in the owner schema; the backend passes actor and reason through the package, and always clears it afterwards (pooled connections). |

## Known M2 limitations (planned for M3)
* **Direct table access.** In M2, `APP_USER` has narrowly scoped table grants (see the end of `02_schema.sql`;
  `GRADE_AUDIT` and `SECURITY_EVENTS` have no UPDATE/DELETE). M3 revokes them and replaces them with `EXECUTE` on `ARS_API` (SR03) plus VPD (SR04).
* **Audit actor is application-supplied.** `ARS_AUDIT_CTX` is set by the backend, so it is not independent proof of identity to the database. This is the trust limit that M3 documents next to VPD.
* **Plain HTTP on localhost.** The session cookie is not `Secure` yet; TLS/TCPS is M4 (SR09).
* Account creation for new students is not part of M2 (the registrar manages records and can enable/disable accounts).
