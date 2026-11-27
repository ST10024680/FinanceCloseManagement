# September 2026 demonstration

Create six test accounts following README.md. Never use one all-role account to demonstrate maker/checker approvals.

1. **Manager:** create ABC Manufacturing September 2026, target 5 October. The centre generates 42 tasks, fresh audit records and task-assigned notices. Confirm a second September period for the same entity is rejected.
2. **Accountant:** open Bank reconciliation. Enter account “Standard Bank — Operating”, opening balance 0, statement closing balance 1,245,500 and ERP closing balance 1,170,500. Enter a work note. Choose EXCEPTION and “Missing transaction”. The difference is 75,000 and the manager receives investigation work.
3. **Manager:** resolve the exception with evidence and a resolution such as “Unrecorded payment investigated; correcting transaction entered.” This returns the reconciliation to the accountant; it does not approve unreconciled figures.
4. **Accountant:** resubmit Bank reconciliation with matching statement and corrected ERP balances. **Senior:** approve it. Use RETURN once on another task to demonstrate correction and resubmission.
5. **Accountant:** create “September electricity accrual”, debit Utilities Expense, credit Accrued Expenses, amount 350,000, reason “September invoice not received”. Tick accrual and set a reversal date after September, for example 2026-11-01. **Senior** approves first, then **Manager** approves. Record the actual external ERP reference only after an external/manual posting.
6. **Manager:** assign a pending task to accountant with a real past due date. Run the deadline check. For a due date at least two days before the real current date, the manager receives one escalation task and the owner sees an overdue notice. Repeating the check on the same day does not duplicate notices or escalations. Do not change the engine clock.
7. **Manager:** attempt final close while work is incomplete. The centre lists exactly which tasks, exceptions or journals block it.
8. Complete all 42 execution tasks as **Accountant**, and approve all reviews as **Senior**. Every reconciliation must have matching closing balances; include a note for every submission.
9. With 42/42 approved, no unresolved exceptions and approved/posted journals, **Manager** requests close. The period is locked. **Controller** approves, then **CFO** approves. The centre shows CLOSED, 100% approved and the close-complete notice.
10. Create October using September as its previous-period template. Confirm fresh task statuses and shifted deadlines, and no copied evidence, differences or approvals.
11. To demonstrate the scheduled November reversal, create an OPEN November period for the same entity when appropriate. On or after 1 November, the hourly checker creates one reversal request if the September original is POSTED. The original debit and credit are swapped and normal current approval rules apply. It will not generate this future reversal on 5 October.

The Configuration tab lets the admin change templates and thresholds without editing Java. Export the audit CSV to show each actor's decisions and the reversal linkage. Upload evidence from the work screen, or from the native task, before completing the work.
