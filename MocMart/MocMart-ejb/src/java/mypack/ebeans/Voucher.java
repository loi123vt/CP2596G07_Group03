package mypack.ebeans;

import jakarta.persistence.*;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;

@Entity
@Table(name = "Voucher")
public class Voucher implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "VoucherID")
    private Integer voucherId;

    @Column(name = "Code", nullable = false, unique = true, length = 30)
    private String code;

    @Column(name = "Description", length = 200)
    private String description;

    @Column(name = "DiscountType", nullable = false, length = 10)
    private String discountType; // PERCENT, AMOUNT

    @Column(name = "DiscountValue", nullable = false, precision = 12, scale = 0)
    private BigDecimal discountValue;

    @Column(name = "MinOrderAmount", nullable = false, precision = 12, scale = 0)
    private BigDecimal minOrderAmount = BigDecimal.ZERO;

    @Column(name = "MaxDiscountAmount", precision = 12, scale = 0)
    private BigDecimal maxDiscountAmount;

    @Column(name = "StartDate", nullable = false)
    @Temporal(TemporalType.DATE)
    private Date startDate;

    @Column(name = "EndDate", nullable = false)
    @Temporal(TemporalType.DATE)
    private Date endDate;

    @Column(name = "UsageLimit")
    private Integer usageLimit;

    @Column(name = "UsagePerCustomer")
    private Integer usagePerCustomer;

    @Column(name = "UsedCount", nullable = false)
    private Integer usedCount = 0;

    @Column(name = "IsActive", nullable = false)
    private Boolean active = true;

    public Voucher() {}

    public String getLifecycleStatus() {
        if (!Boolean.TRUE.equals(active)) return "DISABLED";
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        if (startDate != null) {
            LocalDate s = new java.sql.Date(startDate.getTime()).toLocalDate();
            if (today.isBefore(s)) return "UPCOMING";
        }
        if (endDate != null) {
            LocalDate e = new java.sql.Date(endDate.getTime()).toLocalDate();
            if (today.isAfter(e)) return "EXPIRED";
        }
        if (usageLimit != null && usedCount != null && usedCount >= usageLimit) return "EXPIRED";
        return "ACTIVE";
    }

    public Integer getVoucherId() { return voucherId; }
    public void setVoucherId(Integer voucherId) { this.voucherId = voucherId; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getDiscountType() { return discountType; }
    public void setDiscountType(String discountType) { this.discountType = discountType; }
    public BigDecimal getDiscountValue() { return discountValue; }
    public void setDiscountValue(BigDecimal discountValue) { this.discountValue = discountValue; }
    public BigDecimal getMinOrderAmount() { return minOrderAmount; }
    public void setMinOrderAmount(BigDecimal minOrderAmount) { this.minOrderAmount = minOrderAmount; }
    public BigDecimal getMaxDiscountAmount() { return maxDiscountAmount; }
    public void setMaxDiscountAmount(BigDecimal maxDiscountAmount) { this.maxDiscountAmount = maxDiscountAmount; }
    public Date getStartDate() { return startDate; }
    public void setStartDate(Date startDate) { this.startDate = startDate; }
    public Date getEndDate() { return endDate; }
    public void setEndDate(Date endDate) { this.endDate = endDate; }
    public Integer getUsageLimit() { return usageLimit; }
    public void setUsageLimit(Integer usageLimit) { this.usageLimit = usageLimit; }
    public Integer getUsagePerCustomer() { return usagePerCustomer; }
    public void setUsagePerCustomer(Integer usagePerCustomer) { this.usagePerCustomer = usagePerCustomer; }
    public Integer getUsedCount() { return usedCount; }
    public void setUsedCount(Integer usedCount) { this.usedCount = usedCount; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
}
