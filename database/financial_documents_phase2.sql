-- Run once against the existing finance_close MySQL database; additive only.
USE finance_close;
CREATE TABLE IF NOT EXISTS financial_document (
 id CHAR(36) NOT NULL PRIMARY KEY,
 period_id CHAR(36) NOT NULL,
 document_type VARCHAR(20) NOT NULL,
 fields_text TEXT NOT NULL,
 created_by VARCHAR(100) NOT NULL,
 created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 updated_by VARCHAR(100) NOT NULL,
 updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 INDEX ix_fd_period (period_id,updated_at),
 CONSTRAINT fk_fd_period FOREIGN KEY(period_id) REFERENCES close_period(id),
 CONSTRAINT ck_fd_type CHECK(document_type IN ('INVOICE','BANK','PAYMENT','JOURNAL'))
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS financial_document_audit (
 id CHAR(36) NOT NULL PRIMARY KEY,
 document_id CHAR(36) NOT NULL,
 period_id CHAR(36) NOT NULL,
 actor VARCHAR(100) NOT NULL,
 action VARCHAR(40) NOT NULL,
 created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 INDEX ix_fd_audit_document(document_id,created_at),
 CONSTRAINT fk_fd_audit_doc FOREIGN KEY(document_id) REFERENCES financial_document(id)
) ENGINE=InnoDB;
