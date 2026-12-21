package mypack.sbeans;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import mypack.ebeans.ReplyTemplate;
import mypack.ebeans.Review;

@Stateless
public class ReviewFacade extends AbstractFacade<Review> implements ReviewFacadeLocal {
    @PersistenceContext(unitName = "MocMart-ejbPU")
    private EntityManager em;

    @Override
    protected EntityManager getEntityManager() { return em; }

    public ReviewFacade() { super(Review.class); }

    @Override
    public List<Review> findApprovedByProduct(Integer productId) {
        return em.createQuery("SELECT r FROM Review r WHERE r.product.productId = :pid AND r.status = 'APPROVED' ORDER BY r.createdAt DESC", Review.class)
                .setParameter("pid", productId).getResultList();
    }

    @Override
    public List<Review> searchAdmin(String filter) {
        String jpql = switch (filter != null ? filter : "ALL") {
            case "UNREPLIED" -> "SELECT r FROM Review r WHERE r.replyContent IS NULL ORDER BY r.createdAt DESC";
            case "APPROVED" -> "SELECT r FROM Review r WHERE r.status = 'APPROVED' ORDER BY r.createdAt DESC";
            case "REJECTED" -> "SELECT r FROM Review r WHERE r.status = 'REJECTED' ORDER BY r.createdAt DESC";
            default -> "SELECT r FROM Review r ORDER BY r.createdAt DESC";
        };
        return em.createQuery(jpql, Review.class).getResultList();
    }

    @Override
    public boolean hasReviewed(Integer orderId, Integer productId) {
        Long cnt = em.createQuery("SELECT COUNT(r) FROM Review r WHERE r.order.orderId = :oid AND r.product.productId = :pid", Long.class)
                .setParameter("oid", orderId).setParameter("pid", productId).getSingleResult();
        return cnt != null && cnt > 0;
    }

    @Override
    public List<ReplyTemplate> findAllTemplates() {
        return em.createQuery("SELECT t FROM ReplyTemplate t ORDER BY t.templateId ASC", ReplyTemplate.class).getResultList();
    }

    @Override
    public void saveTemplate(ReplyTemplate t) {
        if (t.getTemplateId() == null) em.persist(t);
        else em.merge(t);
    }
}
