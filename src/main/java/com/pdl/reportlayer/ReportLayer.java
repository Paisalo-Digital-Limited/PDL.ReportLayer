package com.pdl.reportlayer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import java.util.TimeZone;

@SpringBootApplication
@EnableTransactionManagement
@EnableCaching
@EnableAsync
@EnableScheduling
@EnableAspectJAutoProxy
@ConfigurationPropertiesScan
@EntityScan(basePackages = {"com.pdl.reportlayer.model", "com.pdl.reportlayer.Entity"})
@EnableJpaRepositories(basePackages = "com.pdl.reportlayer.repository")
public class ReportLayer {

    public static void main(String[] args) {
        // Windows JVMs often default to deprecated "Asia/Calcutta"; PostgreSQL rejects it on connect.
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
        SpringApplication.run(ReportLayer.class, args);
    }
}
