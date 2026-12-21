package mypack.sbeans;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import mypack.ebeans.News;
import mypack.ebeans.NewsProduct;
import mypack.ebeans.Product;

@Stateless
public class NewsFacade extends AbstractFacade<News> implements NewsFacadeLocal {
    @PersistenceContext(unitName = "MocMart-ejbPU")
    private EntityManager em;

    @Override
    protected EntityManager getEntityManager() { return em; }

    public NewsFacade() { super(News.class); }

    @Override
    public List<News> findAll() {
        return em.createQuery("SELECT n FROM News n ORDER BY n.createdAt DESC", News.class).getResultList();
    }

    @Override
    public List<News> findPublished(String keyword) {
        if (keyword != null && !keyword.isBlank()) {
            return em.createQuery("SELECT n FROM News n WHERE n.status = 'PUBLISHED' AND LOWER(n.title) LIKE :kw ORDER BY n.publishedAt DESC", News.class)
                    .setParameter("kw", "%" + keyword.trim().toLowerCase() + "%").getResultList();
        }
        return em.createQuery("SELECT n FROM News n WHERE n.status = 'PUBLISHED' ORDER BY n.publishedAt DESC", News.class).getResultList();
    }

    @Override
    public News viewPublishedDetail(Integer newsId) {
        News n = em.find(News.class, newsId);
        if (n != null && "PUBLISHED".equals(n.getStatus())) {
            n.setViewCount(n.getViewCount() + 1);
            em.merge(n);
            return n;
        }
        return null;
    }

    @Override
    public List<Product> getLinkedProducts(Integer newsId) {
        return em.createQuery("SELECT np.product FROM NewsProduct np WHERE np.news.newsId = :nid AND np.product.active = true", Product.class)
                .setParameter("nid", newsId).getResultList();
    }

    @Override
    public void syncLinkedProducts(Integer newsId, List<Integer> productIds) {
        em.createQuery("DELETE FROM NewsProduct np WHERE np.news.newsId = :nid")
                .setParameter("nid", newsId).executeUpdate();
        if (productIds == null || productIds.isEmpty()) return;
        News n = em.find(News.class, newsId);
        if (n == null) return;
        for (Integer pid : productIds) {
            Product p = em.find(Product.class, pid);
            if (p != null) em.persist(new NewsProduct(n, p));
        }
    }
}
