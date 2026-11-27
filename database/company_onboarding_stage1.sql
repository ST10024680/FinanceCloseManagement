-- STAGE 1 ONLY: schema foundation. DO NOT enable multi-company access until
-- application-side authorization is implemented and tested on EVERY data path.
-- Backup database before applying. MySQL 8.0.16+.
USE finance_close;

-- Existing entity.id is already referenced by close_period.entity_id.
-- Reuse that key as the company identity to avoid remapping historical periods.
CREATE TABLE IF NOT EXISTS company_profile (
  company_id VARCHAR(64) NOT NULL PRIMARY KEY,
  registration_number VARCHAR(80) NULL,
  trading_name VARCHAR(200) NULL,
  contact_email VARCHAR(254) NULL,
  contact_phone VARCHAR(50) NULL,
  address_line1 VARCHAR(255) NULL,
  address_line2 VARCHAR(255) NULL,
  city VARCHAR(100) NULL,
  country VARCHAR(100) NULL,
  financial_year_start_month TINYINT NOT NULL DEFAULT 1,
  status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  created_by VARCHAR(100) NOT NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  CONSTRAINT fk_company_profile_entity FOREIGN KEY(company_id) REFERENCES entity(id),
  CONSTRAINT ck_company_fy_start CHECK(financial_year_start_month BETWEEN 1 AND 12),
  CONSTRAINT ck_company_status CHECK(status IN ('ACTIVE','INACTIVE'))
) ENGINE=InnoDB;

-- Many-to-many membership. Deny by default: no memberships are seeded.
CREATE TABLE IF NOT EXISTS company_user (
  company_id VARCHAR(64) NOT NULL,
  ivy_username VARCHAR(100) NOT NULL,
  access_role VARCHAR(30) NOT NULL,
  is_active TINYINT(1) NOT NULL DEFAULT 1,
  granted_by VARCHAR(100) NOT NULL,
  granted_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY(company_id,ivy_username),
  KEY ix_company_user_lookup(ivy_username,is_active,company_id),
  CONSTRAINT fk_company_user_company FOREIGN KEY(company_id) REFERENCES entity(id),
  CONSTRAINT ck_company_access_role CHECK(access_role IN ('COMPANY_ADMIN','FINANCE_USER','READ_ONLY'))
) ENGINE=InnoDB;

-- One manager/controller/CFO assignment per company; usernames are validated
-- against Axon Ivy users and role membership by the Java service, not SQL.
CREATE TABLE IF NOT EXISTS company_management (
  company_id VARCHAR(64) NOT NULL PRIMARY KEY,
  finance_manager_username VARCHAR(100) NULL,
  controller_username VARCHAR(100) NULL,
  cfo_username VARCHAR(100) NULL,
  updated_by VARCHAR(100) NOT NULL,
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  CONSTRAINT fk_company_management_company FOREIGN KEY(company_id) REFERENCES entity(id)
) ENGINE=InnoDB;

-- Do not auto-assign existing users to companies. Admin must review grants.
-- Existing close_period -> entity and child period_id FKs remain unchanged.
SELECT 'Schema created. No company access granted. App authorization not installed.' AS stage1_status;
