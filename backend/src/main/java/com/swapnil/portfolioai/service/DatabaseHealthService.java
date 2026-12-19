package com.swapnil.portfolioai.service;

import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class DatabaseHealthService {

    public enum VectorStatus { ENABLED, DISABLED, UNKNOWN }

    private final JdbcTemplate jdbcTemplate;

    public DatabaseHealthService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public VectorStatus checkVector() {
        try {
            Boolean enabled = jdbcTemplate.queryForObject(
                    "SELECT EXISTS (SELECT 1 FROM pg_catalog.pg_extension WHERE extname = 'vector')",
                    Boolean.class);
            return Boolean.TRUE.equals(enabled) ? VectorStatus.ENABLED : VectorStatus.DISABLED;
        } catch (DataAccessException ex) {
            return VectorStatus.UNKNOWN;
        }
    }
}
