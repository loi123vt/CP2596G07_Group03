package mypack.sbeans;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import java.util.Locale;
import mypack.ebeans.Brand;

@Stateless
public class BrandFacade extends AbstractFacade<Brand> implements BrandFacadeLocal {
    @PersistenceContext(unitName = "MocMart-ejbPU")
    private EntityManager em;

    @Override
    protected EntityManager getEntityManager() { return em; }

    public BrandFacade() { super(Brand.class); }

    @Override
    public Brand findByName(String name) {
        return findByNameExcluding(name, null);
    }

    @Override
    public Brand findByNameExcluding(String name, Integer brandId) {
        if (name == null) return null;
        String jpql = "SELECT b FROM Brand b WHERE LOWER(b.brandName) = :n"
                + (brandId == null ? "" : " AND b.brandId <> :brandId")
                + " ORDER BY b.brandId";
        var query = em.createQuery(jpql, Brand.class)
                .setParameter("n", name.trim().toLowerCase(Locale.ROOT));
        if (brandId != null) query.setParameter("brandId", brandId);
        List<Brand> list = query.setMaxResults(1).getResultList();
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public long countProducts(Integer brandId) {
        return em.createQuery("SELECT COUNT(p) FROM Product p WHERE p.brand.brandId = :bid", Long.class)
                .setParameter("bid", brandId).getSingleResult();
    }
}
