# Backup, restore and masking (SR11, SR12)

The scripted way (used for the evidence): `run-m4.bat` runs `db/recovery/m4_backup_restore_mask.sql`, which calls
`verify.sql` (T12a) and `mask.sql` (T12b) and writes `evidence/sanitized_logs/M4_backup_restore_mask.log`.

## What it does
1. Creates a schema-only test account `ARS_TEST` (no password, cannot log in).
2. **Export** of `ARS_OWNER` with Data Pump (`DBMS_DATAPUMP`, schema mode) into `DATA_PUMP_DIR` (`ars_export.dmp`).
   The scripted API is used because the command-line `expdp` needs a network login that was unavailable on the lab machine.
3. **Import** into `ARS_TEST` with `REMAP_SCHEMA`; only tables, indexes and constraints are restored. Triggers, packages, views,
   grants and VPD policies are excluded so the copy never grants anything to APP_USER and never depends on ARS_OWNER code.
4. **T12a (before masking):** `verify.sql` compares, for every table, the row count and `SUM(ORA_HASH(all columns))`.
5. **T12b (masking, copy only):** `mask.sql` replaces student names, national IDs (prefix 77 instead of 99) and phone numbers and
   lecturer names, then proves the originals no longer appear, the original schema is untouched, no row is orphaned, all constraints are
   ENABLED and VALIDATED, and national IDs stay unique.

## Equivalent command-line steps (for a machine with a working network login)
```
expdp system@//HOST:1521/FREEPDB1 schemas=ARS_OWNER directory=DATA_PUMP_DIR dumpfile=ars_export.dmp logfile=ars_export.log
impdp system@//HOST:1521/FREEPDB1 directory=DATA_PUMP_DIR dumpfile=ars_export.dmp remap_schema=ARS_OWNER:ARS_TEST \
      exclude=TRIGGER,PACKAGE,VIEW,GRANT,RLS_POLICY logfile=ars_import.log
```
Then run `verify.sql` and `mask.sql`.

## Limits
* The dump file contains clear text (names, national IDs). Treat it like the database itself, keep it off the repository and delete it after use.
* Hashes are compared inside the database (`ORA_HASH`), which proves identical content for these tables but is not a cryptographic signature.
