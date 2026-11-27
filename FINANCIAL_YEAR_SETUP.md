# Financial-year configuration — test build

The Configuration tab adds a financial-year start-month setting, persisted in a new `finance_close_settings` MySQL table. The app creates the table on first use if the configured database user has CREATE permission. If your database account cannot create tables, ask a DBA to run:

```sql
CREATE TABLE IF NOT EXISTS finance_close_settings (
  setting_key VARCHAR(80) PRIMARY KEY,
  setting_value VARCHAR(100) NOT NULL
);
```

The default start month is January (1). Existing close_period.period_year and period_month values are **not changed**. For a non-January fiscal start, the Create Period and Start Month-End Close forms use the financial year starting calendar year, and the selected calendar month maps to its actual calendar year. The Edit Period form retains the saved calendar year, because it edits an existing record.

User dropdowns attempt to enumerate the Ivy user repository, then filter enabled users by the exact FinanceManager, FinancialController, and CFO roles. The existing server-side validation remains mandatory. Verify that dropdowns populate in your Ivy 12 runtime; some installations expose different user-repository enumeration APIs. Do not test on production data before verifying.

Suggested test: set start month to April; select FY 2026–2027 and January; confirm the created period is January 2027, not January 2026. Verify the start form's explicit period dates are January 1–31, 2027. Test each role dropdown and create/edit validation. Then switch start month to January and verify FY 2026 means January–December 2026.
