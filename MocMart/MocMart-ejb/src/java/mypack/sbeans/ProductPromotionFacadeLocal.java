package mypack.sbeans;

import jakarta.ejb.Local;
import java.time.LocalDate;
import java.util.List;
import mypack.ebeans.ProductPromotion;

@Local
public interface ProductPromotionFacadeLocal {
    ProductPromotion findCurrentByProductId(Integer productId);
    List<ProductPromotion> findCurrentForProducts(List<Integer> productIds);
    List<ProductPromotion> findByProductId(Integer productId);
    ProductPromotion addCampaign(Integer productId, String promoType, Integer discountPercent,
                                 LocalDate promoStart, LocalDate promoEnd);
    void setCampaignActive(Integer promoId, boolean active);
}
