package mypack.ebeans;

import jakarta.persistence.*;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

@Entity
@Table(name = "Salary", uniqueConstraints = @UniqueConstraint(columnNames = {"UserID", "PayYear", "PayMonth"}))
public class Salary implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "SalaryID")
    private Integer salaryId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "UserID", referencedColumnName = "UserID")
    private User user;

    @ManyToOne
    @JoinColumn(name = "ApprovedBy", referencedColumnName = "UserID")
    private User approvedBy;

    @Column(name = "PayYear", nullable = false)
    private Short payYear;

    @Column(name = "PayMonth", nullable = false)
    private Short payMonth;

    @Column(name = "TotalHours", nullable = false, precision = 6, scale = 2)
    private BigDecimal totalHours = BigDecimal.ZERO;

    @Column(name = "OvertimeCount", nullable = false)
    private Integer overtimeCount = 0;

    @Column(name = "HourlyRate", nullable = false, precision = 12, scale = 0)
    private BigDecimal hourlyRate = BigDecimal.ZERO;

    @Column(name = "Bonus", nullable = false, precision = 12, scale = 0)
    private BigDecimal bonus = BigDecimal.ZERO;

    @Column(name = "Deduction", nullable = false, precision = 12, scale = 0)
    private BigDecimal deduction = BigDecimal.ZERO;

    @Column(name = "BaseAmount", nullable = false, precision = 14, scale = 0)
    private BigDecimal baseAmount = BigDecimal.ZERO;

    @Column(name = "NetAmount", nullable = false, precision = 14, scale = 0)
    private BigDecimal netAmount = BigDecimal.ZERO;

    @Column(name = "Note", length = 200)
    private String note;

    @Column(name = "Status", nullable = false, length = 10)
    private String status = "DRAFT"; // DRAFT, APPROVED, PAID

    @Column(name = "CreatedAt", nullable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @Column(name = "ApprovedAt")
    @Temporal(TemporalType.TIMESTAMP)
    private Date approvedAt;

    @Column(name = "PaidAt")
    @Temporal(TemporalType.TIMESTAMP)
    private Date paidAt;

    @Column(name = "PaymentMethod", length = 20)
    private String paymentMethod;

    public Salary() {}
    public Integer getSalaryId() { return salaryId; }
    public void setSalaryId(Integer salaryId) { this.salaryId = salaryId; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public User getApprovedBy() { return approvedBy; }
    public void setApprovedBy(User approvedBy) { this.approvedBy = approvedBy; }
    public Short getPayYear() { return payYear; }
    public void setPayYear(Short payYear) { this.payYear = payYear; }
    public Short getPayMonth() { return payMonth; }
    public void setPayMonth(Short payMonth) { this.payMonth = payMonth; }
    public BigDecimal getTotalHours() { return totalHours; }
    public void setTotalHours(BigDecimal totalHours) { this.totalHours = totalHours; }
    public Integer getOvertimeCount() { return overtimeCount; }
    public void setOvertimeCount(Integer overtimeCount) { this.overtimeCount = overtimeCount; }
    public BigDecimal getHourlyRate() { return hourlyRate; }
    public void setHourlyRate(BigDecimal hourlyRate) { this.hourlyRate = hourlyRate; }
    public BigDecimal getBonus() { return bonus; }
    public void setBonus(BigDecimal bonus) { this.bonus = bonus; }
    public BigDecimal getDeduction() { return deduction; }
    public void setDeduction(BigDecimal deduction) { this.deduction = deduction; }
    public BigDecimal getBaseAmount() { return baseAmount; }
    public void setBaseAmount(BigDecimal baseAmount) { this.baseAmount = baseAmount; }
    public BigDecimal getNetAmount() { return netAmount; }
    public void setNetAmount(BigDecimal netAmount) { this.netAmount = netAmount; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }
    public Date getApprovedAt() { return approvedAt; }
    public void setApprovedAt(Date approvedAt) { this.approvedAt = approvedAt; }
    public Date getPaidAt() { return paidAt; }
    public void setPaidAt(Date paidAt) { this.paidAt = paidAt; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
}
