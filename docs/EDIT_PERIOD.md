# Editing an existing financial month

Select the month in Close Centre, open Edit Period, and click Edit selected month. Change the fields and click Save changes, or Cancel to discard the draft.

Finance Managers can edit OPEN periods. Approval and closed periods retain their existing lock. Entity, year and month can be corrected before work begins; after activity or financial records exist, target date and approvers remain editable. Duplicate entity/month combinations and invalid dates are rejected. Existing task IDs, journals, evidence and approvals are preserved; changing the target date recalculates unfinished task deadlines using their offsets. Pending workflow assignments follow the updated approvers. Changes are recorded in Audit.

No database schema migration is needed. Import this updated project into Axon Ivy Designer and refresh Maven dependencies as usual.

Validation: all XHTML files parsed successfully. Core regression cases added to CloseEngineTest.java. Automated Java tests and Ivy runtime validation could not be executed in the editing environment because javac and Axon Ivy are unavailable. Run test/core/run-tests.sh (or run-tests.ps1) with a JDK, then verify Save, Cancel, period switching and native task assignments in Designer with the configured MySQL database.
