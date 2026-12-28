package mypack.sbeans;

import jakarta.ejb.Local;
import java.util.List;
import mypack.ebeans.ReplyTemplate;
import mypack.ebeans.Review;

@Local
public interface ReviewFacadeLocal {
    void create(Review review);
    void edit(Review review);
    void remove(Review review);
    Review find(Object id);
    List<Review> findAll();
    List<Review> findApprovedByProduct(Integer productId);
    List<Review> searchAdmin(String filter);
    boolean hasReviewed(Integer orderId, Integer productId);
    List<ReplyTemplate> findAllTemplates();
    void saveTemplate(ReplyTemplate t);
    void deleteTemplate(Integer templateId);
    long countAll();
    long countByStatus(String status);
    double averageApprovedRating();
    List<Review> findByUser(Integer userId);
    Review updateOwnReview(Integer reviewId, Integer userId, int rating, String comment, String quickTags) throws Exception;
}
