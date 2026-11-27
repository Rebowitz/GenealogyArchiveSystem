# TEST-ONLY: compiles gateb/ with plain javac (JDK 21, no dependencies) and runs the non-proof self-checks.
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (Test-Path target) { Remove-Item -Recurse -Force target }
New-Item -ItemType Directory -Force target/classes | Out-Null
Get-ChildItem -Recurse -Filter *.java src, selfcheck | ForEach-Object { $_.FullName } | Set-Content target/sources.txt
& javac --release 21 -Xlint:all -Werror -d target/classes '@target/sources.txt'
if ($LASTEXITCODE) { exit $LASTEXITCODE }
& java -cp target/classes gateb.selfcheck.SelfCheck
exit $LASTEXITCODE
