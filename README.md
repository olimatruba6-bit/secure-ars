# Secure University Academic Records System

Course 906313 - Information and Database Security, First Semester 2026/2027  
Group: ربى عمر عليمات, تسنيم علي عبد الباقي

Oracle database + Spring Boot backend + React front end, built from scratch. **All data is fictional.**
Status: **FINAL (M4)**: ARS_API, VPD, auditing, SQLi lab, TDE, backup/restore/masking, tests T1-T13. Report: `docs/M4/M4_FinalReport.pdf`.

## Architecture in one paragraph
React (untrusted browser) -> Spring Boot (Spring Security: BCrypt, server-side session, RBAC, CSRF, CORS limited to the React origin)
-> Oracle through the limited account `APP_USER` (never SYS/SYSTEM). Tables belong to a separate schema owner `ARS_OWNER`.
The identity and role always come from the server-side session; the client is never trusted for them.

## Prerequisites
JDK 21, Maven, Node.js LTS, Git, Oracle AI Database Free 26ai (service `FREEPDB1`; check yours), SQL Developer or SQLcl.  
Check: `java -version`, `mvn -version`, `node --version`, `git --version`.

## Rebuild from scratch (FR10)
1. **Database users** (administrator account, lab set-up only). Connect to the **PDB**, not CDB$ROOT:
   `sql sys@//localhost:1521/FREEPDB1 as sysdba` then `@db/01_admin_setup.sql` (it prompts for the two passwords; nothing secret is stored).
2. **Schema**: `sql ars_owner@//localhost:1521/FREEPDB1` then `@db/02_schema.sql`
3. **Seed data** (same connection, repeatable): `@db/03_seed.sql` - the last query must show 200 / 15 / 40 / 40 / 400 / 218.
4. **Security layer** (as SYSDBA): `ALTER SESSION SET CONTAINER=FREEPDB1;` then `@db/run_m3.sql` and `@db/security/m3_patch_names.sql`.
5. **Backup, restore, masking:** `sqlplus -s / as sysdba @db\recovery\m4_backup_restore_mask.sql`
6. **TDE:** `sqlplus -s / as sysdba @db\security\tde_setup.sql <wallet_root_folder>` (prompts for the wallet password; restarts the database).
7. **SQLi lab** (local only): see `lab/README_SAFETY.md`, or run `run-m3-lab.bat`.
8. **Backend**: set the environment variables from `.env.example` (at least `APP_USER_PASSWORD`; never commit a real `.env`), then
   `cd backend && mvn spring-boot:run` -> listens on `127.0.0.1:8080` only.
9. **Frontend**: `cd frontend && npm install && npm run dev` -> `http://localhost:5173`
   (optional `frontend/.env.local`: `VITE_API_BASE=http://localhost:8080`).
10. **Stop**: Ctrl+C in each terminal. **Lab reset** (drops only `APP_USER` and `ARS_OWNER`; stop the backend first): `@db/00_lab_reset.sql` as admin.

Ports: Oracle 1521 (not exposed to the Internet), backend 8080, frontend 5173.  
If your service name differs (XEPDB1, ...), change `SPRING_DATASOURCE_URL`.

## Lab accounts (fictional, lab-only passwords; the database stores only BCrypt hashes)
| Role | Usernames | Password |
|---|---|---|
| Student | `stu001` ... `stu200` (`stu200` is **disabled**, for the refusal test) | `Stud#Lab2026` |
| Lecturer | `lec01` ... `lec15` | `Lect#Lab2026` |
| Registrar | `reg01`, `reg02` (two, because grade changes need a second approver) | `Regi#Lab2026` |
| Security auditor | `aud01` | `Audi#Lab2026` |

Useful data: sections 1-20 are OPEN, 21-30 SUBMITTED, 31-40 PUBLISHED. Lecturer `lec06` teaches sections 6 (OPEN), 21 (SUBMITTED) and 36 (PUBLISHED);
student `stu031` has a PUBLISHED grade.

## Tests
`cd backend && mvn test` runs `ArsFunctionalTest` against the real Oracle database (needs the variables above, and a freshly seeded database: re-run `03_seed.sql`).
Manual cases and the results table are in `docs/M2/M2_FunctionalTests.pdf`.

## REST API (summary)
| Method + path | Role |
|---|---|
| `GET /api/csrf`, `POST /api/auth/login` | before login |
| `POST /api/auth/logout`, `GET /api/me` | any authenticated user |
| `GET /api/students/me`, `/me/enrollments`, `/me/grades`, `/{id}/grades` (own id only) | Student |
| `GET /api/lecturer/offerings`, `GET .../{id}/students`, `POST .../{id}/grades`, `POST .../{id}/submit` | Lecturer |
| `/api/registrar/students`, `/courses`, `/offerings`, `/enrollments`, `/grade-changes` (+`/approve`, `/reject`), `/users` | Registrar |
| `GET /api/auditor/events`, `GET /api/auditor/grade-audit` | Security Auditor |

## Repository layout
```
backend/  frontend/  db/ (01..03, security/, recovery/)  lab/  docs/ (M1..M4)  evidence/  contribution/
```
## Release plan
| Tag | Date | Content |
|---|---|---|
| M1 | 06/11/2026 | Requirements, ERD, architecture/DFD, STRIDE, team plan |
| M2 | 20/11/2026 | Database, seed, backend, frontend, login |
| M3 | 11/12/2026 | RBAC in Oracle (`ARS_API`), VPD, SQLi lab, auditing, hardening |
| FINAL | 25/12/2026 | TDE, backup/restore/masking, tests T1-T13, report |

Test log: `evidence/test_log.xlsx`. Known limitations: see section 10 of the final report.
