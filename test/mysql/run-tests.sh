#!/usr/bin/env bash
set -euo pipefail
project_dir="$(cd "$(dirname "$0")/../.." && pwd)"
: "${FINANCE_TEST_CLASSPATH:?Set FINANCE_TEST_CLASSPATH to the MySQL Connector/J JAR}"
test_output="$(mktemp -d)"
trap 'rm -rf "$test_output"' EXIT
# FinancialDocumentStore is excluded because it opens its connection through CloseService (Ivy).
mapfile -t sources < <(find "$project_dir/src/finance/close/management/core" -name '*.java' ! -name CloseService.java ! -name DeadlineStart.java ! -name FinancialDocumentStore.java)
javac -encoding UTF-8 -cp "$FINANCE_TEST_CLASSPATH" -d "$test_output" "${sources[@]}" "$project_dir/test/mysql/MySqlStoreTest.java"
java -cp "$test_output:$FINANCE_TEST_CLASSPATH" MySqlStoreTest
