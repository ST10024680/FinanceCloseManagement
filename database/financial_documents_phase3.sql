-- Apply AFTER financial_documents_phase2.sql to the existing finance_close database.
-- Additive: does not modify or delete existing drafts, financial records, or attachments.
-- filename holds the complete stored name, extension included, and is limited to 180 characters;
-- the application fits the server-side name to that width and derives media_type from the bytes.
USE finance_close;
CREATE TABLE IF NOT EXISTS financial_document_file (
 id CHAR(36) NOT NULL PRIMARY KEY,
 document_id CHAR(36) NOT NULL,
 filename VARCHAR(180) NOT NULL,
 media_type VARCHAR(80) NOT NULL,
 file_data MEDIUMBLOB NOT NULL,
 uploaded_by VARCHAR(100) NOT NULL,
 uploaded_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 INDEX ix_fdf_document (document_id, uploaded_at),
 CONSTRAINT fk_fdf_document FOREIGN KEY (document_id) REFERENCES financial_document(id)
) ENGINE=InnoDB;
