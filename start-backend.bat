@echo off
title BACKEND
cd /d "%~dp0backend"
if "%APP_USER_PASSWORD%"=="" set /p APP_USER_PASSWORD=APP_USER password: 
set SPRING_DATASOURCE_URL=jdbc:oracle:thin:@//%COMPUTERNAME%:1521/FREEPDB1
mvn spring-boot:run
pause
