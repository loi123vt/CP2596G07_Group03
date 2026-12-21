package mypack.ebeans;

import jakarta.persistence.*;
import java.io.Serializable;
import java.math.BigDecimal;

@Entity
@Table(name = "OrderDetail")
public class OrderDetail implements Serializable {
    private static final long serialVersionUID = 1L;

    @EmbeddedId
    private OrderDetailPK id;

    @ManyToOne(optional = false)
    @MapsId("orderId")
    @JoinColumn(name = "OrderID")
    private Order order;

    @ManyToOne(optional = false)
    @MapsId("productId")
    @JoinColumn(name = "ProductID")
    private Product product;

    @Column(name = "Quantity", nullable = false)
    private Integer quantity;

    @Column(name = "FreeQty", nullable = false)
    private Integer freeQty = 0;

    @Column(name = "UnitPrice", nullable = false, precision = 12, scale = 0)
    private BigDecimal unitPrice;

    public OrderDetail() {}
    public OrderDetail(Order order, Product product, int quantity, int freeQty, BigDecimal unitPrice) {
        this.order = order;
        this.product = product;
        this.quantity = quantity;
        this.freeQty = freeQty;
        this.unitPrice = unitPrice;
        this.id = new OrderDetailPK(order.getOrderId(), product.getProductId());
    }

    public BigDecimal getLineTotal() {
        if (unitPrice == null || quantity == null) return BigDecimal.ZERO;
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    public OrderDetailPK getId() { return id; }
    public void setId(OrderDetailPK id) { this.id = id; }
    public Order getOrder() { return order; }
    public void setOrder(Order order) { this.order = order; }
    public Product getProduct() { return product; }
    public void setProduct(Product product) { this.product = product; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public Integer getFreeQty() { return freeQty; }
    public void setFreeQty(Integer freeQty) { this.freeQty = freeQty; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
}
