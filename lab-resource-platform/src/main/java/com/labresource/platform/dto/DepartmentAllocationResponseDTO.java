package com.labresource.platform.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class DepartmentAllocationResponseDTO {

    private List<DepartmentAllocationDTO> departments = new ArrayList<>();
    private DepartmentAllocationDTO unallocatedCharges;
    private BigDecimal totalAllocatedCost = BigDecimal.ZERO;
    private BigDecimal totalInternalCost = BigDecimal.ZERO;
    private BigDecimal totalExternalCost = BigDecimal.ZERO;
    private BigDecimal totalUnallocatedCost = BigDecimal.ZERO;
    private BigDecimal grandTotalCost = BigDecimal.ZERO;
    private long totalCharges;
    private BigDecimal totalUsageHours = BigDecimal.ZERO;
    private String currency = "INR";
    private int page;
    private int size;
    private long totalElements;
    private int totalPages;

    public List<DepartmentAllocationDTO> getDepartments() { return departments; }
    public void setDepartments(List<DepartmentAllocationDTO> departments) { this.departments = departments; }

    public DepartmentAllocationDTO getUnallocatedCharges() { return unallocatedCharges; }
    public void setUnallocatedCharges(DepartmentAllocationDTO unallocatedCharges) { this.unallocatedCharges = unallocatedCharges; }

    public BigDecimal getTotalAllocatedCost() { return totalAllocatedCost; }
    public void setTotalAllocatedCost(BigDecimal totalAllocatedCost) { this.totalAllocatedCost = totalAllocatedCost; }

    public BigDecimal getTotalInternalCost() { return totalInternalCost; }
    public void setTotalInternalCost(BigDecimal totalInternalCost) { this.totalInternalCost = totalInternalCost; }

    public BigDecimal getTotalExternalCost() { return totalExternalCost; }
    public void setTotalExternalCost(BigDecimal totalExternalCost) { this.totalExternalCost = totalExternalCost; }

    public BigDecimal getTotalUnallocatedCost() { return totalUnallocatedCost; }
    public void setTotalUnallocatedCost(BigDecimal totalUnallocatedCost) { this.totalUnallocatedCost = totalUnallocatedCost; }

    public BigDecimal getGrandTotalCost() { return grandTotalCost; }
    public void setGrandTotalCost(BigDecimal grandTotalCost) { this.grandTotalCost = grandTotalCost; }

    public long getTotalCharges() { return totalCharges; }
    public void setTotalCharges(long totalCharges) { this.totalCharges = totalCharges; }

    public BigDecimal getTotalUsageHours() { return totalUsageHours; }
    public void setTotalUsageHours(BigDecimal totalUsageHours) { this.totalUsageHours = totalUsageHours; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public int getPage() { return page; }
    public void setPage(int page) { this.page = page; }

    public int getSize() { return size; }
    public void setSize(int size) { this.size = size; }

    public long getTotalElements() { return totalElements; }
    public void setTotalElements(long totalElements) { this.totalElements = totalElements; }

    public int getTotalPages() { return totalPages; }
    public void setTotalPages(int totalPages) { this.totalPages = totalPages; }
}
