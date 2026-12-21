package mypack.ebeans;

import jakarta.persistence.*;
import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;

@Entity
@Table(name = "Products")
public class Product implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ProductID")
    private Integer productId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "CategoryID", referencedColumnName = "CategoryID")
    private Category category;

    @ManyToOne(optional = false)
    @JoinColumn(name = "BrandID", referencedColumnName = "BrandID")
    private Brand brand;

    @Column(name = "ProductName", nullable = false, length = 150)
    private String productName;

    @Column(name = "Unit", nullable = false, length = 50)
    private String unit;

    @Column(name = "Quantity", nullable = false)
    private Integer quantity = 0;

    @Column(name = "Unit_Cost", nullable = false, precision = 12, scale = 0)
    private BigDecimal unitCost = BigDecimal.ZERO;

    @Column(name = "Total_Amount", insertable = false, updatable = false, precision = 18, scale = 0)
    private BigDecimal totalAmount;

    @Column(name = "Description", length = 2000)
    private String description;

    @Column(name = "ImageURL", length = 255)
    private String imageUrl;

    @Column(name = "IsActive", nullable = false)
    private Boolean active = true;

    @Column(name = "CreatedAt", nullable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @Column(name = "PromoType", length = 20)
    private String promoType; // null, DISCOUNT, BUY1GET1

    @Column(name = "DiscountPercent")
    private Integer discountPercent;

    @Column(name = "PromoStart")
    @Temporal(TemporalType.DATE)
    private Date promoStart;

    @Column(name = "PromoEnd")
    @Temporal(TemporalType.DATE)
    private Date promoEnd;

    public Product() {}

    public boolean isPromoCurrentlyActive() {
        if (promoType == null || promoType.isBlank() || promoStart == null || promoEnd == null) {
            return false;
        }
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        LocalDate start = new java.sql.Date(promoStart.getTime()).toLocalDate();
        LocalDate end = new java.sql.Date(promoEnd.getTime()).toLocalDate();
        return !today.isBefore(start) && !today.isAfter(end);
    }

    public String getActivePromoType() {
        return isPromoCurrentlyActive() ? promoType : null;
    }

    public BigDecimal getSalePrice() {
        if (unitCost == null) return BigDecimal.ZERO;
        if ("DISCOUNT".equals(getActivePromoType()) && discountPercent != null && discountPercent > 0) {
            BigDecimal raw = unitCost.multiply(BigDecimal.valueOf(100 - discountPercent))
                    .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
            return raw.divide(BigDecimal.valueOf(1000), 0, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(1000));
        }
        return unitCost;
    }

    public boolean isLowStock() {
        return quantity != null && quantity > 0 && quantity <= 10;
    }

    public boolean isOutOfStock() {
        return quantity == null || quantity <= 0;
    }

    public Integer getProductId() { return productId; }
    public void setProductId(Integer productId) { this.productId = productId; }
    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }
    public Brand getBrand() { return brand; }
    public void setBrand(Brand brand) { this.brand = brand; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
    public Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }
    public String getPromoType() { return promoType; }
    public void setPromoType(String promoType) { this.promoType = promoType; }
    public Integer getDiscountPercent() { return discountPercent; }
    public void setDiscountPercent(Integer discountPercent) { this.discountPercent = discountPercent; }
    public Date getPromoStart() { return promoStart; }
    public void setPromoStart(Date promoStart) { this.promoStart = promoStart; }
    public Date getPromoEnd() { return promoEnd; }
    public void setPromoEnd(Date promoEnd) { this.promoEnd = promoEnd; }
}
