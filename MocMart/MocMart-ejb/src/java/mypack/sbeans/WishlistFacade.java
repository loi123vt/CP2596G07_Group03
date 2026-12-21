package mypack.sbeans;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import mypack.ebeans.Product;
import mypack.ebeans.User;
import mypack.ebeans.Wishlist;

@Stateless
public class WishlistFacade extends AbstractFacade<Wishlist> implements WishlistFacadeLocal {
    @PersistenceContext(unitName = "MocMart-ejbPU")
    private EntityManager em;

    @Override
    protected EntityManager getEntityManager() { return em; }

    public WishlistFacade() { super(Wishlist.class); }

    @Override
    public List<Wishlist> findByUser(Integer userId) {
        return em.createQuery("SELECT w FROM Wishlist w WHERE w.user.userId = :uid AND w.product.active = true ORDER BY w.createdAt DESC", Wishlist.class)
                .setParameter("uid", userId).getResultList();
    }

    @Override
    public boolean isWishlisted(Integer userId, Integer productId) {
        if (userId == null || productId == null) return false;
        Long cnt = em.createQuery("SELECT COUNT(w) FROM Wishlist w WHERE w.user.userId = :uid AND w.product.productId = :pid", Long.class)
                .setParameter("uid", userId).setParameter("pid", productId).getSingleResult();
        return cnt != null && cnt > 0;
    }

    @Override
    public boolean toggleWishlist(Integer userId, Integer productId) {
        List<Wishlist> existing = em.createQuery("SELECT w FROM Wishlist w WHERE w.user.userId = :uid AND w.product.productId = :pid", Wishlist.class)
                .setParameter("uid", userId).setParameter("pid", productId).getResultList();
        if (!existing.isEmpty()) {
            em.remove(existing.get(0));
            return false;
        }
        User u = em.find(User.class, userId);
        Product p = em.find(Product.class, productId);
        if (u != null && p != null) {
            Wishlist w = new Wishlist();
            w.setUser(u);
            w.setProduct(p);
            em.persist(w);
            return true;
        }
        return false;
    }
}
