# Validation — 9 October 2026

## Normalized-schema update — 9 October 2026

- The mapper now matches the user's supplied normalized table and column names. It uses `approval_rules.id=1` as the transaction lock; no extra lock table, fc_* tables or JSON columns are needed.
- Compiled the complete updated application with Java 21.0.11 against Axon Ivy Engine 12.0.17 libraries. Passed.
- Re-ran all **40 business-rule checks**. Passed.
- Installed the normalized schema in a separate **MySQL Community Server 8.4.6** database and tested using **Connector/J 8.4.0**, with the JVM timezone set to Africa/Johannesburg.
- **30 MySQL integration checks passed**, covering existing SQL defaults, one-time Ivy import and native reference preservation, overwrite protection, detached snapshots, rollback on domain and database uniqueness failures, exact journal amounts, routes, accruals, exceptions, raw binary evidence and Unicode metadata, rules/audit/notices, concurrent independent connections, the supplied dashboard view, direct SQL column edits appearing in reads, staged approval rows, preserved approval and audit timestamps, append-only audit writes, cross-period reversal foreign keys and absence of fc_* tables.
- Saves insert new rows and update changed rows. They do not delete/reinsert the aggregate. Existing journal approval timestamps and audit entries remain intact.
- The non-destructive installer can be rerun after business records exist. It contains no DROP/reset and only seeds missing defaults. Existing databases using the user's schema do not need an installation script just to run this project.
- Your original connection settings and users were retained. This test did not connect to your local server. The MySQL version tested was 8.4.6; this is not a claim of execution against your specific 8.0 server.

## Earlier project checks

These describe the earlier project build; the updated MySQL version was compiled and persistence-tested as above. The updated version was not redeployed to a full Ivy engine in this pass.

## Performed

- Compiled all application Java and generated data sources with **Java 21.0.11** against the libraries shipped in **Axon Ivy Engine 12.0.17**. Compilation succeeded.
- Executed **40** pure business-rule checks. Passed: role restrictions, duplicate periods, 42-task generation, reconciliation difference rejection without mutation, exception routing/resolution/resubmission, self-review rejection, all-task approval, journal balance and threshold boundaries, own-journal rejection, three-stage high-value approval, rejected-journal blockers/cancellation, approval locks, controller/CFO close, previous-period fresh copying, accrual debit/credit reversal and deduplication, reminders/escalation deduplication, admin-only configuration and captured routes.
- Parsed all XML/XHTML and JSON. Seven process models validated against Axon Ivy's official 12.0 process JSON schema (with its nonstandard anyOf string shorthand normalized for the JSON Schema validator).
- Packaged a transient validation IAR with the compiled classes and deployed it to a local **Axon Ivy Engine 12.0.17** demo application. The engine reported **successful deployment**, all six roles deployed, and the process model version reached **ACTIVE**.
- The first deployment exposed unsupported 32-character Ivy GUIDs; these were replaced with valid 16-character Ivy GUIDs before the successful deployment.

## Still to verify in your Designer

Successful deployment is not a complete sign-in/browser test. The runtime harness did not exercise the rendered JSF views, multipart upload/download, signal-to-native-task registration or each native task to completion. Use the included demo steps for that acceptance pass after importing and creating your users.

The temporary engine's bundled OpenSearch could not start in the container (executable permissions); its infrastructure logged this separately. Search indexing and native task-list search were not verified here. Run with the normal bundled search service in your Designer/Engine installation.

Maven validation was attempted but repository resolution was constrained by this environment's networking, so **a full `mvn clean verify` was not completed**. Java compilation and the direct engine deployment were checked separately. No prebuilt IAR is included as a production deliverable.

No ERP posting, external email delivery, FX conversion, anti-malware scanning, clustered deployment, load test or production evidence repository was tested or implemented. See README.md for the precise integration boundaries and aggregate-storage limits and README_MYSQL.md.

## Primary Axon Ivy references used

- https://developer.axonivy.com/doc/12.0/en/public-api/ch/ivyteam/ivy/business/data/store/BusinessDataRepository.html
- https://developer.axonivy.com/doc/12.0/en/public-api/ch/ivyteam/ivy/workflow/signal/IBpmSignalService.html
- https://developer.axonivy.com/doc/12.0/en/public-api/ch/ivyteam/ivy/security/IUser.html
- https://developer.axonivy.com/doc/12.0/en/public-api/ch/ivyteam/ivy/process/eventstart/AbstractProcessStartEventBean.html
- https://json-schema.axonivy.com/process/12.0.0/process.json
- https://github.com/axonivy-market/portal/tree/release/12.0 (role XML and native UserTask configuration examples)

## Runtime correction — create-period close event

The user's Designer execution exposed `Unexpected token: new` in the create-period close event. The earlier Java compilation and engine deployment did not validate this lazily parsed IvyScript event. The invalid inline Java `throw new` was removed from `createClosePreiodProcess.p.json`. The close event now calls `CloseService.assertPeriodCreated(...)`, and Java constructs the exception if the period has not been created. The guard also checks the period still exists.

All process JSON code entries were checked for this inline syntax, the Java sources were recompiled against Ivy 12.0.17, and the business-rule checks rerun. Actual Designer execution of this event after the correction still needs to be confirmed. A period may already have been saved before the original close event failed; open the dashboard before attempting to create the same period again.

## MySQL references

- https://dev.mysql.com/doc/connector-j/en/connector-j-usagenotes-connect-drivermanager.html
- https://dev.mysql.com/doc/refman/8.4/en/innodb-locking-reads.html

The included `test/mysql` scripts reproduce the 30 persistence checks against a freshly provisioned separate test database. The original schema installation is non-destructive; test database cleanup/provisioning is an explicit test-administrator action.

## Deadline startup resilience — 9 October 2026

The user's Runtime Log exposed an Ivy HSQL serialization rollback while `DeadlineStart.poll()` started a workflow case (`IWA_TASKELEMENT` query). Added a 30-second first-poll delay and up to three one-minute retries for nested SQLTransactionRollbackException / SQL state 40001, then hourly polling. Other failures remain hourly; all failures retain exception logging. Retries occur on later engine polls.

All application Java sources compiled against Ivy 12.0.17. The 40 business-rule checks and 10 new deadline scheduling checks passed. This verifies the scheduling policy and API compatibility; it does not reproduce the internal HSQL contention or verify runtime recovery in the user's Designer. The separate signal URL 404 warnings remain unverified.
