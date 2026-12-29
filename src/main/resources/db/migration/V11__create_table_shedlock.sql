-- Lock table of ShedLock 7.13.0 for PostgreSQL, from the JdbcTemplate section of the official README:
-- https://github.com/lukas-krecan/ShedLock/blob/shedlock-parent-7.13.0/README.md#jdbctemplate
-- Same columns, types and primary key; the table is in spring_app because Flyway runs with the flyway schema.
CREATE TABLE spring_app.shedlock (
  name VARCHAR(64) NOT NULL,
  lock_until TIMESTAMP NOT NULL,
  locked_at TIMESTAMP NOT NULL,
  locked_by VARCHAR(255) NOT NULL,
  PRIMARY KEY (name)
);
