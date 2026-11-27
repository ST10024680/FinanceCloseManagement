#!/usr/bin/env bash
set -euo pipefail
project_dir="$(cd "$(dirname "$0")/../.." && pwd)"
test_output="$(mktemp -d)"
trap 'rm -rf "$test_output"' EXIT
# FinancialDocumentStore uses CloseService (Ivy + MySQL) and is covered by test/mysql instead.
mapfile -t sources < <(find "$project_dir/src/finance/close/management/core" -name '*.java' ! -name CloseService.java ! -name DeadlineStart.java ! -name MySqlCloseStore.java ! -name FinancialDocumentStore.java)
javac -encoding UTF-8 -d "$test_output" "${sources[@]}" "$project_dir/test/core/CloseEngineTest.java" "$project_dir/test/core/DeadlineScheduleTest.java" "$project_dir/test/core/DocumentFileNamesTest.java" "$project_dir/test/core/DocumentProfilesTest.java"
java -cp "$test_output" CloseEngineTest
java -cp "$test_output" DeadlineScheduleTest
java -cp "$test_output" DocumentFileNamesTest
java -cp "$test_output" DocumentProfilesTest
