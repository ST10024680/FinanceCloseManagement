-- Matches the supplied MySQL 8.0.16+ normalized schema.
-- NON-DESTRUCTIVE installer: no DROP, DELETE or reset of existing records.
-- Existing installations already using these tables do not need to run this file.
CREATE DATABASE IF NOT EXISTS finance_close DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE finance_close;
CREATE TABLE IF NOT EXISTS role_ref (role_name VARCHAR(40) NOT NULL PRIMARY KEY) ENGINE=InnoDB;
INSERT INTO role_ref(role_name) VALUES ('Accountant'),('SeniorAccountant'),('FinanceManager'),('FinancialController'),('CFO'),('SystemAdministrator') ON DUPLICATE KEY UPDATE role_name=role_ref.role_name;
CREATE TABLE IF NOT EXISTS entity (
 id VARCHAR(64) NOT NULL PRIMARY KEY, name VARCHAR(200) NOT NULL, currency CHAR(3) NOT NULL,
 UNIQUE KEY uq_entity_name(name), CONSTRAINT ck_entity_ccy CHECK(currency REGEXP '^[A-Z]{3}$')
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS approval_rules (
 id TINYINT NOT NULL PRIMARY KEY DEFAULT 1,
 manager_journal_threshold DECIMAL(18,2) NOT NULL DEFAULT 100000.00,
 controller_journal_threshold DECIMAL(18,2) NOT NULL DEFAULT 500000.00,
 reconciliation_threshold DECIMAL(18,2) NOT NULL DEFAULT 10000.00,
 escalation_days TINYINT NOT NULL DEFAULT 2, reminder_days TINYINT NOT NULL DEFAULT 1,
 CONSTRAINT ck_rules_single CHECK(id=1), CONSTRAINT ck_rules_mgr CHECK(manager_journal_threshold>=0),
 CONSTRAINT ck_rules_ctl CHECK(controller_journal_threshold>=manager_journal_threshold), CONSTRAINT ck_rules_rec CHECK(reconciliation_threshold>=0),
 CONSTRAINT ck_rules_esc CHECK(escalation_days BETWEEN 1 AND 30), CONSTRAINT ck_rules_rem CHECK(reminder_days BETWEEN 0 AND 30)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS task_template (
 id CHAR(36) NOT NULL PRIMARY KEY, department VARCHAR(100) NOT NULL, name VARCHAR(200) NOT NULL,
 owner_role VARCHAR(40) NOT NULL, owner_username VARCHAR(100) NULL, reviewer_role VARCHAR(40) NOT NULL,
 due_offset SMALLINT NOT NULL DEFAULT 0, is_mandatory TINYINT(1) NOT NULL DEFAULT 1,
 is_reconciliation TINYINT(1) NOT NULL DEFAULT 0, is_active TINYINT(1) NOT NULL DEFAULT 1,
 CONSTRAINT fk_tpl_owner FOREIGN KEY(owner_role) REFERENCES role_ref(role_name),
 CONSTRAINT fk_tpl_reviewer FOREIGN KEY(reviewer_role) REFERENCES role_ref(role_name),
 CONSTRAINT ck_tpl_offset CHECK(due_offset BETWEEN -31 AND 31)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS close_period (
 id CHAR(36) NOT NULL PRIMARY KEY, entity_id VARCHAR(64) NOT NULL, company VARCHAR(200) NOT NULL, currency CHAR(3) NOT NULL,
 period_year SMALLINT NOT NULL, period_month TINYINT NOT NULL, start_date DATE NOT NULL, end_date DATE NOT NULL, target_date DATE NOT NULL,
 manager VARCHAR(100) NOT NULL, controller VARCHAR(100) NOT NULL, cfo VARCHAR(100) NOT NULL,
 status VARCHAR(20) NOT NULL DEFAULT 'OPEN', created_by VARCHAR(100) NOT NULL, created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 UNIQUE KEY uq_period(entity_id,period_year,period_month), CONSTRAINT fk_period_entity FOREIGN KEY(entity_id) REFERENCES entity(id),
 CONSTRAINT ck_period_year CHECK(period_year BETWEEN 2000 AND 2100), CONSTRAINT ck_period_month CHECK(period_month BETWEEN 1 AND 12),
 CONSTRAINT ck_period_target CHECK(target_date>=end_date), CONSTRAINT ck_period_users CHECK(manager<>controller AND manager<>cfo AND controller<>cfo),
 CONSTRAINT ck_period_status CHECK(status IN ('OPEN','CONTROLLER_REVIEW','CFO_REVIEW','CLOSED'))
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS close_task (
 id CHAR(36) NOT NULL PRIMARY KEY, period_id CHAR(36) NOT NULL, template_id CHAR(36) NULL,
 name VARCHAR(200) NOT NULL, department VARCHAR(100) NOT NULL, owner_role VARCHAR(40) NOT NULL, owner_username VARCHAR(100) NULL, reviewer_role VARCHAR(40) NOT NULL,
 is_mandatory TINYINT(1) NOT NULL DEFAULT 1, is_reconciliation TINYINT(1) NOT NULL DEFAULT 0, due_offset SMALLINT NOT NULL DEFAULT 0, due_date DATE NOT NULL,
 status VARCHAR(20) NOT NULL DEFAULT 'PENDING', comment TEXT NULL, submitted_by VARCHAR(100) NULL, reviewed_by VARCHAR(100) NULL, account VARCHAR(100) NULL,
 opening_balance DECIMAL(18,2) NOT NULL DEFAULT 0, bank_balance DECIMAL(18,2) NOT NULL DEFAULT 0, erp_balance DECIMAL(18,2) NOT NULL DEFAULT 0, difference DECIMAL(18,2) NOT NULL DEFAULT 0,
 last_notice_date DATE NULL, is_escalated TINYINT(1) NOT NULL DEFAULT 0,
 KEY ix_task_period_status(period_id,status), KEY ix_task_due(due_date),
 CONSTRAINT fk_task_period FOREIGN KEY(period_id) REFERENCES close_period(id) ON DELETE CASCADE,
 CONSTRAINT fk_task_template FOREIGN KEY(template_id) REFERENCES task_template(id) ON DELETE SET NULL,
 CONSTRAINT fk_task_owner FOREIGN KEY(owner_role) REFERENCES role_ref(role_name), CONSTRAINT fk_task_reviewer FOREIGN KEY(reviewer_role) REFERENCES role_ref(role_name),
 CONSTRAINT ck_task_status CHECK(status IN ('PENDING','SUBMITTED','RETURNED','BLOCKED','APPROVED'))
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS exception_record (
 id CHAR(36) NOT NULL PRIMARY KEY, period_id CHAR(36) NOT NULL, task_id CHAR(36) NOT NULL,
 reason VARCHAR(4000) NOT NULL, description TEXT NULL, amount DECIMAL(18,2) NOT NULL DEFAULT 0, status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
 resolution TEXT NULL, created_by VARCHAR(100) NOT NULL, resolved_by VARCHAR(100) NULL, KEY ix_exc_period_status(period_id,status),
 CONSTRAINT fk_exc_period FOREIGN KEY(period_id) REFERENCES close_period(id) ON DELETE CASCADE,
 CONSTRAINT fk_exc_task FOREIGN KEY(task_id) REFERENCES close_task(id) ON DELETE CASCADE, CONSTRAINT ck_exc_status CHECK(status IN ('OPEN','RESOLVED'))
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS journal (
 id CHAR(36) NOT NULL PRIMARY KEY, period_id CHAR(36) NOT NULL, description VARCHAR(4000) NOT NULL, reason VARCHAR(4000) NOT NULL,
 currency CHAR(3) NOT NULL, amount DECIMAL(18,2) NOT NULL, status VARCHAR(20) NOT NULL DEFAULT 'PENDING', created_by VARCHAR(100) NOT NULL,
 stage TINYINT NOT NULL DEFAULT 0, posting_reference VARCHAR(200) NULL, KEY ix_journal_period_status(period_id,status),
 CONSTRAINT fk_journal_period FOREIGN KEY(period_id) REFERENCES close_period(id) ON DELETE CASCADE,
 CONSTRAINT ck_journal_amount CHECK(amount>0), CONSTRAINT ck_journal_status CHECK(status IN ('PENDING','APPROVED','REJECTED','POSTED','CANCELLED'))
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS journal_line (
 journal_id CHAR(36) NOT NULL, line_no TINYINT NOT NULL, account VARCHAR(100) NOT NULL, debit DECIMAL(18,2) NOT NULL DEFAULT 0, credit DECIMAL(18,2) NOT NULL DEFAULT 0,
 PRIMARY KEY(journal_id,line_no), CONSTRAINT fk_jl_journal FOREIGN KEY(journal_id) REFERENCES journal(id) ON DELETE CASCADE,
 CONSTRAINT ck_jl_side CHECK(debit>=0 AND credit>=0 AND (debit=0 OR credit=0))
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS journal_route_stage (
 journal_id CHAR(36) NOT NULL, stage_no TINYINT NOT NULL, role_name VARCHAR(40) NOT NULL,
 PRIMARY KEY(journal_id,stage_no), CONSTRAINT fk_jrs_journal FOREIGN KEY(journal_id) REFERENCES journal(id) ON DELETE CASCADE,
 CONSTRAINT fk_jrs_role FOREIGN KEY(role_name) REFERENCES role_ref(role_name)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS journal_approval (
 journal_id CHAR(36) NOT NULL, stage_no TINYINT NOT NULL, approver VARCHAR(100) NOT NULL, approved_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 PRIMARY KEY(journal_id,stage_no), UNIQUE KEY uq_one_stage_per_person(journal_id,approver),
 CONSTRAINT fk_ja_journal FOREIGN KEY(journal_id) REFERENCES journal(id) ON DELETE CASCADE
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS accrual (
 id CHAR(36) NOT NULL PRIMARY KEY, period_id CHAR(36) NOT NULL, journal_id CHAR(36) NOT NULL, description VARCHAR(4000) NOT NULL,
 amount DECIMAL(18,2) NOT NULL, reversal_date DATE NOT NULL, status VARCHAR(20) NOT NULL DEFAULT 'SCHEDULED', reversal_journal_id CHAR(36) NULL,
 KEY ix_accrual_due(status,reversal_date), CONSTRAINT fk_acc_period FOREIGN KEY(period_id) REFERENCES close_period(id) ON DELETE CASCADE,
 CONSTRAINT fk_acc_journal FOREIGN KEY(journal_id) REFERENCES journal(id) ON DELETE CASCADE,
 CONSTRAINT fk_acc_rev FOREIGN KEY(reversal_journal_id) REFERENCES journal(id) ON DELETE SET NULL,
 CONSTRAINT ck_acc_status CHECK(status IN ('SCHEDULED','REVERSAL_REQUESTED','CANCELLED'))
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS attachment (
 id CHAR(36) NOT NULL PRIMARY KEY, period_id CHAR(36) NOT NULL, record_id CHAR(36) NOT NULL, filename VARCHAR(255) NOT NULL,
 media_type VARCHAR(150) NULL, uploaded_by VARCHAR(100) NOT NULL, uploaded_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3), content LONGBLOB NOT NULL,
 KEY ix_att_record(period_id,record_id), CONSTRAINT fk_att_period FOREIGN KEY(period_id) REFERENCES close_period(id) ON DELETE CASCADE,
 CONSTRAINT ck_att_size CHECK(OCTET_LENGTH(content)<=2097152)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS work_item (
 id CHAR(36) NOT NULL PRIMARY KEY, period_id CHAR(36) NOT NULL, record_id CHAR(36) NOT NULL, kind VARCHAR(30) NOT NULL, title VARCHAR(500) NOT NULL,
 role_name VARCHAR(40) NOT NULL, owner_username VARCHAR(100) NULL, due_date DATE NULL, status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
 native_task_id BIGINT NOT NULL DEFAULT 0, dispatched_at DATETIME(3) NULL, KEY ix_work_inbox(status,role_name,owner_username), KEY ix_work_record(period_id,record_id),
 CONSTRAINT fk_work_period FOREIGN KEY(period_id) REFERENCES close_period(id) ON DELETE CASCADE, CONSTRAINT fk_work_role FOREIGN KEY(role_name) REFERENCES role_ref(role_name),
 CONSTRAINT ck_work_kind CHECK(kind IN ('TASK_EXECUTE','TASK_REVIEW','EXCEPTION','JOURNAL_APPROVAL','CLOSE_CONTROLLER','CLOSE_CFO','ESCALATION')),
 CONSTRAINT ck_work_status CHECK(status IN ('PENDING','DONE','CANCELLED'))
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS notice (
 id CHAR(36) NOT NULL PRIMARY KEY, period_id CHAR(36) NOT NULL, recipient VARCHAR(100) NOT NULL, message VARCHAR(4000) NOT NULL,
 created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3), KEY ix_notice_recipient(recipient,created_at),
 CONSTRAINT fk_notice_period FOREIGN KEY(period_id) REFERENCES close_period(id) ON DELETE CASCADE
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS audit_log (
 id CHAR(36) NOT NULL PRIMARY KEY, period_id CHAR(36) NULL, record_id CHAR(36) NULL, actor VARCHAR(100) NOT NULL, action VARCHAR(60) NOT NULL, detail TEXT NULL,
 created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3), KEY ix_audit_period(period_id,created_at), KEY ix_audit_record(record_id)
) ENGINE=InnoDB;
CREATE OR REPLACE VIEW v_period_dashboard AS
SELECT p.id,p.company,p.period_year,p.period_month,p.status,p.target_date,
 COUNT(t.id) AS total_tasks,COALESCE(SUM(t.status='APPROVED'),0) AS approved_tasks,COALESCE(SUM(t.status='SUBMITTED'),0) AS in_review,
 COALESCE(FLOOR(100*SUM(t.status='APPROVED')/NULLIF(COUNT(t.id),0)),0) AS completion_pct,
 (SELECT COUNT(*) FROM exception_record e WHERE e.period_id=p.id AND e.status<>'RESOLVED') AS open_exceptions,
 (SELECT COALESCE(SUM(j.amount),0) FROM journal j WHERE j.period_id=p.id AND j.status='PENDING') AS pending_journal_amount
FROM close_period p LEFT JOIN close_task t ON t.period_id=p.id
GROUP BY p.id,p.company,p.period_year,p.period_month,p.status,p.target_date;
-- Seed only missing defaults. Existing configuration is not overwritten.
INSERT INTO entity(id,name,currency) SELECT 'abc-manufacturing','ABC Manufacturing','ZAR'
WHERE NOT EXISTS(SELECT 1 FROM entity WHERE id='abc-manufacturing' OR name='ABC Manufacturing');
INSERT INTO approval_rules(id) SELECT 1 WHERE NOT EXISTS(SELECT 1 FROM approval_rules WHERE id=1);
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Accounts Payable','AP reconciliation','Accountant','SeniorAccountant',-3,1,1,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Accounts Payable' AND name='AP reconciliation');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Accounts Payable','Outstanding invoices','Accountant','SeniorAccountant',-2,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Accounts Payable' AND name='Outstanding invoices');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Accounts Payable','GRNI review','Accountant','SeniorAccountant',-1,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Accounts Payable' AND name='GRNI review');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Accounts Payable','Supplier statement reconciliation','Accountant','SeniorAccountant',0,1,1,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Accounts Payable' AND name='Supplier statement reconciliation');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Accounts Payable','AP ageing review','Accountant','SeniorAccountant',-3,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Accounts Payable' AND name='AP ageing review');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Accounts Payable','AP cut-off review','Accountant','SeniorAccountant',-2,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Accounts Payable' AND name='AP cut-off review');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Accounts Payable','Supplier debit balances','Accountant','SeniorAccountant',-1,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Accounts Payable' AND name='Supplier debit balances');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Accounts Receivable','AR reconciliation','Accountant','SeniorAccountant',0,1,1,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Accounts Receivable' AND name='AR reconciliation');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Accounts Receivable','Customer ageing','Accountant','SeniorAccountant',-3,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Accounts Receivable' AND name='Customer ageing');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Accounts Receivable','Bad debt review','Accountant','SeniorAccountant',-2,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Accounts Receivable' AND name='Bad debt review');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Accounts Receivable','Credit notes','Accountant','SeniorAccountant',-1,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Accounts Receivable' AND name='Credit notes');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Accounts Receivable','Receipts reconciliation','Accountant','SeniorAccountant',0,1,1,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Accounts Receivable' AND name='Receipts reconciliation');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Accounts Receivable','AR cut-off review','Accountant','SeniorAccountant',-3,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Accounts Receivable' AND name='AR cut-off review');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Accounts Receivable','Customer credit balances','Accountant','SeniorAccountant',-2,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Accounts Receivable' AND name='Customer credit balances');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'General Ledger','Suspense account review','Accountant','SeniorAccountant',-1,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='General Ledger' AND name='Suspense account review');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'General Ledger','Accruals','Accountant','SeniorAccountant',0,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='General Ledger' AND name='Accruals');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'General Ledger','Prepayments','Accountant','SeniorAccountant',-3,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='General Ledger' AND name='Prepayments');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'General Ledger','Journal review','Accountant','SeniorAccountant',-2,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='General Ledger' AND name='Journal review');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'General Ledger','GL reconciliation','Accountant','SeniorAccountant',-1,1,1,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='General Ledger' AND name='GL reconciliation');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'General Ledger','Trial balance review','Accountant','SeniorAccountant',0,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='General Ledger' AND name='Trial balance review');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'General Ledger','Tax control reconciliation','Accountant','SeniorAccountant',-3,1,1,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='General Ledger' AND name='Tax control reconciliation');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Bank','Bank reconciliation','Accountant','SeniorAccountant',-2,1,1,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Bank' AND name='Bank reconciliation');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Bank','Outstanding payments','Accountant','SeniorAccountant',-1,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Bank' AND name='Outstanding payments');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Bank','Unidentified receipts','Accountant','SeniorAccountant',0,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Bank' AND name='Unidentified receipts');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Bank','Bank charges','Accountant','SeniorAccountant',-3,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Bank' AND name='Bank charges');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Bank','Petty cash reconciliation','Accountant','SeniorAccountant',-2,1,1,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Bank' AND name='Petty cash reconciliation');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Bank','Cash clearing review','Accountant','SeniorAccountant',-1,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Bank' AND name='Cash clearing review');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Bank','Payment cut-off review','Accountant','SeniorAccountant',0,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Bank' AND name='Payment cut-off review');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Fixed Assets','Asset additions','Accountant','SeniorAccountant',-3,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Fixed Assets' AND name='Asset additions');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Fixed Assets','Asset disposals','Accountant','SeniorAccountant',-2,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Fixed Assets' AND name='Asset disposals');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Fixed Assets','Depreciation','Accountant','SeniorAccountant',-1,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Fixed Assets' AND name='Depreciation');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Fixed Assets','Asset register reconciliation','Accountant','SeniorAccountant',0,1,1,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Fixed Assets' AND name='Asset register reconciliation');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Fixed Assets','Capital work in progress','Accountant','SeniorAccountant',-3,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Fixed Assets' AND name='Capital work in progress');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Fixed Assets','Asset impairment review','Accountant','SeniorAccountant',-2,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Fixed Assets' AND name='Asset impairment review');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Fixed Assets','Asset supporting evidence','Accountant','SeniorAccountant',-1,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Fixed Assets' AND name='Asset supporting evidence');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Intercompany','Intercompany balances','Accountant','SeniorAccountant',0,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Intercompany' AND name='Intercompany balances');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Intercompany','Difference investigation','Accountant','SeniorAccountant',-3,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Intercompany' AND name='Difference investigation');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Intercompany','Confirmation between entities','Accountant','SeniorAccountant',-2,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Intercompany' AND name='Confirmation between entities');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Intercompany','Intercompany reconciliation','Accountant','SeniorAccountant',-1,1,1,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Intercompany' AND name='Intercompany reconciliation');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Intercompany','Intercompany journals','Accountant','SeniorAccountant',0,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Intercompany' AND name='Intercompany journals');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Intercompany','Intercompany cut-off','Accountant','SeniorAccountant',-3,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Intercompany' AND name='Intercompany cut-off');
INSERT INTO task_template(id,department,name,owner_role,reviewer_role,due_offset,is_mandatory,is_reconciliation,is_active)
SELECT UUID(),'Intercompany','Intercompany sign-off','Accountant','SeniorAccountant',-2,1,0,1
WHERE NOT EXISTS(SELECT 1 FROM task_template WHERE department='Intercompany' AND name='Intercompany sign-off');
