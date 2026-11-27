$ErrorActionPreference = 'Stop'
$projectDir = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$testOutput = Join-Path ([System.IO.Path]::GetTempPath()) ('finance-tests-' + [Guid]::NewGuid())
New-Item -ItemType Directory -Path $testOutput | Out-Null
try {
  # FinancialDocumentStore uses CloseService (Ivy + MySQL) and is covered by test/mysql instead.
  $sources = Get-ChildItem (Join-Path $projectDir 'src/finance/close/management/core') -Filter '*.java' |
    Where-Object { $_.Name -notin @('CloseService.java', 'DeadlineStart.java', 'MySqlCloseStore.java', 'FinancialDocumentStore.java') } |
    ForEach-Object { $_.FullName }
  & javac -encoding UTF-8 -d $testOutput @sources (Join-Path $PSScriptRoot 'CloseEngineTest.java') (Join-Path $PSScriptRoot 'DeadlineScheduleTest.java') (Join-Path $PSScriptRoot 'DocumentFileNamesTest.java') (Join-Path $PSScriptRoot 'DocumentProfilesTest.java')
  if ($LASTEXITCODE -ne 0) { throw 'Compilation failed' }
  & java -cp $testOutput CloseEngineTest
  if ($LASTEXITCODE -ne 0) { throw 'Business-rule tests failed' }
  & java -cp $testOutput DeadlineScheduleTest
  if ($LASTEXITCODE -ne 0) { throw 'Deadline scheduling tests failed' }
  & java -cp $testOutput DocumentFileNamesTest
  if ($LASTEXITCODE -ne 0) { throw 'File-name tests failed' }
  & java -cp $testOutput DocumentProfilesTest
  if ($LASTEXITCODE -ne 0) { throw 'Capture-profile tests failed' }
} finally { Remove-Item -Recurse -Force $testOutput }
