package com.pdl.reportlayer.config;

import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;


@Configuration
@EnableCaching
public class CacheConfig {

    @Bean
    public CacheManager cacheManager() {
        // This explicitly names and creates the cache your Service is looking for
        return new ConcurrentMapCacheManager(
                "accessToken",
                "users",
                "permissions",
                "tokens",
                "entity",
                "entities",
                "entities_active",
                "jwks",
                "kong_validation"
        );
    }
}