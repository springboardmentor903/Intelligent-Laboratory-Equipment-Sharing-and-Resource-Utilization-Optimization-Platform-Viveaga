package com.labresource.platform.controller;

import com.labresource.platform.dto.*;
import com.labresource.platform.entity.InvoiceStatus;
import com.labresource.platform.entity.InvoiceType;
import com.labresource.platform.entity.User;
import com.labresource.platform.repository.UserRepository;
import com.labresource.platform.service.InvoiceService;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/api/invoices")
public class InvoiceController {

    private final InvoiceService invoiceService;
    private final UserRepository userRepository;

    public InvoiceController(
            InvoiceService invoiceService,
            UserRepository userRepository) {
        this.invoiceService = invoiceService;
        this.userRepository = userRepository;
    }

    @PostMapping("/generate")
    public ResponseEntity<InvoiceDTO> generateInvoice(
            @RequestBody InvoiceRequestDTO request,
            Authentication authentication) {
        User currentUser = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(invoiceService.generateInvoice(currentUser, request));
    }

    @GetMapping("/preview")
    public ResponseEntity<InvoicePreviewDTO> previewInvoice(
            @RequestParam String invoiceType,
            @RequestParam(required = false) Long receiverInstitutionId,
            @RequestParam(required = false) Long departmentId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodStart,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodEnd,
            @RequestParam(required = false) BigDecimal taxRate,
            Authentication authentication) {

        User currentUser = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(invoiceService.previewInvoice(
                currentUser, invoiceType, receiverInstitutionId, departmentId,
                periodStart, periodEnd, taxRate
        ));
    }

    @GetMapping
    public ResponseEntity<Page<InvoiceDTO>> getAllInvoices(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String invoiceType,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            Authentication authentication) {

        User currentUser = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(invoiceService.getAllInvoices(
                currentUser,
                parseStatus(status),
                parseType(invoiceType),
                departmentId,
                search,
                page,
                size,
                sortBy,
                sortDir
        ));
    }

    @GetMapping("/issued")
    public ResponseEntity<Page<InvoiceDTO>> getIssuedInvoices(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String invoiceType,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            Authentication authentication) {

        User currentUser = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(invoiceService.getIssuedInvoices(
                currentUser,
                parseStatus(status),
                parseType(invoiceType),
                search,
                page,
                size,
                sortBy,
                sortDir
        ));
    }

    @GetMapping("/received")
    public ResponseEntity<Page<InvoiceDTO>> getReceivedInvoices(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            Authentication authentication) {

        User currentUser = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(invoiceService.getReceivedInvoices(
                currentUser,
                parseStatus(status),
                search,
                page,
                size,
                sortBy,
                sortDir
        ));
    }

    @GetMapping("/drafts")
    public ResponseEntity<Page<InvoiceDTO>> getDraftInvoices(
            @RequestParam(required = false) String invoiceType,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            Authentication authentication) {

        User currentUser = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(invoiceService.getDraftInvoices(
                currentUser,
                parseType(invoiceType),
                search,
                page,
                size,
                sortBy,
                sortDir
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<InvoiceDTO> getInvoiceById(
            @PathVariable Long id,
            Authentication authentication) {
        User currentUser = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(invoiceService.getInvoiceById(currentUser, id));
    }

    @GetMapping("/{id}/charges")
    public ResponseEntity<Page<InvoiceChargeDTO>> getInvoiceCharges(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {

        User currentUser = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(invoiceService.getInvoiceCharges(currentUser, id, page, size));
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<List<InvoiceDTO>> getInvoicesByStatus(
            @PathVariable InvoiceStatus status,
            Authentication authentication) {
        User currentUser = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(invoiceService.getInvoicesByStatus(currentUser, status));
    }

    @GetMapping("/issuer/{institutionId}")
    public ResponseEntity<List<InvoiceDTO>> getInvoicesByIssuer(
            @PathVariable Long institutionId,
            Authentication authentication) {
        User currentUser = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(invoiceService.getInvoicesByIssuer(currentUser, institutionId));
    }

    @GetMapping("/receiver/{institutionId}")
    public ResponseEntity<List<InvoiceDTO>> getInvoicesByReceiver(
            @PathVariable Long institutionId,
            Authentication authentication) {
        User currentUser = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(invoiceService.getInvoicesByReceiver(currentUser, institutionId));
    }

    @GetMapping("/department/{departmentId}")
    public ResponseEntity<List<InvoiceDTO>> getInvoicesByDepartment(
            @PathVariable Long departmentId,
            Authentication authentication) {
        User currentUser = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(invoiceService.getInvoicesByDepartment(currentUser, departmentId));
    }

    @GetMapping("/type/{type}")
    public ResponseEntity<List<InvoiceDTO>> getInvoicesByType(
            @PathVariable InvoiceType type,
            Authentication authentication) {
        User currentUser = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(invoiceService.getInvoicesByType(currentUser, type));
    }

    @PutMapping("/{id}/issue")
    public ResponseEntity<InvoiceDTO> issueInvoice(
            @PathVariable Long id,
            Authentication authentication) {
        User currentUser = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(invoiceService.issueInvoice(currentUser, id));
    }

    @PutMapping("/{id}/pay")
    public ResponseEntity<InvoiceDTO> markInvoicePaid(
            @PathVariable Long id,
            Authentication authentication) {
        User currentUser = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(invoiceService.markInvoicePaid(currentUser, id));
    }

    @PutMapping("/{id}/cancel")
    public ResponseEntity<InvoiceDTO> cancelInvoice(
            @PathVariable Long id,
            Authentication authentication) {
        User currentUser = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(invoiceService.cancelInvoice(currentUser, id));
    }

    @GetMapping("/summary")
    public ResponseEntity<FinancialSummaryDTO> getFinancialSummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            Authentication authentication) {

        User currentUser = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(invoiceService.getFinancialSummary(currentUser, fromDate, toDate));
    }

    private User getAuthenticatedUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User is not authenticated");
        }
        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Authenticated user not found"));
    }

    private InvoiceStatus parseStatus(String raw) {
        if (raw == null || raw.isBlank() || "ALL".equalsIgnoreCase(raw)) {
            return null;
        }
        try {
            return InvoiceStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid invoice status: " + raw);
        }
    }

    private InvoiceType parseType(String raw) {
        if (raw == null || raw.isBlank() || "ALL".equalsIgnoreCase(raw)) {
            return null;
        }
        try {
            return InvoiceType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid invoice type: " + raw);
        }
    }
}
