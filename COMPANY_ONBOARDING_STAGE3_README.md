# Stage 3 — Company Onboarding UI preview

Adds a Company Onboarding tab for administrators, with company profile editing and membership grants for **already authorised** companies. This is NOT a complete multi-tenant deployment.

## Prerequisites
- Stage 1 schema must exist in a TEST database.
- Existing entity rows must be provisioned and an initial COMPANY_ADMIN membership must be granted through a reviewed administrative procedure. The app deliberately does not self-grant initial administrator access.
- Users must be authenticated in Axon Ivy.

## Limitations
- Only already authorised companies appear in the onboarding selector.
- Creating new legal entities, assigning CFO/Controller/Manager, and connecting the Start Month-End Close dropdown are not implemented yet.
- Existing financial data access paths are NOT company-scoped. Do not use this preview for real multi-company data.
- The membership input accepts an exact existing enabled Ivy username, validated by the backend.
- Compile and test against Axon Ivy Designer 12; no runtime tests were performed here.
