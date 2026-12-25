# port_scan.ps1 (M4, T13): limited TCP connect scan of THIS machine only (loopback and its own LAN address).
# Project services: Oracle listener 1521 (required), backend 8080 and frontend 5173 (must be loopback-only).
$ports = 21,22,23,25,53,80,110,135,139,143,443,445,1433,1521,1522,3000,3306,3389,5173,5432,5500,5900,8000,8080,8443,9200
$lan = Get-NetIPAddress -AddressFamily IPv4 | Where-Object { $_.IPAddress -notlike '127.*' -and $_.IPAddress -notlike '169.254.*' } | Select-Object -First 1 -ExpandProperty IPAddress
function Test-Port($ip, $p) {
  $c = New-Object System.Net.Sockets.TcpClient
  try { $a = $c.BeginConnect($ip, $p, $null, $null); if ($a.AsyncWaitHandle.WaitOne(500) -and $c.Connected) { $c.EndConnect($a); return $true } return $false }
  catch { return $false } finally { $c.Close() }
}
Write-Output "===== T13: port scan of this machine ($(Get-Date -Format 'yyyy-MM-dd HH:mm')) ====="
Write-Output "Ports scanned: $($ports -join ', ')"
$open = @{}
foreach ($t in @(@('loopback', '127.0.0.1'), @('LAN address of this PC', $lan))) {
  if (-not $t[1]) { continue }
  $o = @(); foreach ($p in $ports) { if (Test-Port $t[1] $p) { $o += $p } }
  $open[$t[0]] = $o
  Write-Output ("Open on {0,-24}: {1}" -f $t[0], $(if ($o.Count) { $o -join ', ' } else { '(none)' }))
}
Write-Output ""
Write-Output "Listening sockets of the project services (address they are bound to):"
Get-NetTCPConnection -State Listen -ErrorAction SilentlyContinue | Where-Object { $_.LocalPort -in 1521, 8080, 5173 } |
  Sort-Object LocalPort | ForEach-Object {
    $pn = try { (Get-Process -Id $_.OwningProcess -ErrorAction Stop).ProcessName } catch { '?' }
    $addr = if ($_.LocalAddress -eq '0.0.0.0' -or $_.LocalAddress -eq '::') { 'ALL interfaces' } elseif ($_.LocalAddress -in '127.0.0.1', '::1') { 'loopback only' } else { 'one address' }
    Write-Output ("  port {0,-5} {1,-16} {2}" -f $_.LocalPort, $addr, $pn) }
$lanOpen = @($open['LAN address of this PC'])
$appsExposed = @($lanOpen | Where-Object { $_ -in 8080, 5173 })
$os = @($lanOpen | Where-Object { $_ -in 135, 139, 445, 3389 })
Write-Output ""
Write-Output ("Backend 8080 / frontend 5173 reachable from the LAN address: " + $(if ($appsExposed.Count) { "YES ($($appsExposed -join ', '))" } else { 'NO (loopback only)' }))
Write-Output ("Oracle listener 1521 reachable from the LAN address: " + $(if ($lanOpen -contains 1521) { 'YES (required service; it listens on all interfaces: limitation, see report)' } else { 'NO' }))
Write-Output ("Windows operating-system ports open on the LAN address (outside the project scope): " + $(if ($os.Count) { $os -join ', ' } else { 'none' }))
$backendUp = [bool](Get-NetTCPConnection -State Listen -LocalPort 8080 -ErrorAction SilentlyContinue)
Write-Output ("Backend (8080) running during the scan: " + $(if ($backendUp) { 'YES' } else { 'NO' }))
if (-not $backendUp) { Write-Output "T13 RESULT: INCONCLUSIVE (the backend was not running during the scan; run it again with the backend started)" }
elseif ($appsExposed.Count -eq 0) { Write-Output "T13 RESULT: PASS (the application tiers are not reachable from the network; the only project port open is the required Oracle listener 1521, whose all-interface binding is documented as a limitation)" }
else { Write-Output "T13 RESULT: FAIL (an application port is reachable from the LAN address)" }
