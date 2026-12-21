package mypack.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import mypack.ebeans.Product;

public class CartItemDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Product product;
    private int quantity;

    public CartItemDTO() {}
    public CartItemDTO(Product product, int quantity) {
        this.product = product;
        this.quantity = quantity;
    }

    public int getFreeQuantity() {
        if (product != null && "BUY1GET1".equals(product.getActivePromoType())) {
            return quantity;
        }
        return 0;
    }

    public int getTotalStockNeeded() {
        return quantity + getFreeQuantity();
    }

    public int getDisplayQuantity() {
        return getTotalStockNeeded();
    }

    public BigDecimal getEffectiveUnitPrice() {
        return product != null ? product.getSalePrice() : BigDecimal.ZERO;
    }

    public BigDecimal getLineTotal() {
        return getEffectiveUnitPrice().multiply(BigDecimal.valueOf(quantity));
    }

    public boolean isHasPromotion() {
        return product != null && product.getActivePromoType() != null;
    }

    public Product getProduct() { return product; }
    public void setProduct(Product product) { this.product = product; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
}
