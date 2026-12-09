$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath (Split-Path -Parent $PSScriptRoot)
. (Join-Path $PSScriptRoot 'jdk.ps1')
if (-not (Test-Path 'innerProy/src/utils/AppPaths.java')) { throw 'Install the AppBuilder files first (see BUILD_APP_README.txt).' }
if (-not (Test-Path 'lib/rqlite-jdbc-10.6.1.0.jar')) { throw 'Missing lib/rqlite-jdbc-10.6.1.0.jar. Use the complete repository.' }
$Classes = 'build/appbuilder/classes'
if (Test-Path $Classes) { Remove-Item -LiteralPath $Classes -Recurse -Force }
New-Item -ItemType Directory -Force -Path $Classes | Out-Null
$SourceRoot = (Get-Location).Path
$Sources = Get-ChildItem -LiteralPath 'innerProy/src' -Filter '*.java' -File -Recurse | Sort-Object FullName | ForEach-Object {
    '"' + $_.FullName.Substring($SourceRoot.Length + 1).Replace('\','/') + '"'
}
[IO.File]::WriteAllLines((Join-Path $SourceRoot 'build/appbuilder/sources.txt'), [string[]]$Sources, (New-Object System.Text.UTF8Encoding($false)))
Invoke-Jdk 'javac' @('--release',"$JdkMajor",'-encoding','UTF-8','-cp','lib/*','-d',$Classes,'@build/appbuilder/sources.txt')
Write-Host 'Compiled DeustoMurder.'
