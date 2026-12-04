package com.labresource.platform.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class SchemaConstraintInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SchemaConstraintInitializer.class);

    private final JdbcTemplate jdbcTemplate;

    public SchemaConstraintInitializer(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            String constraintDef = jdbcTemplate.query(
                    "SELECT pg_get_constraintdef(oid) FROM pg_constraint WHERE conname = 'work_orders_type_check'",
                    rs -> rs.next() ? rs.getString(1) : null
            );
            if (constraintDef != null && !constraintDef.contains("CALIBRATION")) {
                jdbcTemplate.execute("ALTER TABLE work_orders DROP CONSTRAINT IF EXISTS work_orders_type_check");
                jdbcTemplate.execute(
                        "ALTER TABLE work_orders ADD CONSTRAINT work_orders_type_check " +
                        "CHECK (type IN ('PREVENTIVE', 'CORRECTIVE', 'CALIBRATION'))"
                );
                log.info("Updated work_orders_type_check constraint to include CALIBRATION");
            }
        } catch (Exception ex) {
            log.warn("Skipped work_orders_type_check verification: {}", ex.getMessage());
        }

        try {
            String agreementConstraint = jdbcTemplate.query(
                    "SELECT pg_get_constraintdef(oid) FROM pg_constraint WHERE conname = 'sharing_agreements_status_check'",
                    rs -> rs.next() ? rs.getString(1) : null
            );
            if (agreementConstraint != null && !agreementConstraint.contains("REVOKED")) {
                jdbcTemplate.execute("ALTER TABLE sharing_agreements DROP CONSTRAINT IF EXISTS sharing_agreements_status_check");
                jdbcTemplate.execute(
                        "ALTER TABLE sharing_agreements ADD CONSTRAINT sharing_agreements_status_check " +
                        "CHECK (status IN ('PENDING_PARTNER_APPROVAL', 'PENDING_OWNER_APPROVAL', 'APPROVED', 'REJECTED', 'REVOKED'))"
                );
                log.info("Updated sharing_agreements_status_check constraint to include REVOKED");
            }
        } catch (Exception ex) {
            log.warn("Skipped sharing_agreements_status_check verification: {}", ex.getMessage());
        }

        backfillFinanceColumns();
    }

    private void backfillFinanceColumns() {
        try {
            jdbcTemplate.execute(
                    "UPDATE usage_charges uc " +
                    "SET user_institution_id = u.institution_id " +
                    "FROM users u " +
                    "WHERE uc.user_id = u.id AND uc.user_institution_id IS NULL"
            );
            jdbcTemplate.execute(
                    "UPDATE usage_charges " +
                    "SET charge_date = DATE(created_at AT TIME ZONE 'Asia/Kolkata'), " +
                    "    charge_period = TO_CHAR(created_at AT TIME ZONE 'Asia/Kolkata', 'YYYY-MM') " +
                    "WHERE created_at IS NOT NULL AND (charge_date IS NULL OR charge_period IS NULL)"
            );
        } catch (Exception ex) {
            log.warn("Skipped usage_charges finance backfill: {}", ex.getMessage());
        }

        try {
            jdbcTemplate.execute(
                    "UPDATE department_budgets db " +
                    "SET institution_id = d.institution_id " +
                    "FROM departments d " +
                    "WHERE db.department_id = d.id AND db.institution_id IS NULL"
            );
            jdbcTemplate.execute(
                    "UPDATE department_budgets SET currency = 'INR' WHERE currency IS NULL"
            );
        } catch (Exception ex) {
            log.warn("Skipped department_budgets finance backfill: {}", ex.getMessage());
        }

        try {
            jdbcTemplate.execute(
                    "UPDATE invoices SET tax_rate = 0.00 WHERE tax_rate IS NULL"
            );
            jdbcTemplate.execute(
                    "UPDATE invoices SET currency = 'INR' WHERE currency IS NULL"
            );
            jdbcTemplate.execute(
                    "UPDATE invoices SET version = 0 WHERE version IS NULL"
            );
        } catch (Exception ex) {
            log.warn("Skipped invoices finance backfill: {}", ex.getMessage());
        }
    }
}
