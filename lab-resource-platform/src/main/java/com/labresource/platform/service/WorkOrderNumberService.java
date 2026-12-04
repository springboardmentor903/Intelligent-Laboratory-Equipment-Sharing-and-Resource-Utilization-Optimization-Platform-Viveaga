package com.labresource.platform.service;

import com.labresource.platform.repository.WorkOrderRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
public class WorkOrderNumberService {

    private final WorkOrderRepository workOrderRepository;
    private final ZoneId platformTimeZone;

    public WorkOrderNumberService(
            WorkOrderRepository workOrderRepository,
            ZoneId platformTimeZone) {
        this.workOrderRepository = workOrderRepository;
        this.platformTimeZone = platformTimeZone;
    }

    /**
     * Generates a unique work order number in WO-YYYY-NNNNNN format.
     */
    public synchronized String generateWorkOrderNumber() {
        int year = LocalDate.now(platformTimeZone).getYear();
        String prefix = "WO-" + year + "-";

        List<String> existingNumbers =
                workOrderRepository.findWorkOrderNumbersByPrefix(prefix + "%");

        long nextSequence = 1L;
        for (String existing : existingNumbers) {
            if (existing != null && existing.startsWith(prefix)) {
                String suffix = existing.substring(prefix.length());
                if (suffix.matches("\\d+")) {
                    long parsed = Long.parseLong(suffix);
                    if (parsed >= nextSequence) {
                        nextSequence = parsed + 1;
                    }
                    break;
                }
            }
        }

        while (true) {
            String candidate = String.format("%s%06d", prefix, nextSequence);
            if (workOrderRepository.findByWorkOrderNumber(candidate).isEmpty()) {
                return candidate;
            }
            nextSequence++;
        }
    }
}
