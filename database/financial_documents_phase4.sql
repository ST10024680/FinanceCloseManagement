-- Apply AFTER financial_documents_phase3.sql to the existing finance_close database.
-- Adds the columns the financial document register now uses: which close task or journal a draft
-- supports, and which capture form it was filled in with. Additive and re-runnable: existing drafts
-- are backfilled from their document_type and keep their field text unchanged.
-- Run it from MySQL Workbench or the mysql client as an account that may CREATE ROUTINE (for
-- example root); the application itself keeps using its limited account. The helper procedure is
-- dropped again at the end of the script.
USE finance_close;

DROP PROCEDURE IF EXISTS fc_phase4_financial_document;
DELIMITER $$
CREATE PROCEDURE fc_phase4_financial_document()
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                  WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='financial_document' AND COLUMN_NAME='profile') THEN
    ALTER TABLE financial_document ADD COLUMN profile VARCHAR(30) NULL AFTER document_type;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                  WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='financial_document' AND COLUMN_NAME='linked_record_id') THEN
    ALTER TABLE financial_document ADD COLUMN linked_record_id VARCHAR(64) NULL AFTER profile;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                  WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='financial_document' AND COLUMN_NAME='linked_record_label') THEN
    ALTER TABLE financial_document ADD COLUMN linked_record_label VARCHAR(255) NULL AFTER linked_record_id;
  END IF;

  -- Drafts written before this migration have no profile: the register type implies the default one.
  UPDATE financial_document
     SET profile=CASE document_type
                    WHEN 'INVOICE' THEN 'PAYABLE'
                    WHEN 'BANK' THEN 'BANK'
                    WHEN 'PAYMENT' THEN 'PAYMENT'
                    ELSE 'JOURNAL'
                  END
   WHERE profile IS NULL;

  IF (SELECT IS_NULLABLE FROM information_schema.COLUMNS
       WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='financial_document' AND COLUMN_NAME='profile')='YES' THEN
    ALTER TABLE financial_document MODIFY COLUMN profile VARCHAR(30) NOT NULL;
  END IF;

  IF NOT EXISTS (SELECT 1 FROM information_schema.TABLE_CONSTRAINTS
                  WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='financial_document'
                    AND CONSTRAINT_NAME='ck_fd_profile') THEN
    ALTER TABLE financial_document
      ADD CONSTRAINT ck_fd_profile CHECK(profile IN ('PAYABLE','RECEIVABLE','BANK','PAYMENT','JOURNAL','ASSET','INTERCOMPANY'));
  END IF;

  IF NOT EXISTS (SELECT 1 FROM information_schema.STATISTICS
                  WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='financial_document' AND INDEX_NAME='ix_fd_linked') THEN
    ALTER TABLE financial_document ADD INDEX ix_fd_linked (period_id, linked_record_id);
  END IF;
END$$
DELIMITER ;

CALL fc_phase4_financial_document();
DROP PROCEDURE fc_phase4_financial_document;

-- The linked record is a close_task or a journal id, so it cannot carry a single foreign key.
-- The period foreign key still blocks deleting a period that owns drafts, and the stored label
-- keeps the audit trail readable after the task or journal itself is gone.
SELECT profile,COUNT(*) AS drafts FROM financial_document GROUP BY profile ORDER BY profile;
