package com.personal.springlessons.config;

import javax.sql.DataSource;

import com.personal.springlessons.util.Constants;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.PlatformTransactionManager;

import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;

/**
 * Scheduled tasks run on every instance of the application: ShedLock lets only one instance run a
 * task annotated with {@code @SchedulerLock}, the others skip it.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@EnableSchedulerLock(defaultLockAtMostFor = Constants.SCHEDULER_DEFAULT_LOCK_AT_MOST_FOR)
public class SchedulerConfig {

  /**
   * Keeps the locks in the table created by Flyway. The time of the database, not of the instances,
   * decides when a lock expires; the lock operations run in their own transaction of the JPA
   * transaction manager.
   */
  @Bean
  JdbcTemplateLockProvider lockProvider(DataSource dataSource,
      PlatformTransactionManager transactionManager) {
    return new JdbcTemplateLockProvider(JdbcTemplateLockProvider.Configuration.builder()
        .withJdbcTemplate(new JdbcTemplate(dataSource)).withTableName(Constants.DB_TABLE_SHEDLOCK)
        .withTransactionManager(transactionManager).usingDbTime().build());
  }
}
