package mypack.sbeans;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import mypack.dto.CartItemDTO;
import mypack.ebeans.Product;
import mypack.ebeans.Voucher;
import mypack.ebeans.VoucherProduct;

@Stateless
public class VoucherFacade extends AbstractFacade<Voucher> implements VoucherFacadeLocal {
    @PersistenceContext(unitName = "MocMart-ejbPU")
    private EntityManager em;

    @Override
    protected EntityManager getEntityManager() { return em; }

    public VoucherFacade() { super(Voucher.class); }

    @Override
    public Voucher findByCode(String code) {
        if (code == null || code.isBlank()) return null;
        List<Voucher> list = em.createQuery("SELECT v FROM Voucher v WHERE UPPER(v.code) = :c", Voucher.class)
                .setParameter("c", code.trim().toUpperCase()).getResultList();
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public List<Integer> getRestrictedProductIds(Integer voucherId) {
        return em.createQuery("SELECT vp.product.productId FROM VoucherProduct vp WHERE vp.voucher.voucherId = :vid", Integer.class)
                .setParameter("vid", voucherId).getResultList();
    }

    @Override
    public void saveVoucherProducts(Integer voucherId, List<Integer> productIds) {
        em.createQuery("DELETE FROM VoucherProduct vp WHERE vp.voucher.voucherId = :vid")
                .setParameter("vid", voucherId).executeUpdate();
        if (productIds == null || productIds.isEmpty()) return;
        Voucher v = em.find(Voucher.class, voucherId);
        if (v == null) return;
        for (Integer pid : productIds) {
            Product p = em.find(Product.class, pid);
            if (p != null) {
                em.persist(new VoucherProduct(v, p));
            }
        }
    }

    @Override
    public String validateVoucherError(Voucher v, Integer userId, List<CartItemDTO> items) {
        if (v == null) return "Voucher code not found.";
        String status = v.getLifecycleStatus();
        if ("DISABLED".equals(status)) return "This voucher is disabled.";
        if ("UPCOMING".equals(status)) return "This voucher is not available yet.";
        if ("EXPIRED".equals(status)) return "This voucher has expired or reached its usage limit.";

        if (v.getUsagePerCustomer() != null && userId != null) {
            Long usedByUser = em.createQuery(
                    "SELECT COUNT(o) FROM Order o WHERE o.user.userId = :uid AND o.voucher.voucherId = :vid AND o.status NOT IN ('CANCELLED','REJECTED')",
                    Long.class).setParameter("uid", userId).setParameter("vid", v.getVoucherId()).getSingleResult();
            if (usedByUser != null && usedByUser >= v.getUsagePerCustomer()) {
                return "You have reached the usage limit for this voucher.";
            }
        }

        List<Integer> restrictedIds = getRestrictedProductIds(v.getVoucherId());
        BigDecimal eligibleSubtotal = BigDecimal.ZERO;
        for (CartItemDTO item : items) {
            if (item.isHasPromotion()) continue;
            if (!restrictedIds.isEmpty() && !restrictedIds.contains(item.getProduct().getProductId())) continue;
            eligibleSubtotal = eligibleSubtotal.add(item.getLineTotal());
        }

        if (eligibleSubtotal.compareTo(BigDecimal.ZERO) <= 0) {
            return "No items in your cart are eligible for this voucher. Products with direct promotions cannot be combined with vouchers.";
        }
        if (v.getMinOrderAmount() != null && eligibleSubtotal.compareTo(v.getMinOrderAmount()) < 0) {
            return "The eligible subtotal does not meet the minimum of " + v.getMinOrderAmount() + " VND.";
        }
        return null;
    }

    @Override
    public BigDecimal calculateVoucherDiscount(Voucher v, Integer userId, List<CartItemDTO> items) {
        if (validateVoucherError(v, userId, items) != null) return BigDecimal.ZERO;
        List<Integer> restrictedIds = getRestrictedProductIds(v.getVoucherId());
        BigDecimal eligibleSubtotal = BigDecimal.ZERO;
        for (CartItemDTO item : items) {
            if (item.isHasPromotion()) continue;
            if (!restrictedIds.isEmpty() && !restrictedIds.contains(item.getProduct().getProductId())) continue;
            eligibleSubtotal = eligibleSubtotal.add(item.getLineTotal());
        }
        BigDecimal discount;
        if ("PERCENT".equals(v.getDiscountType())) {
            discount = eligibleSubtotal.multiply(v.getDiscountValue())
                    .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
            discount = discount.divide(BigDecimal.valueOf(1000), 0, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(1000));
            if (v.getMaxDiscountAmount() != null && discount.compareTo(v.getMaxDiscountAmount()) > 0) {
                discount = v.getMaxDiscountAmount();
            }
        } else {
            discount = v.getDiscountValue();
        }
        if (discount.compareTo(eligibleSubtotal) > 0) {
            discount = eligibleSubtotal;
        }
        return discount;
    }

    @Override
    public BigDecimal getTotalDiscountGiven(Integer voucherId) {
        BigDecimal sum = em.createQuery(
                "SELECT COALESCE(SUM(o.voucherDiscount), 0) FROM Order o WHERE o.voucher.voucherId = :vid AND o.status NOT IN ('CANCELLED','REJECTED')",
                BigDecimal.class).setParameter("vid", voucherId).getSingleResult();
        return sum != null ? sum : BigDecimal.ZERO;
    }
}
