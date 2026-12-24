package mypack.sbeans;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import mypack.ebeans.Product;
import mypack.ebeans.ProductPromotion;

@Stateless
public class ProductPromotionFacade implements ProductPromotionFacadeLocal {
    @PersistenceContext(unitName = "MocMart-ejbPU")
    private EntityManager em;

    @Override
    public ProductPromotion findCurrentByProductId(Integer productId) {
        List<?> matches = em.createNativeQuery(
                "SELECT * FROM ProductPromotion " +
                "WHERE ProductID = ? AND IsActive = 1 " +
                "AND CAST(GETDATE() AS DATE) BETWEEN PromoStart AND PromoEnd " +
                "ORDER BY PromoStart DESC, PromoID DESC",
                ProductPromotion.class)
                .setParameter(1, productId)
                .getResultList();
        return matches.isEmpty() ? null : ProductPromotion.class.cast(matches.get(0));
    }

    @Override
    public List<ProductPromotion> findCurrentForProducts(List<Integer> productIds) {
        if (productIds == null || productIds.isEmpty()) return List.of();
        StringBuilder sql = new StringBuilder(
                "SELECT * FROM ProductPromotion WHERE IsActive = 1 " +
                "AND CAST(GETDATE() AS DATE) BETWEEN PromoStart AND PromoEnd AND ProductID IN (");
        for (int i = 0; i < productIds.size(); i++) {
            if (i > 0) sql.append(',');
            sql.append('?');
        }
        sql.append(") ORDER BY PromoStart DESC, PromoID DESC");
        jakarta.persistence.Query query = em.createNativeQuery(sql.toString(), ProductPromotion.class);
        for (int i = 0; i < productIds.size(); i++) {
            query.setParameter(i + 1, productIds.get(i));
        }
        List<ProductPromotion> results = new java.util.ArrayList<>();
        for (Object result : query.getResultList()) {
            results.add(ProductPromotion.class.cast(result));
        }
        return results;
    }

    @Override
    public List<ProductPromotion> findByProductId(Integer productId) {
        return em.createQuery(
                "SELECT pp FROM ProductPromotion pp WHERE pp.product.productId = :productId " +
                "ORDER BY pp.promoStart DESC, pp.promoId DESC",
                ProductPromotion.class)
                .setParameter("productId", productId)
                .getResultList();
    }

    @Override
    public ProductPromotion addCampaign(Integer productId, String promoType, Integer discountPercent,
                                        LocalDate promoStart, LocalDate promoEnd) {
        Product product = lockProduct(productId);
        validateCampaign(promoType, discountPercent, promoStart, promoEnd);
        if (promoStart.isBefore(getDatabaseToday())) {
            throw new IllegalArgumentException("Promotion start date cannot be in the past.");
        }
        if (hasOverlap(productId, promoStart, promoEnd, null)) {
            throw new IllegalArgumentException("This campaign overlaps an active campaign for this product.");
        }

        ProductPromotion campaign = new ProductPromotion();
        campaign.setProduct(product);
        campaign.setPromoType(promoType);
        campaign.setDiscountPercent("DISCOUNT".equals(promoType) ? discountPercent : null);
        campaign.setPromoStart(promoStart);
        campaign.setPromoEnd(promoEnd);
        campaign.setActive(true);
        em.persist(campaign);
        em.flush();
        return campaign;
    }

    @Override
    public void setCampaignActive(Integer promoId, boolean active) {
        ProductPromotion campaign = em.find(ProductPromotion.class, promoId);
        if (campaign == null) throw new IllegalArgumentException("Campaign not found.");
        lockProduct(campaign.getProduct().getProductId());
        campaign = em.find(ProductPromotion.class, promoId, LockModeType.PESSIMISTIC_WRITE);
        if (campaign == null) throw new IllegalArgumentException("Campaign not found.");
        if (campaign.getPromoEnd().isBefore(getDatabaseToday())) {
            throw new IllegalArgumentException("Ended campaigns are locked and cannot be changed.");
        }
        if (active && !Boolean.TRUE.equals(campaign.getActive())
                && hasOverlap(campaign.getProduct().getProductId(),
                        campaign.getPromoStart(), campaign.getPromoEnd(), promoId)) {
            throw new IllegalArgumentException("This campaign overlaps another active campaign and cannot be reactivated.");
        }
        campaign.setActive(active);
    }

    private Product lockProduct(Integer productId) {
        if (productId == null) throw new IllegalArgumentException("Save the product before adding a campaign.");
        Product product = em.find(Product.class, productId, LockModeType.PESSIMISTIC_WRITE);
        if (product == null) throw new IllegalArgumentException("Product not found.");
        return product;
    }

    private void validateCampaign(String promoType, Integer discountPercent,
                                  LocalDate promoStart, LocalDate promoEnd) {
        if (!"DISCOUNT".equals(promoType) && !"BUY1GET1".equals(promoType)) {
            throw new IllegalArgumentException("Select a valid campaign type.");
        }
        if (promoStart == null || promoEnd == null) {
            throw new IllegalArgumentException("Select both campaign start and end dates.");
        }
        if (promoEnd.isBefore(promoStart)) {
            throw new IllegalArgumentException("Campaign end date must be on or after the start date.");
        }
        if ("DISCOUNT".equals(promoType)
                && (discountPercent == null || discountPercent < 1 || discountPercent > 90)) {
            throw new IllegalArgumentException("Discount must be between 1% and 90%.");
        }
    }

    private boolean hasOverlap(Integer productId, LocalDate start, LocalDate end, Integer excludedPromoId) {
        String jpql = "SELECT COUNT(pp) FROM ProductPromotion pp " +
                "WHERE pp.product.productId = :productId AND pp.active = true " +
                "AND pp.promoStart <= :endDate AND pp.promoEnd >= :startDate" +
                (excludedPromoId == null ? "" : " AND pp.promoId <> :excludedPromoId");
        TypedQuery<Long> query = em.createQuery(jpql, Long.class)
                .setParameter("productId", productId)
                .setParameter("startDate", start)
                .setParameter("endDate", end);
        if (excludedPromoId != null) query.setParameter("excludedPromoId", excludedPromoId);
        return query.getSingleResult() > 0;
    }

    private LocalDate getDatabaseToday() {
        java.sql.Date today = (java.sql.Date) em.createNativeQuery("SELECT CAST(GETDATE() AS DATE)").getSingleResult();
        return today.toLocalDate();
    }

}
