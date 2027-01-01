package mypack.sbeans;

import jakarta.ejb.Local;
import java.time.LocalDate;
import java.util.List;
import mypack.ebeans.Product;

@Local
public interface ProductFacadeLocal {
    void create(Product product);
    void createWithPromotion(Product product, String promoType, Integer discountPercent,
                             LocalDate promoStart, LocalDate promoEnd);
    void edit(Product product);
    void remove(Product product);
    Product find(Object id);
    List<Product> findAll();
    int count();
    List<Product> findActiveProducts();
    Product findByName(String name);
    Product findByNameExcluding(String name, Integer productId);
    List<Product> findNameCandidates(String name);
    List<Product> searchStorefront(String keyword, Integer categoryId, Integer brandId, String priceRange, String sortBy);
    List<Product> searchAdmin(String keyword, Integer categoryId, Integer brandId, Boolean active, String stockFilter);
    List<Product> findLowStockProducts();
    List<Product> findRelatedProducts(Integer categoryId, Integer excludeProductId, int limit);
    boolean canDeleteProduct(Integer productId);
    void deleteProductCleanly(Integer productId);
    long getSoldQuantity(Integer productId);
    double getAverageRating(Integer productId);
    long getApprovedReviewCount(Integer productId);
    List<Object[]> getCategoryPriceContext();
}
