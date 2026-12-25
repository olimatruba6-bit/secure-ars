# LAB safety rules (SR05, SR13)

* The deliberately vulnerable code lives ONLY in `lab/isolated_SQLi_demo/` and runs against the separate **LAB_DEMO** schema,
  which has `CREATE SESSION` and `CREATE TABLE` only and **no access to ARS_OWNER** objects.
* It runs on the local machine only. Never point it at the academic schema, the real application, or any system outside the group's own machine.
* All data is fictional (national IDs use the prefix 98, hashes are random hex strings).
* Attacks (including any scanner such as sqlmap) are allowed only against this LAB environment.

## How to run (Windows)
1. As administrator: `sqlplus / as sysdba`, then `ALTER SESSION SET CONTAINER = FREEPDB1;` and `@lab/isolated_SQLi_demo/lab_setup.sql` (it asks for a LAB_DEMO password).
2. In a normal cmd, from the project folder:
   `set LAB_PASSWORD=<the LAB_DEMO password>`
   `java -cp C:\Users\<you>\.m2\repository\com\oracle\database\jdbc\ojdbc11\23.5.0.24.07\ojdbc11-23.5.0.24.07.jar lab\isolated_SQLi_demo\LabSqli.java > evidence\sanitized_logs\M3_sqli_lab.log`
3. The secure application is tested with `mvn test` (class `ArsInjectionTest`, test T8).
