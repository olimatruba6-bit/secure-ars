PROMPT ---- diagnostics: parameters, the account running this script, and the wallet folder
SELECT name, value FROM v$parameter WHERE name IN ('wallet_root', 'tde_configuration');
HOST whoami
HOST dir &wallet_dir
ALTER SYSTEM SET TDE_CONFIGURATION = 'KEYSTORE_CONFIGURATION=FILE' SCOPE = BOTH;
-- these statements are safe to repeat: "already exists / already open" errors are tolerated
ADMINISTER KEY MANAGEMENT CREATE KEYSTORE IDENTIFIED BY "&wpwd";
ADMINISTER KEY MANAGEMENT SET KEYSTORE OPEN IDENTIFIED BY "&wpwd" CONTAINER = ALL;
ADMINISTER KEY MANAGEMENT SET KEY IDENTIFIED BY "&wpwd" WITH BACKUP CONTAINER = ALL;
SELECT con_id, wrl_type, status, wallet_type FROM v$encryption_wallet ORDER BY con_id;
HOST dir &wallet_dir\tde
