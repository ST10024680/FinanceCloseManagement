# Stage 4 — standalone company registration (test build)

- Separate `processes/RegisterCompany.p.json` request start: `registerCompany`, restricted to `CompanyOnboardingAdmin`.
- Separate `src_hd/finance/close/management/CompanyRegistration/` HTML dialog.
- Java service checks active Ivy session role **again at save time** and validates existing Ivy usernames.
- Transaction creates `entity`, `company_profile`, `company_management`, and initial `company_user` membership; rollback on failure.
- `shafiq` is assigned to the role in `config/users.xml` in the supplied project; confirm this assignment exists in the **running** Ivy environment.

## Before testing
1. Back up database and confirm `database/company_onboarding_stage1.sql` was applied to the configured `finance_close` MySQL database.
2. Import into **Axon Ivy Designer 12**; verify the process, dialog and Java compile and adjust if your Ivy installation has API differences. No runtime/Designer execution was possible here.
3. Log in as `shafiq` and launch `RegisterCompany/registerCompany` request start in Designer.
4. Register a dummy company using an existing Ivy username for initial company administrator.
5. Verify all four tables; verify a non-onboarding user cannot start or submit registration.
6. Test rollback by intentionally creating a duplicate entity name; verify no orphan rows.

## Limitations / security warning
**Not production-ready for multiple companies.** Existing Close Centre financial data, task, file and download endpoints are not all company-scoped. The registration process does not grant safe multi-tenant access to them. Management usernames are recorded, but no additional `company_user` memberships are automatically granted. Company profile editing remains in Close Centre Stage 3 and is unchanged.
