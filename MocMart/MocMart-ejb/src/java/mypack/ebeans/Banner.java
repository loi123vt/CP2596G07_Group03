package mypack.ebeans;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;

@Entity
@Table(name = "Banner")
public class Banner implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "BannerID")
    private Integer bannerId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "CreatedBy", referencedColumnName = "UserID")
    private User createdBy;

    @Column(name = "Title", nullable = false, length = 150)
    private String title;

    @Column(name = "ImageURL", nullable = false, length = 255)
    private String imageUrl;

    @Column(name = "LinkURL", length = 255)
    private String linkUrl;

    @Column(name = "DisplayOrder", nullable = false)
    private Integer displayOrder = 0;

    @Column(name = "StartDate")
    @Temporal(TemporalType.DATE)
    private Date startDate;

    @Column(name = "EndDate")
    @Temporal(TemporalType.DATE)
    private Date endDate;

    @Column(name = "IsActive", nullable = false)
    private Boolean active = true;

    @Column(name = "CreatedAt", nullable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    public Banner() {}

    public boolean isCurrentlyVisible() {
        if (!Boolean.TRUE.equals(active)) return false;
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        if (startDate != null && today.isBefore(new java.sql.Date(startDate.getTime()).toLocalDate())) return false;
        if (endDate != null && today.isAfter(new java.sql.Date(endDate.getTime()).toLocalDate())) return false;
        return true;
    }

    public Integer getBannerId() { return bannerId; }
    public void setBannerId(Integer bannerId) { this.bannerId = bannerId; }
    public User getCreatedBy() { return createdBy; }
    public void setCreatedBy(User createdBy) { this.createdBy = createdBy; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public String getLinkUrl() { return linkUrl; }
    public void setLinkUrl(String linkUrl) { this.linkUrl = linkUrl; }
    public Integer getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }
    public Date getStartDate() { return startDate; }
    public void setStartDate(Date startDate) { this.startDate = startDate; }
    public Date getEndDate() { return endDate; }
    public void setEndDate(Date endDate) { this.endDate = endDate; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
    public Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }
}
