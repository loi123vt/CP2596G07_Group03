package mypack.sbeans;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TemporalType;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.sql.Date;
import mypack.ebeans.Banner;

@Stateless
public class BannerFacade extends AbstractFacade<Banner> implements BannerFacadeLocal {
    @PersistenceContext(unitName = "MocMart-ejbPU")
    private EntityManager em;

    @Override
    protected EntityManager getEntityManager() { return em; }

    public BannerFacade() { super(Banner.class); }

    @Override
    public List<Banner> findAll() {
        return em.createQuery("SELECT b FROM Banner b ORDER BY b.displayOrder ASC, b.bannerId DESC", Banner.class).getResultList();
    }

    @Override
    public List<Banner> findActiveVisibleBanners() {
        Date today = Date.valueOf(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")));
        return em.createQuery(
                "SELECT b FROM Banner b WHERE b.active = TRUE "
                + "AND (b.startDate IS NULL OR b.startDate <= :today) "
                + "AND (b.endDate IS NULL OR b.endDate >= :today) "
                + "ORDER BY b.displayOrder ASC, b.bannerId DESC",
                Banner.class)
                .setParameter("today", today, TemporalType.DATE)
                .getResultList();
    }
}
