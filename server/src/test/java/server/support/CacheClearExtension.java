package server.support;

import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.test.context.junit.jupiter.SpringExtension;

public class CacheClearExtension implements BeforeEachCallback, AfterEachCallback {

    @Override
    public void beforeEach(ExtensionContext context) {
        clearAll(context);
    }

    @Override
    public void afterEach(ExtensionContext context) {
        clearAll(context);
    }

    private static void clearAll(ExtensionContext context) {
        CacheManager manager = SpringExtension.getApplicationContext(context).getBean(CacheManager.class);
        for (String name : manager.getCacheNames()) {
            Cache cache = manager.getCache(name);
            if (cache != null) {
                cache.clear();
            }
        }
    }
}
