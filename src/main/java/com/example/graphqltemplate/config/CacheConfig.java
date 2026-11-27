package com.example.graphqltemplate.config;
import java.time.Duration;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.*;
import org.springframework.boot.autoconfigure.cache.RedisCacheManagerBuilderCustomizer;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
@Configuration @EnableCaching
public class CacheConfig {
 @Bean RedisCacheManagerBuilderCustomizer inventarioCache() {
  // DTO Serializable; serializacion JDK predeterminada, Redis solo en red interna confiable.
  return builder -> builder.enableStatistics().withCacheConfiguration("inventario",RedisCacheConfiguration.defaultCacheConfig()
    .entryTtl(Duration.ofMinutes(5)).disableCachingNullValues());
 }
}
