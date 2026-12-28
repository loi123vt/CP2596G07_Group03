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

    @Override
    public void deleteTemplate(Integer templateId) {
        ReplyTemplate t = em.find(ReplyTemplate.class, templateId);
        if (t == null) return;
        // Review.TemplateID is a foreign key: detach the template from old replies first.
        // The reply text itself is kept in Review.ReplyContent.
        em.createQuery("UPDATE Review r SET r.template = NULL WHERE r.template.templateId = :id")
                .setParameter("id", templateId).executeUpdate();
        em.remove(t);
    }

    @Override
    public long countAll() {
        return em.createQuery("SELECT COUNT(r) FROM Review r", Long.class).getSingleResult();
    }

    @Override
    public long countByStatus(String status) {
        return em.createQuery("SELECT COUNT(r) FROM Review r WHERE r.status = :s", Long.class)
                .setParameter("s", status).getSingleResult();
    }

    @Override
    public double averageApprovedRating() {
        Double avg = em.createQuery("SELECT AVG(r.rating) FROM Review r WHERE r.status = 'APPROVED'", Double.class).getSingleResult();
        return avg == null ? 0.0 : avg;
    }

    @Override
    public List<Review> findByUser(Integer userId) {
        return em.createQuery("SELECT r FROM Review r WHERE r.user.userId = :uid ORDER BY r.createdAt DESC", Review.class)
                .setParameter("uid", userId).getResultList();
    }

    @Override
    public Review updateOwnReview(Integer reviewId, Integer userId, int rating, String comment, String quickTags) throws Exception {
        Review r = em.find(Review.class, reviewId);
        if (r == null || !r.getUser().getUserId().equals(userId)) {
            throw new Exception("You can only edit your own review.");
        }
        if ("REJECTED".equals(r.getStatus())) {
            throw new Exception("This review was hidden by the store and cannot be edited.");
        }
        if (rating < 1 || rating > 5) {
            throw new Exception("Rating must be from 1 to 5 stars.");
        }
        if (comment != null && comment.length() > 500) {
            throw new Exception("Comment must not exceed 500 characters.");
        }
        r.setRating(rating);
        r.setComment(comment == null || comment.isBlank() ? null : comment.trim());
        r.setQuickTags(quickTags == null || quickTags.isBlank() ? null : quickTags.trim());
        return em.merge(r);
    }
}
