package mypack.ebeans;

import jakarta.persistence.*;
import java.io.Serializable;
import java.util.Date;

@Entity
@Table(name = "ShiftRegistration", uniqueConstraints = @UniqueConstraint(columnNames = {"UserID", "WorkDate"}))
public class ShiftRegistration implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "RegistrationID")
    private Integer registrationId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "UserID", referencedColumnName = "UserID")
    private User user;

    @ManyToOne(optional = false)
    @JoinColumn(name = "ShiftID", referencedColumnName = "ShiftID")
    private Shift shift;

    @ManyToOne
    @JoinColumn(name = "ReviewedBy", referencedColumnName = "UserID")
    private User reviewedBy;

    @Column(name = "WorkDate", nullable = false)
    @Temporal(TemporalType.DATE)
    private Date workDate;

    @Column(name = "Status", nullable = false, length = 10)
    private String status = "APPROVED"; // PENDING, APPROVED, REJECTED

    @Column(name = "RegisteredAt", nullable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private Date registeredAt = new Date();

    @Column(name = "ReviewedAt")
    @Temporal(TemporalType.TIMESTAMP)
    private Date reviewedAt;

    @Column(name = "RejectReason", length = 200)
    private String rejectReason;

    public ShiftRegistration() {}
    public Integer getRegistrationId() { return registrationId; }
    public void setRegistrationId(Integer registrationId) { this.registrationId = registrationId; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public Shift getShift() { return shift; }
    public void setShift(Shift shift) { this.shift = shift; }
    public User getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(User reviewedBy) { this.reviewedBy = reviewedBy; }
    public Date getWorkDate() { return workDate; }
    public void setWorkDate(Date workDate) { this.workDate = workDate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Date getRegisteredAt() { return registeredAt; }
    public void setRegisteredAt(Date registeredAt) { this.registeredAt = registeredAt; }
    public Date getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(Date reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getRejectReason() { return rejectReason; }
    public void setRejectReason(String rejectReason) { this.rejectReason = rejectReason; }
}
