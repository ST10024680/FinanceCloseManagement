# Company Onboarding — Stage 2 (backend foundation ONLY)

This project adds `CompanyAccessService.java` and the Stage 1 schema SQL.

**Not production-ready for multi-company usage.** Existing `CloseService.snapshot()`, `CloseService.load()`, document downloads, workflow operations, and table queries still load data across companies. Do not deploy to a shared multi-company environment.

## Installation in isolated test database
1. Back up the existing database.
2. Review `database/company_onboarding_stage1.sql` against your schema and apply in a disposable database.
3. Do not grant access to real financial records until every read/write/download endpoint is company-scoped.
4. Test compilation in Axon Ivy Designer 12; it has not been compiled here.

## Implemented backend APIs
- `authorisedCompanies()` returns only active companies with an active membership for the current session user.
- `requireCompanyAccess(companyId)` and `requireCompanyAdmin(companyId)` fail closed.
- `registerProfile` updates an existing entity's profile and requires a company admin membership.
- `grantMember` requires a company admin; caller must verify username against Axon Ivy directory.

## Pending work before usable Company Onboarding UI
- Secure first-time bootstrap of entity and initial company administrator, performed by a platform administrator.
- Company Onboarding XHTML form and controller, management-role validation, member revoke UI.
- Replace global State snapshot/read/write with per-company authorised queries.
- Company-scoped task, audit, document, file download and workflow actions.
- Tenant isolation tests (Company A user cannot read/modify Company B even by guessing IDs).
- Company selector in Start Month-End Close.

No existing Java logic or XHTML pages were modified in this stage.
