package mypack.ebeans;

import jakarta.persistence.*;
import java.io.Serializable;

@Entity
@Table(name = "VoucherProduct")
public class VoucherProduct implements Serializable {
    private static final long serialVersionUID = 1L;

    @EmbeddedId
    private VoucherProductPK id;

    @ManyToOne(optional = false)
    @MapsId("voucherId")
    @JoinColumn(name = "VoucherID")
    private Voucher voucher;

    @ManyToOne(optional = false)
    @MapsId("productId")
    @JoinColumn(name = "ProductID")
    private Product product;

    public VoucherProduct() {}
    public VoucherProduct(Voucher voucher, Product product) {
        this.voucher = voucher;
        this.product = product;
        this.id = new VoucherProductPK(voucher.getVoucherId(), product.getProductId());
    }

    public VoucherProductPK getId() { return id; }
    public void setId(VoucherProductPK id) { this.id = id; }
    public Voucher getVoucher() { return voucher; }
    public void setVoucher(Voucher voucher) { this.voucher = voucher; }
    public Product getProduct() { return product; }
    public void setProduct(Product product) { this.product = product; }
}
