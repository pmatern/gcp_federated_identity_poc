-- Spanner DDL for Customer table
-- This file contains the DDL statements to create the required tables in Google Cloud Spanner
-- Execute these statements in the Google Cloud Console or using gcloud CLI

CREATE TABLE customers (
  customer_id STRING(36) NOT NULL,
  first_name STRING(50) NOT NULL,
  last_name STRING(50) NOT NULL,
  email STRING(100) NOT NULL,
  phone_number STRING(20),
  join_identifier STRING(MAX),
  created_at TIMESTAMP NOT NULL OPTIONS (allow_commit_timestamp=true),
  updated_at TIMESTAMP NOT NULL OPTIONS (allow_commit_timestamp=true)
) PRIMARY KEY (customer_id);

-- Create unique index on email
CREATE UNIQUE INDEX idx_customers_email ON customers(email);

-- Create index on last name for efficient queries
CREATE INDEX idx_customers_last_name ON customers(last_name);