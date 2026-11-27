# Finance Month-End Close Control Centre — Axon Ivy 12

This extends your working FinanceCloseManagement project into a finance close application. Your original `StartMonthEndClose` entry, field names and `createClosePreiod` dialog are preserved, including the dialog's existing spelling, so existing references continue to work.

## Start here

1. Back up your existing project folder. Extract this ZIP into a separate folder.
2. In **Axon Ivy Designer 12**, use **File → Import → General → Existing Projects into Workspace**, select the extracted parent folder, and select **FinanceCloseManagement**. If a project with that name is already open, remove it from the workspace **without deleting its files**, then import this updated folder. Keep the separate `Month-End_Close_Management` project unchanged.
3. Follow **README_MYSQL.md** first: keep the existing normalized schema (or install it for a new database), and confirm the three `financeClose.db.*` variables. Then use **Project → Clean**, select this project and let Designer regenerate its data classes. Use a Java 21 JDK. The existing Maven build plugin version, **12.0.15**, is retained.
4. Open the project's **Config → Roles** and **Users** editors. Create your own test users and assign the exact role identifiers below. The users and encrypted connection settings from your uploaded project are preserved; confirm they match your local installation.
5. Run the embedded engine, sign in as your Finance Manager user, and open the **Month-End Close Control Centre** start in `processes/CloseCentre`. Do not run it as an anonymous user.
6. Open **Create Period**, select **ABC Manufacturing**, enter year `2026`, month `9`, target date `2026-10-05`, and the three exact manager/controller/CFO usernames. Select active templates. Click **Create period**.
7. The application generates **42** close tasks. Accountants and reviewers open their assignments from **My Work** or Ivy's task list. Refresh after creation while signal events assign the native tasks.

You can also keep using `StartMonthEndClose/start`: the familiar creation form now adds controller/CFO and previous-period selection. Enter company **ABC Manufacturing**, start `01/09/2026`, end `30/09/2026`, target `05/10/2026`. It opens the control centre after successful creation.

## User roles

| Exact role identifier | Suggested test username | Access |
|---|---|---|
| Accountant | accountant | Execute pooled or assigned tasks, evidence, journal requests |
| SeniorAccountant | senior | Independent task review, first journal approval, smaller exceptions |
| FinanceManager | manager | Period creation, assignment, larger exceptions, threshold journal approval, request close |
| FinancialController | controller | High-value journal approval and first final-close approval |
| CFO | cfo | Final close approval |
| SystemAdministrator | financeadmin | Templates, entities, thresholds, dispatch retry |

Use separate people for maker and reviewer. Manager, controller and CFO must be three distinct users. A user with multiple roles still cannot approve their own reconciliation or journal, or approve two stages of the same journal. System Administrator does not automatically inherit finance approval powers. Ivy owns login and user administration; this application does not maintain a second password store.

## Included functionality

- Period/entity/month uniqueness, month boundary validation and close approval locks.
- Starter task templates across AP, AR, GL, Bank, Fixed Assets and Intercompany.
- Automatic task creation, pooled roles, named owners, deadline offsets and reassignment.
- Accountant submission, independent review, return for correction and approval.
- Reconciliation balances and computed difference. Nonzero differences require an exception before submission.
- Exception investigation, configurable manager threshold and resolution followed by reconciliation resubmission.
- Balanced two-line journal requests, independent approval stages and manual ERP posting-reference recording.
- Accrual reversal dates: due posted accruals generate balanced reversal **requests for approval** in an open destination period for the same entity.
- Mandatory-task, unresolved-exception and journal close blockers. Manager requests close, controller approves, CFO closes.
- Previous-period task copying with fresh statuses, dates and work items. Evidence, balances, exceptions, journal approvals and audit records are not copied.
- In-application assignment, upcoming deadline and overdue notifications; hourly engine-managed monitoring and manager escalation tasks.
- Evidence upload/download on the work screen, dashboard indicators, configurable rules/templates/entities and audit CSV export.
- Multiple entities with one currency per entity. Amounts are reported in that currency; there is no exchange-rate conversion or consolidated cross-currency total.

## Default approval rules

| Rule | Default |
|---|---|
| Journal first approval | Senior Accountant, always |
| Add Finance Manager approval | Amount **greater than** 100,000 |
| Add Controller approval | Amount **greater than** 500,000 |
| Exception assigned to Finance Manager | Absolute difference **greater than** 10,000 |
| Upcoming-deadline reminder | 1 calendar day before due |
| Manager escalation | 2 calendar days overdue |

An administrator can change these values on **Configuration**. Journal routes are captured at creation: changed thresholds apply to new requests, including new reversal requests. Threshold values apply in the entity's currency units. Deadlines use calendar days and `Africa/Johannesburg`. They are checked hourly, so delivery can occur up to an hour after a deadline is crossed. **Check reminders and due reversals** runs the same check immediately using the real current date.

## Project map

| Location | Purpose |
|---|---|
| `processes/CloseCentre.p.json` | Signed-in dashboard entry |
| `processes/StartMonthEndClose.p.json` | Your original creation entry |
| `processes/FinanceWork.p.json` | Signal start → role/user assignment → native Ivy human task |
| `processes/DeadlineMonitor.p.json` | Engine-managed hourly process start |
| `src_hd/.../CloseCentre` | Dashboard and management views |
| `src_hd/.../CloseWork` | Execution, review, exceptions, journals and close approvals |
| `src/.../core/CloseEngine.java` | Business transitions and guards |
| `src/.../core/CloseService.java` | MySQL storage, security, signal and native task adapter |
| `src/.../ui/CloseCentreBean.java` | JSF view actions, uploads and CSV download |
| `src/.../core/MySqlCloseStore.java` | JDBC transactions and mappings for your normalized tables |
| `database` | MySQL schema and verification queries |
| `test/core` | Executable business-rule regression checks |
| `test/mysql` | MySQL integration checks |

## Persistence and operating limits

Finance business records now use **your supplied normalized MySQL schema**, including `close_period`, `close_task`, `journal`, `journal_route_stage`, `journal_approval`, `attachment` and `audit_log`. Existing records are read from their ordinary SQL columns; no fc_* tables, JSON payloads or additional lock table are required. See **README_MYSQL.md** for the upgrade steps. Existing installations of your schema do not need to rerun SQL.

Transitions lock the existing `approval_rules.id=1` row and commit inserts and changed-row updates in one transaction. SQL and domain validation failures roll back the transition. Audit records are appended, and journal approval timestamps are preserved. Evidence uses a LONGBLOB, with the existing **2 MB per file** and **10 files per record** limits.

This mapper loads the complete finance dataset for each decision. It is intended for the portfolio/demo scope; period-scoped reads and connection pooling remain future improvements. Application instances share a database lock; outside SQL writers must coordinate with the application. Workflow signals and MySQL business commits are separate transactions. An administrator can retry unregistered dispatches after two minutes.

Ivy continues to own accounts, roles, cases and human tasks in its own engine system database. Do not reset that database independently while retaining native task links. Back up both databases consistently. All finance roles can view the centre's entities; completion remains restricted by role and named assignment. Per-entity read permissions and a managed document store remain production enhancements.

## Integration boundaries

**No live ERP API, SMTP/email service, DocuWare evidence repository or exchange-rate source was provided.** The application does not send accounting transactions or external emails. Recording a posting reference confirms a manual external posting; it does not call an ERP. Notifications are in the application. Configure an ERP adapter, SMTP/native Ivy notification channel, document-store connection and entity/currency-specific policy using your actual endpoints and credentials before describing those integrations as live.

An accrual reversal remains scheduled until (a) its original journal is marked POSTED, (b) its reversal date arrives, and (c) an OPEN period exists for that entity and reversal month. It creates a reversal once, waits for approval and still requires external posting. No future accounting event is silently simulated.

## Verification

See `docs/VALIDATION.md` for performed checks and remaining browser checks. See `docs/DEMO.md` for the September demonstration. Phase-3 attachments are named and limited on the server; see `docs/PHASE3_SERVER_FILENAME_FIX.md`. Financial documents are captured against a close task or journal; see `docs/FINANCIAL_DOCUMENTS_TASKS.md`. Run pure business tests with a JDK on PATH:

- Windows PowerShell: `powershell -ExecutionPolicy Bypass -File test/core/run-tests.ps1`
- Linux: `bash test/core/run-tests.sh`

Expected result: `PASS: 49 business-rule checks`, `PASS: 10 deadline scheduling checks`, `PASS: 45 file-name checks` and `PASS: 57 capture-profile checks`.

For the standard Ivy build, run `mvn clean verify` with Java 21 and Maven Central access. The Maven plugin can download an Ivy engine. This ZIP is a **Designer source project**, not a prebuilt production deployment IAR.
