package com.labresource.platform.service;

import com.labresource.platform.config.DashboardProperties;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

@Service
public class DashboardCacheService {

    private final DashboardProperties dashboardProperties;
    private final ConcurrentHashMap<String, CacheEntry> cache = new ConcurrentHashMap<>();
    private Clock clock = Clock.systemUTC();

    public DashboardCacheService(DashboardProperties dashboardProperties) {
        this.dashboardProperties = dashboardProperties;
    }

    public <T> T getOrCompute(String key, Supplier<T> loader) {
        Instant now = Instant.now(clock);
        long ttlSeconds = Math.max(dashboardProperties.getCacheTtlSeconds(), 0L);
        if (ttlSeconds == 0L) {
            return loader.get();
        }

        CacheEntry existing = cache.get(key);
        if (existing != null && existing.expiresAt().isAfter(now)) {
            @SuppressWarnings("unchecked")
            T value = (T) existing.value();
            return value;
        }

        T computed = loader.get();
        cache.put(key, new CacheEntry(computed, now.plusSeconds(ttlSeconds)));
        return computed;
    }

    public void invalidateByPrefix(String prefix) {
        if (prefix == null) {
            return;
        }
        cache.keySet().removeIf(k -> k.startsWith(prefix));
    }

    public void invalidateInstitution(Long institutionId) {
        if (institutionId == null) {
            return;
        }
        invalidateByPrefix("manager:" + institutionId + ":");
        invalidateByPrefix("institution:" + institutionId + ":");
        invalidateByPrefix("procurement:" + institutionId + ":");
        invalidateByPrefix("lifecycle:" + institutionId + ":");
        invalidateByPrefix("system:" + institutionId + ":");
    }

    public void clear() {
        cache.clear();
    }

    public boolean containsValidKey(String key) {
        CacheEntry entry = cache.get(key);
        return entry != null && entry.expiresAt().isAfter(Instant.now(clock));
    }

    public void setClock(Clock clock) {
        this.clock = clock != null ? clock : Clock.systemUTC();
    }

    public void resetClock() {
        this.clock = Clock.systemUTC();
    }

    private record CacheEntry(Object value, Instant expiresAt) {
    }
}
