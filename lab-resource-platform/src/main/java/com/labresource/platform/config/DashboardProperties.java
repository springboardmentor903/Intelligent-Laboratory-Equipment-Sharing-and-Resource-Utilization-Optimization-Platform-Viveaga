package com.labresource.platform.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;

@Configuration
@ConfigurationProperties(prefix = "app.dashboard")
public class DashboardProperties {

    private BigDecimal defaultTargetUtilization = new BigDecimal("75.00");
    private long cacheTtlSeconds = 120;
    private Procurement procurement = new Procurement();

    public static class Procurement {
        private BigDecimal highDemandBookingRateThreshold = new BigDecimal("80.00");
        private long highDemandMinWaitlistEntries = 3;
        private int highDemandWindowDays = 90;
        private BigDecimal lowUtilizationThreshold = new BigDecimal("20.00");
        private int lowUtilizationWindowDays = 90;
        private BigDecimal highMaintenanceCostPercentageThreshold = new BigDecimal("30.00");
        private int highMaintenanceWindowMonths = 12;

        public BigDecimal getHighDemandBookingRateThreshold() {
            return highDemandBookingRateThreshold;
        }

        public void setHighDemandBookingRateThreshold(BigDecimal highDemandBookingRateThreshold) {
            this.highDemandBookingRateThreshold = highDemandBookingRateThreshold;
        }

        public long getHighDemandMinWaitlistEntries() {
            return highDemandMinWaitlistEntries;
        }

        public void setHighDemandMinWaitlistEntries(long highDemandMinWaitlistEntries) {
            this.highDemandMinWaitlistEntries = highDemandMinWaitlistEntries;
        }

        public int getHighDemandWindowDays() {
            return highDemandWindowDays;
        }

        public void setHighDemandWindowDays(int highDemandWindowDays) {
            this.highDemandWindowDays = highDemandWindowDays;
        }

        public BigDecimal getLowUtilizationThreshold() {
            return lowUtilizationThreshold;
        }

        public void setLowUtilizationThreshold(BigDecimal lowUtilizationThreshold) {
            this.lowUtilizationThreshold = lowUtilizationThreshold;
        }

        public int getLowUtilizationWindowDays() {
            return lowUtilizationWindowDays;
        }

        public void setLowUtilizationWindowDays(int lowUtilizationWindowDays) {
            this.lowUtilizationWindowDays = lowUtilizationWindowDays;
        }

        public BigDecimal getHighMaintenanceCostPercentageThreshold() {
            return highMaintenanceCostPercentageThreshold;
        }

        public void setHighMaintenanceCostPercentageThreshold(BigDecimal highMaintenanceCostPercentageThreshold) {
            this.highMaintenanceCostPercentageThreshold = highMaintenanceCostPercentageThreshold;
        }

        public int getHighMaintenanceWindowMonths() {
            return highMaintenanceWindowMonths;
        }

        public void setHighMaintenanceWindowMonths(int highMaintenanceWindowMonths) {
            this.highMaintenanceWindowMonths = highMaintenanceWindowMonths;
        }
    }

    public BigDecimal getDefaultTargetUtilization() {
        return defaultTargetUtilization;
    }

    public void setDefaultTargetUtilization(BigDecimal defaultTargetUtilization) {
        this.defaultTargetUtilization = defaultTargetUtilization;
    }

    public long getCacheTtlSeconds() {
        return cacheTtlSeconds;
    }

    public void setCacheTtlSeconds(long cacheTtlSeconds) {
        this.cacheTtlSeconds = cacheTtlSeconds;
    }

    public Procurement getProcurement() {
        return procurement;
    }

    public void setProcurement(Procurement procurement) {
        this.procurement = procurement;
    }
}
