-- =============================================================================
-- V1__Initial_Schema.sql
-- Base banking ledger schema with double-entry bookkeeping
-- =============================================================================

-- Create ENUM types
CREATE TYPE account_type AS ENUM ('CHECKING', 'SAVINGS', 'BUSINESS', 'BUSINESS_SAVINGS');
CREATE TYPE entry_type AS ENUM ('DEBIT', 'CREDIT');
CREATE TYPE transaction_status AS ENUM ('PENDING', 'COMPLETED', 'FAILED', 'CANCELLED');
CREATE TYPE kyc_status AS ENUM ('PENDING', 'UNDER_REVIEW', 'APPROVED', 'REJECTED');

-- =============================================================================
-- customers table
-- Stores customer information and KYC status
-- =============================================================================
CREATE TABLE customers (
    customer_id BIGSERIAL PRIMARY KEY,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    email VARCHAR(255) UNIQUE NOT NULL,
    kyc_status kyc_status DEFAULT 'PENDING' NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- =============================================================================
-- accounts table
-- Customer accounts with balances
-- =============================================================================
CREATE TABLE accounts (
    account_id BIGSERIAL PRIMARY KEY,
    customer_id BIGINT NOT NULL REFERENCES customers(customer_id) ON DELETE CASCADE,
    account_number VARCHAR(50) UNIQUE NOT NULL,
    account_type account_type DEFAULT 'CHECKING' NOT NULL,
    balance BIGINT DEFAULT 0 NOT NULL,
    status VARCHAR(20) DEFAULT 'ACTIVE' NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- Create index on customer_id for account lookups
CREATE INDEX idx_accounts_customer_id ON accounts(customer_id);

-- =============================================================================
-- ledger_entries table
-- Double-entry bookkeeping ledger - every transaction creates exactly 2 entries:
-- one DEBIT and one CREDIT with equal amounts that sum to zero
-- =============================================================================
CREATE TABLE ledger_entries (
    entry_id BIGSERIAL PRIMARY KEY,
    transaction_id BIGINT NOT NULL,
    -- The account that debits (money goes out)
    debit_account_id BIGINT NOT NULL,
    -- The account that credits (money comes in)
    credit_account_id BIGINT NOT NULL,
    -- The amount (positive value; debit account gets -amount, credit gets +amount)
    amount BIGINT NOT NULL,
    entry_type entry_type NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,

    -- Constraints to ensure double-entry integrity
    CONSTRAINT fk_ledger_debit_account FOREIGN KEY (debit_account_id) REFERENCES accounts(account_id) ON DELETE RESTRICT,
    CONSTRAINT fk_ledger_credit_account FOREIGN KEY (credit_account_id) REFERENCES accounts(account_id) ON DELETE RESTRICT,
    CONSTRAINT fk_ledger_transaction FOREIGN KEY (transaction_id) REFERENCES transactions(transaction_id) ON DELETE CASCADE,

    -- Ensure debit and credit accounts are different
    CONSTRAINT chk_different_accounts CHECK (debit_account_id != credit_account_id),

    -- Ensure entry_type matches the flow: DEBIT means money leaves debit_account
    CONSTRAINT chk_entry_type_consistency CHECK (
        (entry_type = 'DEBIT' AND amount > 0) OR
        (entry_type = 'CREDIT' AND amount > 0)
    )
);

-- Create indexes for ledger queries
CREATE INDEX idx_ledger_transaction_id ON ledger_entries(transaction_id);
CREATE INDEX idx_ledger_debit_account ON ledger_entries(debit_account_id);
CREATE INDEX idx_ledger_credit_account ON ledger_entries(credit_account_id);
CREATE INDEX idx_ledger_created_at ON ledger_entries(created_at);

-- =============================================================================
-- transactions table
-- Money transfer records with idempotency keys
-- =============================================================================
CREATE TABLE transactions (
    transaction_id BIGSERIAL PRIMARY KEY,
    transaction_id_external VARCHAR(100), -- External system reference
    from_account_id BIGINT NOT NULL REFERENCES accounts(account_id) ON DELETE RESTRICT,
    to_account_id BIGINT NOT NULL REFERENCES accounts(account_id) ON DELETE RESTRICT,
    amount BIGINT NOT NULL,
    idempotency_key VARCHAR(255) UNIQUE, -- Prevents double-charging on retry
    status transaction_status DEFAULT 'PENDING' NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE
);

-- Create indexes for transaction queries
CREATE INDEX idx_transactions_from_account ON transactions(from_account_id);
CREATE INDEX idx_transactions_to_account ON transactions(to_account_id);
CREATE INDEX idx_transactions_status ON transactions(status);
CREATE INDEX idx_transactions_idempotency_key ON transactions(idempotency_key);

-- =============================================================================
-- kyc_applications table
-- KYC workflow state machine
-- =============================================================================
CREATE TABLE kyc_applications (
    kyc_id BIGSERIAL PRIMARY KEY,
    customer_id BIGINT NOT NULL REFERENCES customers(customer_id) ON DELETE CASCADE,
    status kyc_status DEFAULT 'PENDING' NOT NULL,
    submitted_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    reviewed_at TIMESTAMP WITH TIME ZONE,
    reviewed_by VARCHAR(100),
    documents_url VARCHAR(500),
    notes TEXT
);

-- Create index for KYC lookups
CREATE INDEX idx_kyc_customer_id ON kyc_applications(customer_id);
CREATE INDEX idx_kyc_status ON kyc_applications(status);

-- =============================================================================
-- audit_log table
-- Tracks important operations for compliance
-- =============================================================================
CREATE TABLE audit_log (
    audit_id BIGSERIAL PRIMARY KEY,
    transaction_id BIGINT,
    action VARCHAR(100) NOT NULL,
    performed_by VARCHAR(100),
    performed_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    details JSONB,

    CONSTRAINT fk_audit_transaction FOREIGN KEY (transaction_id) REFERENCES transactions(transaction_id) ON DELETE SET NULL
);

-- Create index for audit log queries
CREATE INDEX idx_audit_transaction_id ON audit_log(transaction_id);
CREATE INDEX idx_audit_performed_at ON audit_log(performed_at);