package mypack.sbeans;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.Date;
import java.util.List;
import mypack.ebeans.Product;
import mypack.ebeans.ShoppingCartItem;
import mypack.ebeans.User;

@Stateless
public class ShoppingCartItemFacade extends AbstractFacade<ShoppingCartItem> implements ShoppingCartItemFacadeLocal {
    @PersistenceContext(unitName = "MocMart-ejbPU")
    private EntityManager em;

    @Override
    protected EntityManager getEntityManager() { return em; }

    public ShoppingCartItemFacade() { super(ShoppingCartItem.class); }

    @Override
    public List<ShoppingCartItem> findByUser(Integer userId) {
        return em.createQuery(
                "SELECT c FROM ShoppingCartItem c WHERE c.user.userId = :uid ORDER BY c.updatedAt ASC",
                ShoppingCartItem.class)
                .setParameter("uid", userId)
                .getResultList();
    }

    @Override
    public void saveForUser(Integer userId, Integer productId, int quantity) {
        if (quantity < 1) throw new IllegalArgumentException("Cart quantity must be positive.");

        List<ShoppingCartItem> matches = em.createQuery(
                "SELECT c FROM ShoppingCartItem c WHERE c.user.userId = :uid AND c.product.productId = :pid",
                ShoppingCartItem.class)
                .setParameter("uid", userId)
                .setParameter("pid", productId)
                .getResultList();
        ShoppingCartItem item;
        if (matches.isEmpty()) {
            item = new ShoppingCartItem();
            item.setUser(em.getReference(User.class, userId));
            item.setProduct(em.getReference(Product.class, productId));
            item.setQuantity(quantity);
            em.persist(item);
        } else {
            item = matches.get(0);
            item.setQuantity(quantity);
            item.setUpdatedAt(new Date());
            em.merge(item);
        }
    }

    @Override
    public void removeForUser(Integer userId, Integer productId) {
        em.createQuery(
                "DELETE FROM ShoppingCartItem c WHERE c.user.userId = :uid AND c.product.productId = :pid")
                .setParameter("uid", userId)
                .setParameter("pid", productId)
                .executeUpdate();
    }

    @Override
    public void clearForUser(Integer userId) {
        em.createQuery("DELETE FROM ShoppingCartItem c WHERE c.user.userId = :uid")
                .setParameter("uid", userId)
                .executeUpdate();
    }
}
