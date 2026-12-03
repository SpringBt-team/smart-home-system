package server.cache;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.cache.transaction.TransactionAwareCacheManagerProxy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

@Configuration(proxyBeanMethods = false)
@EnableCaching
public class CacheConfiguration {

    public static final int MAX_ENTRIES = 100;
    public static final int TTL_MINUTES = 1;

    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager(
                CacheNames.DEVICE_SUMMARIES,
                CacheNames.DEVICE_DETAILS,
                CacheNames.DEVICE_LIST,
                CacheNames.USER_DEVICES,
                CacheNames.DEVICE_COMMANDS,
                CacheNames.DEVICE_JOURNALS);
        manager.setCaffeine(Caffeine.newBuilder()
                .maximumSize(MAX_ENTRIES)
                .expireAfterWrite(TTL_MINUTES, TimeUnit.MINUTES)
                .recordStats());
        return new TransactionAwareCacheManagerProxy(manager);
    }
}
