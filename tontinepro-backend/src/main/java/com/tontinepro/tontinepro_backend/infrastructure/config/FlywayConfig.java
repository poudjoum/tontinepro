package com.tontinepro.tontinepro_backend.infrastructure.config;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;
import java.util.Arrays;
import java.util.stream.Stream;

@Configuration
@RequiredArgsConstructor
@Slf4j
public class FlywayConfig {

    private final DataSource dataSource;

    @Value("${spring.flyway.locations:classpath:db/migration}")
    private String locations;

    @Value("${spring.flyway.baseline-on-migrate:false}")
    private boolean baselineOnMigrate;

    @Value("${spring.flyway.validate-on-migrate:true}")
    private boolean validateOnMigrate;

    /**
     * Les migrations doivent passer avant Hibernate : sinon l'EntityManagerFactory peut
     * démarrer d'abord et travailler sur un schéma pas encore migré (ou, avec ddl-auto
     * create, créer les tables elle-même — Flyway refuse alors un schéma non vide).
     * Rend « entityManagerFactory » dépendant de ce bean, comme le fait Spring Boot
     * pour sa propre intégration Flyway.
     */
    @Bean
    static BeanFactoryPostProcessor entityManagerFactoryApresFlyway() {
        return beanFactory -> {
            if (!beanFactory.containsBeanDefinition("entityManagerFactory")) return;
            BeanDefinition emf = beanFactory.getBeanDefinition("entityManagerFactory");
            String[] deps = emf.getDependsOn() == null ? new String[0] : emf.getDependsOn();
            if (Arrays.asList(deps).contains("flywayConfig")) return;
            emf.setDependsOn(Stream.concat(Arrays.stream(deps), Stream.of("flywayConfig")).toArray(String[]::new));
        };
    }

    @PostConstruct
    public void migrate() {
        log.info("Flyway : démarrage des migrations depuis {}", locations);
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations(locations)
                .baselineOnMigrate(baselineOnMigrate)
                .validateOnMigrate(validateOnMigrate)
                .load();

        var result = flyway.migrate();
        log.info("Flyway : {} migration(s) appliquée(s), schéma version {}",
                result.migrationsExecuted, result.targetSchemaVersion);
    }
}
