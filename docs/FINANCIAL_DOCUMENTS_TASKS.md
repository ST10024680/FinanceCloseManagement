# Financial Documents — capture against a close task

The **Financial Documents** tab used to offer four fixed document types. It now offers every close
task of the selected period plus every journal, and the capture fields follow the item you pick.
The dashboard **Evidence** tab was removed: its task/journal picker is this picker, and evidence
files are still uploaded from the work screen when a task is executed or reviewed.

## How it works

1. Open **Financial Documents**, choose a task or `Journal: …` from **Task or journal**.
2. The **Capture fields** line shows the field set the selection implies, and the form below it
   switches to those fields. Changing the selection clears whatever was typed for the old item.
3. Fill the fields and click **Save draft**. The draft records the selected item, so the list shows
   what it supports. Attach the original PDF, JPG or PNG as before.
4. **Edit** on a saved draft restores both the selected item and its fields.

The task's **department** decides the field set and the stored register type, so the existing
`financial_document.document_type` column and its `ck_fd_type` check constraint are unchanged.

| Selected item | Capture fields | Stored `document_type` |
|---|---|---|
| Accounts Payable task | Supplier invoice | `INVOICE` |
| Accounts Receivable task | Customer invoice or credit note | `INVOICE` |
| Bank task (bank, cash, charges) | Bank statement | `BANK` |
| Bank task whose name contains “payment” | Payment receipt | `PAYMENT` |
| General Ledger task | Journal supporting document | `JOURNAL` |
| Fixed Assets task | Fixed asset | `JOURNAL` |
| Intercompany task | Intercompany document | `JOURNAL` |
| A journal from the period | Journal supporting document | `JOURNAL` |

### Fields

* **Supplier invoice** — supplier, invoice number, invoice date, due date, subtotal, VAT, total, ERP reference.
* **Customer invoice or credit note** — customer, document number, document date, due date, subtotal, VAT, total, ERP reference.
* **Bank statement** — bank name, account reference, statement start/end, opening balance, closing balance, ERP closing balance.
* **Payment receipt** — payment reference, direction, payer/payee, payment date, amount, related invoice, bank reference.
* **Journal supporting document** — journal reference, journal date, description, debit/credit account, debit/credit amount, ERP posting reference.
* **Fixed asset** — asset number, description, acquisition date, cost, accumulated depreciation, disposal date, disposal proceeds, ERP reference.
* **Intercompany document** — counterparty entity, reference, document date, amount, currency, confirmation status, ERP reference.

## Database

The profile and the selected item now live in their own columns, so they are queryable and
constrained instead of being hidden in the field text:

| Column | Type | Purpose |
|---|---|---|
| `profile` | `VARCHAR(30) NOT NULL` | capture form: `PAYABLE`, `RECEIVABLE`, `BANK`, `PAYMENT`, `JOURNAL`, `ASSET`, `INTERCOMPANY` |
| `linked_record_id` | `VARCHAR(64) NULL` | id of the close task or journal the draft supports |
| `linked_record_label` | `VARCHAR(255) NULL` | its department and name, kept for the audit trail |

`document_type` keeps its `INVOICE`/`BANK`/`PAYMENT`/`JOURNAL` values and its existing check
constraint; `ck_fd_profile` restricts the new column, and `ix_fd_linked (period_id,
linked_record_id)` indexes the lookup. The linked record is either a `close_task` or a `journal`
id, so it cannot carry a single foreign key.

**Run `database/financial_documents_phase4.sql` once against `finance_close`**, after phase 2 and
phase 3. It is additive and re-runnable: it adds the columns when they are missing, backfills
`profile` for existing drafts from their `document_type`, then makes the column `NOT NULL` and adds
the check constraint and the index. Drafts written before the migration still open: the code falls
back to the default profile for the register type and to the legacy `docProfile`/`docRecordId`/
`docRecordLabel` keys that the first version of this screen wrote into `fields_text`.

## Validation performed

* Compiles with Java 21 and ECJ 3.40 against the Axon Ivy 12.0.16 libraries, MyFaces 2.2.15 and
  PrimeFaces 13.0.26 — the whole `src` and `src_dataClasses` tree, including the edited bean, store
  and the new `DocumentProfiles` class.
* `PASS: 49 business-rule checks`, `PASS: 10 deadline scheduling checks`, `PASS: 45 file-name
  checks` and **`PASS: 57 capture-profile checks`** (`test/core/DocumentProfilesTest.java` is new).
* Migration tested on **MySQL 8.0.46**: phase 2, 3 and 4 from a fresh database, and as an upgrade of
  an existing `INVOICE` draft, which was backfilled to `PAYABLE`; the script was applied twice
  without error; `ck_fd_profile` rejected an unknown profile and `ix_fd_linked` was created.
* **`PASS: 23 schema-aligned draft checks`** against that migrated database: the code writes and
  reloads `profile`, `linked_record_id` and `linked_record_label`, keeps a pre-migration draft
  readable, no longer duplicates the values in `fields_text`, and rewrites both `document_type` and
  `profile` when the selected task changes while editing.
* All XHTML views and JSON models parse, and `database/verify_storage.sql` runs against the
  migrated schema.

Not verified here: the rendered JSF picker (change listener behaviour, field switching) and the
Designer round trip. Open the tab as an Accountant, pick tasks from three different departments and
a journal, save each draft, then reopen them with Edit.
