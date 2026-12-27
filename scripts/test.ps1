# Compiles the game and its headless test harnesses, then runs them.
# Each harness is a main() class: exit code 0 means it passed.
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath (Split-Path -Parent $PSScriptRoot)
. (Join-Path $PSScriptRoot 'jdk.ps1')

$Out = 'build/tests'
if (Test-Path $Out) { Remove-Item -LiteralPath $Out -Recurse -Force }
New-Item -ItemType Directory -Force -Path "$Out/classes", "$Out/test-classes", "$Out/logs" | Out-Null
$Root = (Get-Location).Path
$Utf8 = New-Object System.Text.UTF8Encoding($false)
function Write-SourceList([string]$Folder, [string]$Target) {
    $files = Get-ChildItem -LiteralPath $Folder -Filter '*.java' -File -Recurse | Sort-Object FullName | ForEach-Object {
        '"' + $_.FullName.Substring($Root.Length + 1).Replace('\','/') + '"'
    }
    [IO.File]::WriteAllLines((Join-Path $Root $Target), [string[]]$files, $Utf8)
}
Write-SourceList 'innerProy/src' "$Out/sources.txt"
Write-SourceList 'tests' "$Out/test-sources.txt"

Invoke-Jdk 'javac' @('--release',"$JdkMajor",'-encoding','UTF-8','-cp','lib/*','-d',"$Out/classes","@$Out/sources.txt")
Invoke-Jdk 'javac' @('--release',"$JdkMajor",'-encoding','UTF-8','-cp',"$Out/classes;lib/*",'-d',"$Out/test-classes","@$Out/test-sources.txt")

$Tests = @(
    'achievements.ReceiptRecoveryTest',
    'activation.Screen.MatchHandoffTest',
    'game.offline.NotebookTest',
    'Networking.server.MatchLifecycleTest',
    'Networking.server.AdminCommandTest',
    'Networking.transport.TransportTest',
    'utils.JDBC.ManagedPortTest',
    'game.turns.MovementEquivalenceTest',
    'mockClasses.testing.DeckManagerTest',
    'mockClasses.testing.GameStartTest',
    'mockClasses.testing.LobbyNetworkTest',
    'mockClasses.testing.PlayableMatchMockTest',
    'mockClasses.testing.ProfileStatisticsIntegrationTest',
    'mockClasses.testing.BluetoothTransportTest'
)
$Java = Join-Path $JdkBin 'java.exe'
$Passed = 0; $Failed = 0
foreach ($Test in $Tests) {
    $Log = "$Out/logs/$Test.log"
    $Process = Start-Process -FilePath $Java -NoNewWindow -Wait -PassThru `
        -ArgumentList @('-Djava.awt.headless=true','-cp',"`"$Out/test-classes;$Out/classes;lib/*`"",$Test) `
        -RedirectStandardOutput $Log -RedirectStandardError "$Log.err"
    if ($Process.ExitCode -eq 0) { $Passed++; Write-Host "PASS $Test" }
    else { $Failed++; Write-Host "FAIL $Test (see $Log)" }
}
Write-Host "Passed: $Passed  Failed: $Failed"
if ($Failed -ne 0) { exit 1 }
