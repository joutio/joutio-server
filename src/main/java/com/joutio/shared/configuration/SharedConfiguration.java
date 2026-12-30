package com.joutio.shared.configuration;

import java.time.Clock;
import java.time.Duration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.task.SimpleAsyncTaskSchedulerBuilder;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@EnableResilientMethods
@EnableSchedulerLock(defaultLockAtMostFor = "10m")
class SharedConfiguration implements WebMvcConfigurer {

    /** Une énumération s'écrit en minuscules dans une adresse : {@code /names/fr}, {@code /auth/web}. */
    @Override
    public void addFormatters(FormatterRegistry registry) {
        ApplicationConversionService.configure(registry);
    }

    /** Postgres garde la microseconde : un instant relu reste égal à l'instant écrit. */
    @Bean
    Clock clock() {
        return Clock.tick(Clock.systemUTC(), Duration.ofMillis(1));
    }

    /** Déclaré ici, car WebSocket apporte le sien, réservé à ses battements : sans ce bean, l'horloge du duel l'occuperait. */
    @Bean
    TaskScheduler taskScheduler(SimpleAsyncTaskSchedulerBuilder builder) {
        return builder.build();
    }

    /** Une tâche marquée {@code @SchedulerLock} ne tourne que dans une instance à la fois ; l'heure est celle de la base. */
    @Bean
    LockProvider lockProvider(JdbcTemplate jdbc) {
        return new JdbcTemplateLockProvider(JdbcTemplateLockProvider.Configuration.builder().withJdbcTemplate(jdbc).usingDbTime().build());
    }
}
