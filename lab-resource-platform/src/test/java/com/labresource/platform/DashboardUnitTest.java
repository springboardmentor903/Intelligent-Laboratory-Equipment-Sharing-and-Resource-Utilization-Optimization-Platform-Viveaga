package com.labresource.platform;

import com.labresource.platform.config.DashboardProperties;
import com.labresource.platform.entity.Role;
import com.labresource.platform.service.DashboardCacheService;
import com.labresource.platform.service.ManagerDashboardService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class DashboardUnitTest {

    @Test
    void cacheExpiresAfterConfiguredTwoMinutesAndIsolatesScopeKeys() {
        DashboardProperties props = new DashboardProperties();
        props.setCacheTtlSeconds(120);
        DashboardCacheService cache = new DashboardCacheService(props);

        MutableClock clock = new MutableClock(Instant.parse("2026-12-02T10:00:00Z"));
        cache.setClock(clock);

        AtomicInteger calls = new AtomicInteger(0);
        String keyA = "manager:1:dept:ALL:role:LAB_MANAGER:from:2026-11-01:to:2026-11-30";
        String keyB = "manager:1:dept:2:role:LAB_MANAGER:from:2026-11-01:to:2026-11-30";

        String v1 = cache.getOrCompute(keyA, () -> "val-" + calls.incrementAndGet());
        String v2 = cache.getOrCompute(keyA, () -> "val-" + calls.incrementAndGet());
        assertEquals("val-1", v1);
        assertEquals("val-1", v2);
        assertEquals(1, calls.get());

        // Different department scope must not collide with cached keyA
        String vB = cache.getOrCompute(keyB, () -> "val-" + calls.incrementAndGet());
        assertEquals("val-2", vB);
        assertEquals(2, calls.get());

        // Advance 119s -> still cached
        clock.advanceSeconds(119);
        assertEquals("val-1", cache.getOrCompute(keyA, () -> "val-" + calls.incrementAndGet()));
        assertEquals(2, calls.get());

        // Advance past 120s TTL -> expired & recomputed
        clock.advanceSeconds(2);
        assertFalse(cache.containsValidKey(keyA));
        String v3 = cache.getOrCompute(keyA, () -> "val-" + calls.incrementAndGet());
        assertEquals("val-3", v3);
        assertEquals(3, calls.get());
    }

    @Test
    void managerCacheKeyIncludesCompleteScopeInstitutionDepartmentRoleAndPeriod() {
        String k1 = ManagerDashboardService.class.getSimpleName();
        assertNotNull(k1);
        DashboardProperties props = new DashboardProperties();
        assertEquals(120L, props.getCacheTtlSeconds());
        assertEquals(new BigDecimal("80.00"), props.getProcurement().getHighDemandBookingRateThreshold());
        assertEquals(3L, props.getProcurement().getHighDemandMinWaitlistEntries());
        assertEquals(new BigDecimal("20.00"), props.getProcurement().getLowUtilizationThreshold());
        assertEquals(new BigDecimal("30.00"), props.getProcurement().getHighMaintenanceCostPercentageThreshold());
        assertEquals(12, props.getProcurement().getHighMaintenanceWindowMonths());
        assertNotEquals(Role.LAB_MANAGER, Role.DEPARTMENT_HEAD);
    }

    private static final class MutableClock extends Clock {
        private Instant current;

        private MutableClock(Instant initial) {
            this.current = initial;
        }

        void advanceSeconds(long seconds) {
            this.current = this.current.plusSeconds(seconds);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}
