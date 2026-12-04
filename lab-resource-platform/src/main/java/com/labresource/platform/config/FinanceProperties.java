package com.labresource.platform.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.TextStyle;
import java.util.Locale;

@Component
@ConfigurationProperties(prefix = "app.finance")
public class FinanceProperties {

    private String currency = "INR";
    private int fiscalYearStartMonth = 1;
    private BigDecimal defaultTaxRate = BigDecimal.ZERO;
    private int defaultDueDays = 30;

    public String getCurrency() {
        return currency == null || currency.isBlank() ? "INR" : currency.trim().toUpperCase(Locale.ROOT);
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public int getFiscalYearStartMonth() {
        return (fiscalYearStartMonth >= 1 && fiscalYearStartMonth <= 12) ? fiscalYearStartMonth : 1;
    }

    public void setFiscalYearStartMonth(int fiscalYearStartMonth) {
        this.fiscalYearStartMonth = fiscalYearStartMonth;
    }

    public BigDecimal getDefaultTaxRate() {
        return defaultTaxRate == null ? BigDecimal.ZERO : defaultTaxRate;
    }

    public void setDefaultTaxRate(BigDecimal defaultTaxRate) {
        this.defaultTaxRate = defaultTaxRate;
    }

    public int getDefaultDueDays() {
        return defaultDueDays > 0 ? defaultDueDays : 30;
    }

    public void setDefaultDueDays(int defaultDueDays) {
        this.defaultDueDays = defaultDueDays;
    }

    public int resolveCurrentFiscalYear(LocalDate today) {
        int startMonth = getFiscalYearStartMonth();
        if (startMonth == 1 || today.getMonthValue() >= startMonth) {
            return today.getYear();
        }
        return today.getYear() - 1;
    }

    public FiscalYearRange resolveFiscalYearRange(int fiscalYear, ZoneId zoneId) {
        int startMonth = getFiscalYearStartMonth();
        LocalDate startDate = LocalDate.of(fiscalYear, startMonth, 1);
        LocalDate endDate = startDate.plusYears(1).minusDays(1);
        LocalDateTime utcStart = startDate.atStartOfDay(zoneId)
                .withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();
        LocalDateTime utcEndExclusive = endDate.plusDays(1).atStartOfDay(zoneId)
                .withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();

        String startLabel = Month.of(startMonth).getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + startDate.getYear();
        String endLabel = endDate.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + endDate.getYear();
        String fyPrefix = startMonth == 1
                ? "FY " + fiscalYear
                : String.format("FY %d-%02d", fiscalYear, (fiscalYear + 1) % 100);
        String label = fyPrefix + " (" + startLabel + " - " + endLabel + ")";

        return new FiscalYearRange(fiscalYear, startDate, endDate, utcStart, utcEndExclusive, label);
    }

    public record FiscalYearRange(
            int fiscalYear,
            LocalDate startDate,
            LocalDate endDate,
            LocalDateTime utcStart,
            LocalDateTime utcEndExclusive,
            String label
    ) {
    }
}
