package mypack.ebeans;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class VoucherProductPK implements Serializable {
    @Column(name = "VoucherID")
    private Integer voucherId;

    @Column(name = "ProductID")
    private Integer productId;

    public VoucherProductPK() {}
    public VoucherProductPK(Integer voucherId, Integer productId) {
        this.voucherId = voucherId;
        this.productId = productId;
    }

    public Integer getVoucherId() { return voucherId; }
    public void setVoucherId(Integer voucherId) { this.voucherId = voucherId; }
    public Integer getProductId() { return productId; }
    public void setProductId(Integer productId) { this.productId = productId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof VoucherProductPK that)) return false;
        return Objects.equals(voucherId, that.voucherId) && Objects.equals(productId, that.productId);
    }

    @Override
    public int hashCode() { return Objects.hash(voucherId, productId); }
}
