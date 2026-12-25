@echo off
title M3 - finish (names view, tests, evidence)
cd /d "%~dp0"
set ORACLE_SID=FREE
if "%APP_USER_PASSWORD%"=="" set /p APP_USER_PASSWORD=APP_USER_PASSWORD: 
set SPRING_DATASOURCE_URL=jdbc:oracle:thin:@//%COMPUTERNAME%:1521/FREEPDB1

echo.
echo ===== 1/3  Applying the names-only view =====
sqlplus -s / as sysdba @db\security\m3_patch_names.sql
if errorlevel 1 (
  echo.
  echo Could not update the database. Right-click this file and choose "Run as administrator", then try again.
  pause
  exit /b 1
)

echo.
echo ===== 2/3  Automated tests (about one minute) =====
cd backend
call mvn test > ..\evidence\sanitized_logs\M3_mvn_test.log 2>&1
powershell -NoProfile -Command "Get-Content ..\evidence\sanitized_logs\M3_mvn_test.log -Tail 12"
cd ..

echo.
echo ===== 3/3  Collecting the evidence =====
sqlplus -s / as sysdba @db\security\m3_evidence.sql
type evidence\sanitized_logs\M3_denied_events.log
type evidence\sanitized_logs\M3_fga_after_fix.log

echo.
echo Done. New evidence: M3_denied_events.log and M3_fga_after_fix.log (plus a fresh M3_mvn_test.log).
pause
