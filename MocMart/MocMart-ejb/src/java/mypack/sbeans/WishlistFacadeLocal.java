package mypack.sbeans;

import jakarta.ejb.Local;
import java.util.List;
import mypack.ebeans.Wishlist;

@Local
public interface WishlistFacadeLocal {
    List<Wishlist> findByUser(Integer userId);
    boolean isWishlisted(Integer userId, Integer productId);
    boolean toggleWishlist(Integer userId, Integer productId);
}
