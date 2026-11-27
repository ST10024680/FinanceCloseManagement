$ErrorActionPreference = 'Stop'
$projectDir = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
if (-not $env:FINANCE_TEST_CLASSPATH) { throw 'Set FINANCE_TEST_CLASSPATH to the MySQL Connector/J JAR.' }
$testOutput = Join-Path ([System.IO.Path]::GetTempPath()) ([System.Guid]::NewGuid().ToString())
New-Item -ItemType Directory -Path $testOutput | Out-Null
try {
  # FinancialDocumentStore is excluded because it opens its connection through CloseService (Ivy).
  $sources = Get-ChildItem (Join-Path $projectDir 'src/finance/close/management/core') -Filter '*.java' | Where-Object { $_.Name -notin @('CloseService.java', 'DeadlineStart.java', 'FinancialDocumentStore.java') } | ForEach-Object { $_.FullName }
  & javac -encoding UTF-8 -cp $env:FINANCE_TEST_CLASSPATH -d $testOutput @sources (Join-Path $PSScriptRoot 'MySqlStoreTest.java')
  if ($LASTEXITCODE -ne 0) { throw 'Test compilation failed.' }
  & java -cp "$testOutput;$env:FINANCE_TEST_CLASSPATH" MySqlStoreTest
  if ($LASTEXITCODE -ne 0) { throw 'MySQL integration checks failed.' }
} finally { Remove-Item -Recurse -Force $testOutput }
