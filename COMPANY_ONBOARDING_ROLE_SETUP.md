# Company Onboarding Administrator — role setup

This update adds the Axon Ivy project role `CompanyOnboardingAdmin` to `config/roles.xml`.

1. Import into a separate Axon Ivy Designer 12 project.
2. Confirm the role appears in the project security role hierarchy.
3. Assign the role to a trusted test user in Axon Ivy user administration. Role declaration does not assign membership.
4. Do not grant this role to `Everybody` or automatically to every Finance Manager.

SECURITY STATUS: This package defines the role only. It does NOT yet implement a Register New Company form, role-enforced registration endpoint, company bootstrap transaction, or full company-level isolation. Do not expose the company registration capability or use real multi-company financial data until these backend checks are implemented and tested.

Planned backend rule: Require authenticated Ivy session membership in `CompanyOnboardingAdmin` for each registration request; atomically insert the company/entity/profile and initial `COMPANY_ADMIN` membership; reject duplicate company codes and rollback on any failure. Assigning this global onboarding role must not grant read access to other companies.
