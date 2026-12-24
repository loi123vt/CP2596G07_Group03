package mypack.ebeans;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Date;

@Entity
@Table(name = "ProductPromotion")
public class ProductPromotion implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "PromoID")
    private Integer promoId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "ProductID", nullable = false)
    private Product product;

    @Column(name = "PromoType", nullable = false, length = 20)
    private String promoType;

    @Column(name = "DiscountPercent")
    private Integer discountPercent;

    @Column(name = "PromoStart", nullable = false)
    private LocalDate promoStart;

    @Column(name = "PromoEnd", nullable = false)
    private LocalDate promoEnd;

    @Column(name = "IsActive", nullable = false)
    private Boolean active = true;

    @Column(name = "CreatedAt", nullable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    public Integer getPromoId() { return promoId; }
    public void setPromoId(Integer promoId) { this.promoId = promoId; }
    public Product getProduct() { return product; }
    public void setProduct(Product product) { this.product = product; }
    public String getPromoType() { return promoType; }
    public void setPromoType(String promoType) { this.promoType = promoType; }
    public Integer getDiscountPercent() { return discountPercent; }
    public void setDiscountPercent(Integer discountPercent) { this.discountPercent = discountPercent; }
    public LocalDate getPromoStart() { return promoStart; }
    public void setPromoStart(LocalDate promoStart) { this.promoStart = promoStart; }
    public LocalDate getPromoEnd() { return promoEnd; }
    public void setPromoEnd(LocalDate promoEnd) { this.promoEnd = promoEnd; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
    public Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }

    public boolean isEnded() {
        if (promoEnd == null) return false;
        return promoEnd.isBefore(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")));
    }

    public String getDisplayStatus() {
        if (isEnded()) return "Ended";
        if (!Boolean.TRUE.equals(active)) return "Deactivated";
        return promoStart.isAfter(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))) ? "Scheduled" : "Active";
    }

    public String getPromoStartDisplay() {
        return promoStart == null ? "" : promoStart.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }

    public String getPromoEndDisplay() {
        return promoEnd == null ? "" : promoEnd.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }
}
