package com.LesMiserables.OneDrop.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Hibernate's "update" mode adds tables and columns but never loosens old constraints. These two would
 * stop a database created by an earlier version from storing staff accounts and hospital requests.
 */
@Component
@Order(1)
public class SchemaUpdate implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(SchemaUpdate.class);

    private final JdbcTemplate jdbc;

    public SchemaUpdate(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        run("ALTER TABLE users DROP CONSTRAINT IF EXISTS users_role_check");
        run("ALTER TABLE requests ALTER COLUMN recipient_id DROP NOT NULL");
    }

    private void run(String sql) {
        try {
            jdbc.execute(sql);
        } catch (RuntimeException e) {
            log.warn("Schema update skipped: {}", sql, e);
        }
    }
}
