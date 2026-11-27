# MySQL integration checks

Requires Java 21, MySQL 8.0/8.4, Connector/J 8.4.0,  These checks modify a separate test database and never connect to the application's `finance_close` database.

1. Make a copy of `database/finance_close_management.sql`. In that copy change the database name in `CREATE DATABASE` and `USE` from `finance_close` to **finance_close_test**.
2. Run the copy against a fresh, empty test database. The test refuses an already initialized schema; use a new dedicated test database for every run. Do not run the test against your application's database.
3. Set environment variables `FINANCE_TEST_URL`, `FINANCE_TEST_USER` and `FINANCE_TEST_PASSWORD` for that test login. Default URL: `jdbc:mysql://localhost:3306/finance_close_test`. Enter your own password without committing it to source.
4. Set `FINANCE_TEST_CLASSPATH` to the Connector/J JAR path.
5. Run `powershell -ExecutionPolicy Bypass -File test/mysql/run-tests.ps1` or `bash test/mysql/run-tests.sh`.

Expected: **PASS: 30 MySQL integration checks**. The test covers seeding, one-time migration, native task reference preservation, detached reads, domain and SQL rollback, journal lines and approval routes, accruals, exceptions, BLOB evidence, Unicode, rules/audit/notifications, concurrent connections and SQL dashboard values.

It also checks direct column reads, staged approval rows and timestamps, cross-period reversal foreign keys, audit preservation and absence of fc_* tables.

It does not exercise Ivy authentication, JSF rendering or native workflow signal handling. Use the normal Designer demo for those checks.
