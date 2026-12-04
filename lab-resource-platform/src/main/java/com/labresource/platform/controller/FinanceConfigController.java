package com.labresource.platform.controller;

import com.labresource.platform.config.FinanceProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/finance")
public class FinanceConfigController {

    private final FinanceProperties financeProperties;
    private final ZoneId platformTimeZone;

    public FinanceConfigController(FinanceProperties financeProperties, ZoneId platformTimeZone) {
        this.financeProperties = financeProperties;
        this.platformTimeZone = platformTimeZone;
    }

    @GetMapping("/config")
    public Map<String, Object> getFinanceConfig() {
        LocalDate today = LocalDate.now(platformTimeZone);
        int currentFy = financeProperties.resolveCurrentFiscalYear(today);

        List<Map<String, Object>> fiscalYears = List.of(currentFy - 1, currentFy, currentFy + 1, currentFy + 2)
                .stream()
                .map(fy -> {
                    FinanceProperties.FiscalYearRange range =
                            financeProperties.resolveFiscalYearRange(fy, platformTimeZone);
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("fiscalYear", fy);
                    item.put("label", range.label());
                    item.put("startDate", range.startDate());
                    item.put("endDate", range.endDate());
                    return item;
                })
                .toList();

        Map<String, Object> config = new LinkedHashMap<>();
        config.put("currency", financeProperties.getCurrency());
        config.put("fiscalYearStartMonth", financeProperties.getFiscalYearStartMonth());
        config.put("defaultTaxRate", financeProperties.getDefaultTaxRate() == null
                ? BigDecimal.ZERO : financeProperties.getDefaultTaxRate());
        config.put("defaultDueDays", financeProperties.getDefaultDueDays());
        config.put("currentFiscalYear", currentFy);
        config.put("fiscalYears", fiscalYears);
        return config;
    }
}
