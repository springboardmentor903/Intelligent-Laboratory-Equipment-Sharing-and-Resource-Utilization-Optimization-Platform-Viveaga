package com.labresource.platform.service;

import com.labresource.platform.repository.InvoiceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
public class InvoiceNumberService {

    private final InvoiceRepository invoiceRepository;
    private final ZoneId platformTimeZone;

    public InvoiceNumberService(
            InvoiceRepository invoiceRepository,
            ZoneId platformTimeZone) {
        this.invoiceRepository = invoiceRepository;
        this.platformTimeZone = platformTimeZone;
    }

    @Transactional(readOnly = true)
    public synchronized String generateNextInvoiceNumber() {
        int year = LocalDate.now(platformTimeZone).getYear();
        String prefix = "INV-" + year + "-";

        List<String> existingNumbers = invoiceRepository.findInvoiceNumbersByPrefix(prefix + "%");
        int maxSeq = 0;

        for (String number : existingNumbers) {
            if (number != null && number.startsWith(prefix)) {
                String suffix = number.substring(prefix.length());
                if (suffix.matches("\\d+")) {
                    try {
                        int seq = Integer.parseInt(suffix);
                        if (seq > maxSeq) {
                            maxSeq = seq;
                        }
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }

        return String.format("%s%06d", prefix, maxSeq + 1);
    }
}
