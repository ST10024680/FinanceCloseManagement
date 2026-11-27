# Close Centre task links

The original UserTask Task Code registered ivy.task.getId(), which was the signal task ID. Both named-user and role branches now register task.getId(), the newly constructed finance task.

Close Centre automatically attempts recovery when refreshed. It queries tasks the current user can work on, restricts candidates to the finance user-task endpoints, and reads each candidate's start process data workId. Only an exact, unique match can replace a stale business record's task ID. Titles, month labels, row order and hardcoded native IDs are never used for matching. The update checks that the original mapping and pending status are unchanged before saving. Missing and ambiguous matches are left untouched; no native tasks or periods are recreated.

Import the project, reopen Close Centre, and use Refresh and repair task links. Recovery counts appear above the task table. If links remain unavailable, check whether the corresponding tasks exist on Home. If they exist but cannot be matched, inspect Designer's runtime log for process-data access errors. An administrator may need to grant the relevant TaskReadProcessData permission. Tasks absent from Home cannot be restored by link repair.

The existing Home-opened task repair, null-task safeguards, and financial month editing are retained.

Validation: all JSON and XHTML files parse. Verified both task-creation branches register task.getId() and link recovery requires a unique exact workId match. Java compilation and live Ivy/MySQL tests are unavailable in this environment. In Designer test existing stale mappings, a newly created period, duplicate candidate tasks, an inaccessible process-data record, and a record with no matching live task. Existing task IDs and financial data should remain intact.

Java API correction: the current task accessor is Ivy.wfTask(), not Ivy.task(). A null current-task check is included. The IvyScript creation blocks continue to use task.getId() for the newly created task.

## MySQL records remain but Home tasks are missing

The configured local MySQL database stores financial periods, work records and related business data. Native workflow tasks are managed separately by Ivy. Rebuilding or clearing a Designer runtime can therefore leave saved business records whose native tasks no longer exist; the actual reason for disappearance must be checked in that runtime.

Configuration now includes Recover missing workflow tasks for SystemAdministrator users. Run with runtime access to all finance tasks and their process data. Recovery scans existing finance tasks by exact workId, reuses unique mappings and leaves ambiguous matches untouched. It only queues recreation when no matching task is found, the old ID no longer resolves, and the dispatch lease is older than two minutes. Unreadable finance task process data aborts before changes. Concurrently modified records are skipped. It retains business work IDs, statuses and all period data, resetting only native task references and dispatch metadata for confirmed missing records. Dispatch then creates new Ivy tasks using the existing business records.

Import, rebuild, then open Close Centre as administrator -> Configuration -> Recover missing workflow tasks. Refresh Home after dispatch. Zero recovered may mean native IDs still resolve, recent dispatch is in progress, or an existing/ambiguous match was found. Review runtime logs if dispatch fails. Runtime testing is still required; this editing environment has no Ivy runtime or Java compiler.
