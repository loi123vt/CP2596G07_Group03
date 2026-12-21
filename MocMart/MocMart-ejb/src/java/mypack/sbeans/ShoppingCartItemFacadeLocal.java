package mypack.sbeans;

import jakarta.ejb.Local;
import java.util.List;
import mypack.ebeans.ShoppingCartItem;

@Local
public interface ShoppingCartItemFacadeLocal {
    List<ShoppingCartItem> findByUser(Integer userId);
    void saveForUser(Integer userId, Integer productId, int quantity);
    void removeForUser(Integer userId, Integer productId);
    void clearForUser(Integer userId);
}
