# MySQL setup — your normalized schema, Axon Ivy 12

## Existing database: start here

This version matches the structure you supplied: `role_ref`, `entity`, `approval_rules`, `task_template`, `close_period`, `close_task`, `exception_record`, `journal`, `journal_line`, `journal_route_stage`, `journal_approval`, `accrual`, `attachment`, `work_item`, `notice`, `audit_log`, and `v_period_dashboard`.

**If you already ran your SQL successfully, keep that database. You do not need to recreate it or add any tables.** The application no longer requests `fc_store_lock`, any other `fc_*` table, or JSON columns. It reads your existing entities, templates and rules directly from SQL columns. The single `approval_rules` row with `id=1` must exist; it also supplies the InnoDB transaction lock.

1. Back up the existing source project, then import the updated FinanceCloseManagement folder into Axon Ivy Designer 12. If that project is already open, remove its workspace entry without deleting its files before importing the updated folder.
2. Confirm **Config → Variables**: `financeClose.db.url` points to `finance_close`, and `financeClose.db.user` / `financeClose.db.password` match your MySQL login. Your uploaded settings and encrypted password were retained. Re-enter the password through the Ivy password editor if the ciphertext cannot be decrypted on your installation.
3. Refresh Maven dependencies, use **Project → Clean**, and restart the embedded engine. Java 21 is required. Connector/J 8.4.0 is included in the POM.
4. Sign in with your finance user and open the control centre. Existing SQL records should load. Create a new period only if that entity/month does not already exist.

The Java application reads the three `financeClose.db.*` Variables. Your existing **Config → Databases** definition is retained for database tooling; changing only that definition does not change the Java connection. Workbench is your SQL client; the server must support the supplied schema's features (MySQL 8.0.16+).

## New database only

Run `database/finance_close_management.sql` in MySQL Workbench. It creates the same normalized tables and seeds missing default roles, ABC Manufacturing, approval rules and 42 templates. It contains **no DROP TABLE or DELETE reset**, and does not overwrite existing configuration. Rerunning it skips templates already present with the same department and name. The reporting view handles zero-task periods as 0% completion.

Do not rerun the destructive DROP section of the script pasted earlier when retaining records. For this updated installer, the trailing backslash was removed. Existing installations do not need to run it just to fix the missing `fc_store_lock` error.

## Financial document register (phases 2-4)

The Financial Documents tab needs three additive scripts, in this order, in the same `finance_close` database:

1. `database/financial_documents_phase2.sql` — `financial_document` and `financial_document_audit`.
2. `database/financial_documents_phase3.sql` — `financial_document_file` for the original PDF/JPG/PNG attachments.
3. `database/financial_documents_phase4.sql` — `profile`, `linked_record_id` and `linked_record_label` on `financial_document`, the `ck_fd_profile` check and the `ix_fd_linked` index.

Phase 4 is re-runnable: it adds only what is missing and backfills `profile` for drafts saved before it. Until it has been run, saving a draft fails with *"Apply database/financial_documents_phase4.sql first."*

## Verify saved records

Run `database/verify_storage.sql`. It queries your existing table names, including `close_period`, `close_task`, `journal`, `journal_route_stage`, `journal_approval`, `attachment` and `audit_log`. The view is **v_period_dashboard**. No duplicate JSON representation is involved: SQL columns are the records the application reloads.

Approved users are saved in `journal_approval` in stage order, with their original `approved_at` values preserved. Routes are saved separately in `journal_route_stage`; new application-created stage and journal line numbers begin at zero. Evidence is stored as raw bytes in `attachment.content`. Date-only fields use SQL DATE; application timestamps use UTC DATETIME(3). The storage session sets UTC, and maps instants using an explicit UTC calendar.

## Writes and existing data

Each transition locks `approval_rules.id=1`, reads the current state, inserts new rows and updates changed rows in one transaction. It does not delete and reinsert the database. Audit rows are append-only through this application, and approval timestamps are retained. SQL constraints and business validation errors roll back the complete transition. Template/entity/rules changes remain role-controlled in Ivy.

All application instances writing through this store share the same lock. External SQL reporting may read these tables. External writers do not participate in that lock: stop the application or coordinate maintenance before changing workflow records in Workbench. The mapper loads the complete finance dataset for a transition, so incremental SQL writes improve preservation but do not make this a high-volume implementation. Connection pooling and period-scoped reads remain future enhancements.

An accrual can refer to a reversal journal in a later period. The mapper inserts all affected periods and journals before saving the accrual's reversal reference, respecting your foreign keys.

## Previous Ivy Business Data

The admin action **Import previous Ivy data into empty MySQL** is retained for the earlier Ivy repository version. It requires no existing periods, work items or audit records. It replaces the unreferenced starter templates so imported task/template IDs remain valid, and imports the previous state transactionally. It refuses to overwrite populated business data and does not merge two datasets or delete the original Ivy repository record. Existing MySQL periods load automatically; this button is unnecessary for them.

Use the same Ivy engine application/system database to preserve native task IDs. This importer reads old **Ivy Business Data**, not the superseded `fc_*` tables. If you already stored operational data in the fc_* version, keep a backup and use a separate migration procedure; this update does not silently copy or delete those tables.

## Native workflow and troubleshooting

Ivy still owns users, roles, cases and human tasks in its own system database. Business changes commit to MySQL before workflow signals are sent; the two databases do not share a transaction. The administrator can retry unregistered work after two minutes through Configuration. Preserve both databases together when retaining native task links.

- `approval_rules` missing: the wrong schema/URL is selected, or installation was incomplete.
- Rules row missing: insert your single approved configuration row with `id=1`.
- Access denied: confirm credentials and host-specific MySQL grants.
- Missing driver: refresh Maven dependencies, clean the project and restart Designer.
- SQL constraint error: inspect the nested cause in the Runtime Log. The supplied lengths, DECIMAL(18,2), uniqueness and CHECK rules remain in effect.

The updated source was compiled against Ivy 12.0.17 and tested with Connector/J 8.4.0 against a separate MySQL 8.4.6 database using this normalized schema. Your local login, rendered JSF views and native task execution still require the Designer acceptance pass.

## Ivy HSQL transaction rollback during deadline startup

`HsqlException: transaction rollback: serialization failure` involving `IWA_TASKELEMENT` originates in Ivy's internal workflow database. The supplied screenshot shows this while `DeadlineStart.poll()` starts an Ivy process, rather than in the finance JDBC mapper. It does not call for changing or deleting the finance schema.

The monitor now delays its first run by 30 seconds after loading. A nested JDBC transaction rollback exception or SQL state 40001 schedules a fresh poll after one minute, with at most three rapid retries before returning to hourly polling. Other start failures retain hourly polling. Retrying happens on a later engine poll, not repeatedly inside a failed transaction. The underlying exception remains in the Runtime Log.

Import this update, clean the project, stop and restart Designer's engine, and open a fresh CloseCentre start link. Allow the startup delay before checking the log. Do not reset either database. This change mitigates transient startup/reload conflicts; a persistent internal HSQL conflict still requires engine diagnosis from the latest stack trace. The separate 404 signal-injection URL warnings were not reproduced or resolved by this scheduling change.

Compilation and scheduling-policy tests passed. The user's HSQL conflict was not reproduced here, so recovery in their Designer must still be confirmed.
