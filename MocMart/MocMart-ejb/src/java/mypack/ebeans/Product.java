package mypack.ebeans;

import jakarta.persistence.*;
import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;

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
    private java.util.Date createdAt = new java.util.Date();

    @Transient
    private ProductPromotion currentPromotion;

    public Product() {}

    public boolean isPromoCurrentlyActive() {
        return currentPromotion != null;
    }

    public String getActivePromoType() {
        return currentPromotion != null ? currentPromotion.getPromoType() : null;
    }

    public BigDecimal getSalePrice() {
        if (unitCost == null) return BigDecimal.ZERO;
        Integer discountPercent = getDiscountPercent();
        if ("DISCOUNT".equals(getActivePromoType()) && discountPercent != null && discountPercent > 0) {
            BigDecimal raw = unitCost.multiply(BigDecimal.valueOf(100 - discountPercent))
                    .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
            return raw.divide(BigDecimal.valueOf(1000), 0, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(1000));
        }
        return unitCost;
    }

    public Integer getDiscountPercent() {
        return currentPromotion != null ? currentPromotion.getDiscountPercent() : null;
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
    public java.util.Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(java.util.Date createdAt) { this.createdAt = createdAt; }
    public ProductPromotion getCurrentPromotion() { return currentPromotion; }
    public void setCurrentPromotion(ProductPromotion currentPromotion) { this.currentPromotion = currentPromotion; }
}
