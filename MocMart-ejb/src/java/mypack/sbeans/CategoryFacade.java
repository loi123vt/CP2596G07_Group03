package mypack.sbeans;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import java.util.Locale;
import mypack.ebeans.Category;

@Stateless
public class CategoryFacade extends AbstractFacade<Category> implements CategoryFacadeLocal {
    @PersistenceContext(unitName = "MocMart-ejbPU")
    private EntityManager em;

    @Override
    protected EntityManager getEntityManager() { return em; }

    public CategoryFacade() { super(Category.class); }

    @Override
    public Category findByName(String name) {
        return findByNameExcluding(name, null);
    }

    @Override
    public Category findByNameExcluding(String name, Integer categoryId) {
        if (name == null) return null;
        String jpql = "SELECT c FROM Category c WHERE LOWER(c.categoryName) = :n"
                + (categoryId == null ? "" : " AND c.categoryId <> :categoryId")
                + " ORDER BY c.categoryId";
        var query = em.createQuery(jpql, Category.class)
                .setParameter("n", name.trim().toLowerCase(Locale.ROOT));
        if (categoryId != null) query.setParameter("categoryId", categoryId);
        List<Category> list = query.setMaxResults(1).getResultList();
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public long countProducts(Integer categoryId) {
        return em.createQuery("SELECT COUNT(p) FROM Product p WHERE p.category.categoryId = :cid", Long.class)
                .setParameter("cid", categoryId).getSingleResult();
    }
}
