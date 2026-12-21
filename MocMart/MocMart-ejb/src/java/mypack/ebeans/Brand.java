package mypack.ebeans;

import jakarta.persistence.*;
import java.io.Serializable;

@Entity
@Table(name = "Brand")
public class Brand implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "BrandID")
    private Integer brandId;

    @Column(name = "BrandName", nullable = false, unique = true, length = 100)
    private String brandName;

    public Brand() {}
    public Brand(String brandName) { this.brandName = brandName; }

    public Integer getBrandId() { return brandId; }
    public void setBrandId(Integer brandId) { this.brandId = brandId; }
    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }
}
