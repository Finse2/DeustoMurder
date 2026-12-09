# Dot-source from build/package scripts.
if ($env:JAVA_HOME) { $JdkBin = Join-Path $env:JAVA_HOME 'bin' }
else { $JdkBin = Split-Path (Get-Command javac.exe -ErrorAction Stop).Source }
foreach ($tool in @('java','javac','jar','jlink','jpackage')) {
    if (-not (Test-Path -LiteralPath (Join-Path $JdkBin "$tool.exe") -PathType Leaf)) {
        throw "Missing $tool. Set JAVA_HOME to a full JDK 21+ (25 recommended)."
    }
}
$VersionText = (& (Join-Path $JdkBin 'javac.exe') -version | Out-String).Trim()
if ($VersionText -notmatch 'javac\s+(\d+)') { throw 'Could not detect JDK version.' }
$JdkMajor = [int]$Matches[1]
if ($JdkMajor -lt 21) { throw 'JDK 21 or newer required.' }
function Invoke-Jdk([string]$Tool, [string[]]$Arguments) {
    & (Join-Path $JdkBin "$Tool.exe") @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Tool failed with exit code $LASTEXITCODE" }
}
