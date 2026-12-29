-- Test only: a migration after the control schema, for maintenance runs that find one pending. Never part of the product.
COMMENT ON TABLE maintenance_receipt IS 'synthetic later migration';
