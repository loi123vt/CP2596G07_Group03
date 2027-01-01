package mypack.sbeans;

import jakarta.ejb.Stateless;
import jakarta.ejb.EJB;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import jakarta.persistence.TypedQuery;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import mypack.ebeans.Product;
import mypack.ebeans.ProductPromotion;

@Stateless
public class ProductFacade extends AbstractFacade<Product> implements ProductFacadeLocal {
    @PersistenceContext(unitName = "MocMart-ejbPU")
    private EntityManager em;

    @EJB
    private ProductPromotionFacadeLocal promotionFacade;

    @Override
    protected EntityManager getEntityManager() { return em; }

    public ProductFacade() { super(Product.class); }

    @Override
    public void createWithPromotion(Product product, String promoType, Integer discountPercent,
                                    LocalDate promoStart, LocalDate promoEnd) {
        em.persist(product);
        em.flush();
        promotionFacade.addCampaign(product.getProductId(), promoType, discountPercent, promoStart, promoEnd);
    }

    @Override
    public Product find(Object id) {
        Product product = em.find(Product.class, id);
        if (product != null) attachCurrentPromotions(List.of(product));
        return product;
    }

    @Override
    public List<Product> findAll() {
        return attachCurrentPromotions(super.findAll());
    }

    @Override
    public List<Product> findActiveProducts() {
        return attachCurrentPromotions(em.createQuery(
                "SELECT p FROM Product p WHERE p.active = true ORDER BY p.productId DESC", Product.class)
                .getResultList());
    }

    @Override
    public Product findByName(String name) {
        return findByNameExcluding(name, null);
    }

    @Override
    public Product findByNameExcluding(String name, Integer productId) {
        if (name == null || name.isBlank()) return null;
        String jpql = "SELECT p FROM Product p WHERE LOWER(p.productName) = :name"
                + (productId == null ? "" : " AND p.productId <> :productId")
                + " ORDER BY p.productId";
        TypedQuery<Product> query = em.createQuery(jpql, Product.class)
                .setParameter("name", name.trim().toLowerCase(Locale.ROOT));
        if (productId != null) query.setParameter("productId", productId);
        List<Product> matches = query.setMaxResults(1).getResultList();
        if (matches.isEmpty()) return null;
        attachCurrentPromotions(matches);
        return matches.get(0);
    }

    @Override
    public List<Product> findNameCandidates(String name) {
        if (name == null || name.isBlank()) return List.of();
        String compactName = ProductNameMatcher.stripQuantitySuffix(name).toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]", "");
        if (compactName.isEmpty()) return List.of();

        Query query = em.createNativeQuery(
                "SELECT p.* FROM Products p WHERE "
                + "LOWER(REPLACE(REPLACE(REPLACE(p.ProductName, ' ', ''), '-', ''), '.', '')) "
                + "LIKE ? ORDER BY p.ProductID",
                Product.class);
        List<Product> matches = query.setParameter(1, "%" + compactName + "%")
                .setMaxResults(20)
                .getResultList().stream()
                .map(Product.class::cast)
                .toList();
        return attachCurrentPromotions(matches);
    }

    @Override
    public List<Product> searchStorefront(String keyword, Integer categoryId, Integer brandId, String priceRange, String sortBy) {
        StringBuilder jpql = new StringBuilder("SELECT p FROM Product p WHERE p.active = true");
        if (keyword != null && !keyword.isBlank()) {
            jpql.append(" AND (LOWER(p.productName) LIKE :kw OR LOWER(p.description) LIKE :kw OR LOWER(p.brand.brandName) LIKE :kw)");
        }
        if (categoryId != null && categoryId > 0) {
            jpql.append(" AND p.category.categoryId = :cid");
        }
        if (brandId != null && brandId > 0) {
            jpql.append(" AND p.brand.brandId = :bid");
        }
        jpql.append(" ORDER BY p.productId DESC");

        TypedQuery<Product> q = em.createQuery(jpql.toString(), Product.class);
        if (keyword != null && !keyword.isBlank()) q.setParameter("kw", "%" + keyword.trim().toLowerCase() + "%");
        if (categoryId != null && categoryId > 0) q.setParameter("cid", categoryId);
        if (brandId != null && brandId > 0) q.setParameter("bid", brandId);

        List<Product> results = attachCurrentPromotions(q.getResultList());

        if (priceRange != null && !priceRange.isBlank()) {
            results = results.stream().filter(p -> {
                BigDecimal sp = p.getSalePrice();
                return switch (priceRange) {
                    case "UNDER_250" -> sp.compareTo(BigDecimal.valueOf(250000)) < 0;
                    case "250_500" -> sp.compareTo(BigDecimal.valueOf(250000)) >= 0 && sp.compareTo(BigDecimal.valueOf(500000)) <= 0;
                    case "OVER_500" -> sp.compareTo(BigDecimal.valueOf(500000)) > 0;
                    default -> true;
                };
            }).collect(Collectors.toList());
        }

        if ("PRICE_ASC".equals(sortBy)) {
            results.sort(Comparator.comparing(Product::getSalePrice));
        } else if ("PRICE_DESC".equals(sortBy)) {
            results.sort(Comparator.comparing(Product::getSalePrice).reversed());
        } else if ("RATING_DESC".equals(sortBy)) {
            results.sort((a, b) -> Double.compare(getAverageRating(b.getProductId()), getAverageRating(a.getProductId())));
        } else if ("POPULAR".equals(sortBy)) {
            results.sort((a, b) -> Long.compare(getSoldQuantity(b.getProductId()), getSoldQuantity(a.getProductId())));
        }
        return results;
    }

    @Override
    public List<Product> searchAdmin(String keyword, Integer categoryId, Integer brandId, Boolean active, String stockFilter) {
        StringBuilder jpql = new StringBuilder("SELECT p FROM Product p WHERE 1=1");
        if (keyword != null && !keyword.isBlank()) {
            jpql.append(" AND (LOWER(p.productName) LIKE :kw OR LOWER(p.unit) LIKE :kw)");
        }
        if (categoryId != null && categoryId > 0) jpql.append(" AND p.category.categoryId = :cid");
        if (brandId != null && brandId > 0) jpql.append(" AND p.brand.brandId = :bid");
        if (active != null) jpql.append(" AND p.active = :active");
        if ("LOW".equals(stockFilter)) jpql.append(" AND p.quantity > 0 AND p.quantity <= 10");
        if ("OUT".equals(stockFilter)) jpql.append(" AND p.quantity = 0");
        jpql.append(" ORDER BY p.productId DESC");

        TypedQuery<Product> q = em.createQuery(jpql.toString(), Product.class);
        if (keyword != null && !keyword.isBlank()) q.setParameter("kw", "%" + keyword.trim().toLowerCase() + "%");
        if (categoryId != null && categoryId > 0) q.setParameter("cid", categoryId);
        if (brandId != null && brandId > 0) q.setParameter("bid", brandId);
        if (active != null) q.setParameter("active", active);
        return attachCurrentPromotions(q.getResultList());
    }

    @Override
    public List<Product> findLowStockProducts() {
        return attachCurrentPromotions(em.createQuery(
                "SELECT p FROM Product p WHERE p.active = true AND p.quantity <= 10 ORDER BY p.quantity ASC", Product.class)
                .getResultList());
    }

    @Override
    public List<Product> findRelatedProducts(Integer categoryId, Integer excludeProductId, int limit) {
        return attachCurrentPromotions(em.createQuery(
                "SELECT p FROM Product p WHERE p.active = true AND p.category.categoryId = :cid AND p.productId <> :pid ORDER BY p.productId DESC", Product.class)
                .setParameter("cid", categoryId)
                .setParameter("pid", excludeProductId)
                .setMaxResults(limit)
                .getResultList());
    }

    private List<Product> attachCurrentPromotions(List<Product> products) {
        if (products == null || products.isEmpty()) return products;
        List<Integer> ids = products.stream().map(Product::getProductId).collect(Collectors.toList());
        Map<Integer, ProductPromotion> promotionsByProduct = new HashMap<>();
        for (int from = 0; from < ids.size(); from += 1000) {
            List<Integer> batch = ids.subList(from, Math.min(from + 1000, ids.size()));
            for (ProductPromotion promotion : promotionFacade.findCurrentForProducts(batch)) {
                if (promotion.getProduct() != null) {
                    promotionsByProduct.putIfAbsent(promotion.getProduct().getProductId(), promotion);
                }
            }
        }
        for (Product product : products) {
            product.setCurrentPromotion(promotionsByProduct.get(product.getProductId()));
        }
        return products;
    }

    @Override
    public boolean canDeleteProduct(Integer productId) {
        long orderCount = em.createQuery("SELECT COUNT(od) FROM OrderDetail od WHERE od.product.productId = :pid", Long.class)
                .setParameter("pid", productId).getSingleResult();
        long reviewCount = em.createQuery("SELECT COUNT(r) FROM Review r WHERE r.product.productId = :pid", Long.class)
                .setParameter("pid", productId).getSingleResult();
        return (orderCount + reviewCount) == 0;
    }

    @Override
    public void deleteProductCleanly(Integer productId) {
        em.createQuery("DELETE FROM Wishlist w WHERE w.product.productId = :pid")
                .setParameter("pid", productId).executeUpdate();
        em.createQuery("DELETE FROM ProductPromotion pp WHERE pp.product.productId = :pid")
                .setParameter("pid", productId).executeUpdate();
        Product p = em.find(Product.class, productId);
        if (p != null) {
            em.remove(p);
        }
    }

    @Override
    public void remove(Product product) {
        if (product != null && product.getProductId() != null) {
            em.createQuery("DELETE FROM ProductPromotion pp WHERE pp.product.productId = :pid")
                    .setParameter("pid", product.getProductId()).executeUpdate();
        }
        super.remove(product);
    }

    @Override
    public long getSoldQuantity(Integer productId) {
        Long res = em.createQuery(
                "SELECT COALESCE(SUM(od.quantity), 0) FROM OrderDetail od WHERE od.product.productId = :pid AND od.order.status IN ('DELIVERED','COMPLETED')",
                Long.class).setParameter("pid", productId).getSingleResult();
        return res != null ? res : 0L;
    }

    @Override
    public double getAverageRating(Integer productId) {
        Double avg = em.createQuery(
                "SELECT AVG(r.rating) FROM Review r WHERE r.product.productId = :pid AND r.status = 'APPROVED'",
                Double.class).setParameter("pid", productId).getSingleResult();
        return avg != null ? Math.round(avg * 10.0) / 10.0 : 0.0;
    }

    @Override
    public long getApprovedReviewCount(Integer productId) {
        Long cnt = em.createQuery(
                "SELECT COUNT(r) FROM Review r WHERE r.product.productId = :pid AND r.status = 'APPROVED'",
                Long.class).setParameter("pid", productId).getSingleResult();
        return cnt != null ? cnt : 0L;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Object[]> getCategoryPriceContext() {
        return em.createNativeQuery(
                "SELECT CategoryID, CategoryName, ProductCount, MinPrice, MaxPrice, AvgPrice FROM vw_AI_CategoryPriceContext ORDER BY CategoryID")
                .getResultList();
    }
}
