# Phase 3 — server-side file-name handling

Phase 3 stores the original PDF, JPG or PNG attached to a financial document draft. The browser
reports a file name and a content type with the upload, but neither is trustworthy: the name can
carry a client path, can be longer than the register accepts, and the content type is derived from
the browser's own guess. This change moves the decision to the server.

## What was wrong

`FinancialDocumentStore.upload` used the browser name directly after removing the directory part:

* It validated a stem of **1–180** characters plus the extension, so a name of up to **184**
  characters passed. `financial_document_file.filename` is `VARCHAR(180)` and MySQL 8 runs in
  strict mode by default, so the insert failed with `Data too long for column 'filename'`. The user
  saw the generic *"Unable to upload file. Apply database/financial_documents_phase3.sql first."*
  message for a perfectly valid PDF.
* The allowed character set was ASCII-only. Real names such as `Invoice – September.pdf` or
  `Ståle Kvittering.pdf` were refused with *"Use a PDF, JPG or PNG with a simple filename"*.
* The stored media type came from the **extension**, and any declared type other than
  `application/pdf`, `image/png`, `image/jpeg` or `application/octet-stream` was rejected. Browsers
  that report `image/jpg` or `image/pjpeg` could not upload a JPG at all.
* The bytes were checked afterwards, against the type the extension implied, so a mislabelled file
  produced a message about its contents rather than about its name.

## What the server does now

`DocumentFileNames` (`src/finance/close/management/core`) is a pure, dependency-free policy class
that turns the client name into the **one name the server stores and later returns**:

| Client name | Stored name |
|---|---|
| `C:\fakepath\Statement.pdf` | `Statement.pdf` |
| `../evil.pdf` | `evil.pdf` |
| `Statement .pdf` | `Statement.pdf` |
| `Monthly   Invoice (final) v2.pdf` | `Monthly Invoice (final) v2.pdf` |
| `Statement.PDF` | `Statement.pdf` |
| `Invoice – September.pdf` | `Invoice - September.pdf` |
| `September’s close.pdf` | `September's close.pdf` |
| `Ståle Kvittering.pdf` | `Ståle Kvittering.pdf` |
| `...pdf` | `document.pdf` |
| 184 × `a` + `.pdf` | 176 × `a` + `.pdf` (180 characters) |
| `Statement.exe` | refused |
| `in<voice.pdf` | refused |

Rules:

* Any directory part (both separators), and any character the client cannot show, is removed.
* Control and direction-override characters are dropped; runs of whitespace collapse to one space;
  leading and trailing spaces and dots are trimmed.
* Typographic dashes, quotes and the ellipsis are folded to their ASCII form instead of being
  rejected. Letters outside ASCII are kept, because the column and connection are UTF-8.
* Letters, digits, spaces and `. _ - ( ) [ ] + & ' , # @ % !` are accepted; `<>:"|?*` and
  semicolons are refused, which also blocks header injection. `/` and `\` are treated as directory
  separators and removed with everything before them.
* The whole name — stem plus extension — is fitted to the 180 characters of
  `financial_document_file.filename`, first by truncating the stem and then by trimming the cut
  edge, so a truncated name never ends in a space or a dot before its extension.
* The extension must be `.pdf`, `.png`, `.jpg` or `.jpeg` and is stored in lower case.

`FinancialDocumentStore.upload` now uses that name, detects the media type from the **bytes**
(`%PDF-`, the PNG signature, `FF D8 FF` for JPEG) and returns the stored name, which the upload
message shows. Browser spellings of the same format (`image/jpg`, `image/pjpeg`, `image/x-png`,
`application/x-pdf`, `application/octet-stream`) are accepted; a declared type that contradicts the
bytes is refused, and an extension that contradicts them is refused before anything is written. The
register therefore always holds a name whose extension matches its stored media type.

`CloseCentreBean.downloadFinancialDocument` returns the stored name and content type, falls back to
`document`/`application/octet-stream` for rows written before this change, and no longer refuses the
download once the period leaves `OPEN` — the controller, CFO and audit stages must still be able to
open the evidence that was retained with the draft.

## Database

No schema change and no migration. `financial_document_file.filename` stays `VARCHAR(180)`; every
row written by the previous version is already 180 characters or shorter and keeps its exact name.
`database/verify_storage.sql` now also lists the phase-3 attachments. (The task-link columns added
later are a separate, additive migration: `financial_documents_phase4.sql`, described in
`FINANCIAL_DOCUMENTS_TASKS.md`.)

## Validation performed

* The complete application (all `src` and `src_dataClasses` sources, including `CloseService`,
  `MySqlCloseStore`, `FinancialDocumentStore` and `CloseCentreBean`) compiles with Java 21 and
  ECJ 3.40 against the Axon Ivy 12.0.16 libraries, MyFaces 2.2.15 and PrimeFaces 13.0.26.
* Pure suites: **PASS: 49 business-rule checks**, **PASS: 10 deadline scheduling checks** and
  **PASS: 45 file-name checks** (`test/core/DocumentFileNamesTest.java` is new).
* A round-trip harness compiled the real `FinancialDocumentStore` against a stub connection and ran
  it on **MySQL 8.0.46** (`STRICT_TRANS_TABLES` on, schema from `database/`): **PASS: 19 document
  file round-trip checks**. It uploads a 184-character name, a `C:\fakepath\` path with an
  upper-case `.JPG` and an `image/jpg` type, and a name with `å` and an en dash; it then lists and
  downloads them byte-for-byte, checks period scoping, and confirms that an `.exe` name, a type
  that contradicts the bytes, an extension that contradicts the bytes and a non-document payload
  are all refused without adding a row.
* The same schema was used to confirm the defect: inserting the old validator's 184-character name
  directly raised `ERROR 1406 (22001): Data too long for column 'filename'`.
* All XHTML views and JSON models parse.

The test runners needed two repairs to be runnable at all: `FinancialDocumentStore` has to be
excluded from the suites that compile the Ivy-free core (it opens its connection through
`CloseService`), and the PowerShell runner now compiles with `-encoding UTF-8` so the non-ASCII
test names are read correctly.

## Still to check in Designer

Rendered JSF upload and download, the browser's saved name for a truncated or non-ASCII name, and
the download after a period has been sent for controller approval. No Ivy runtime or browser was
available here.
