package mypack.mbeans;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.EJB;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import java.io.Serializable;
import java.util.List;
import mypack.ebeans.Review;
import mypack.sbeans.ReviewFacadeLocal;

/** Customer side: "My reviews" list and editing of the customer's own review. */
@Named("myReviewMB")
@ViewScoped
public class MyReviewMB implements Serializable {
    private static final long serialVersionUID = 1L;

    @EJB private ReviewFacadeLocal reviewFacade;
    @Inject private AuthMB authMB;

    private List<Review> myReviews;
    private Review editing;
    private int editRating = 5;
    private String editComment;
    private String editQuickTags;

    @PostConstruct
    public void init() {
        load();
    }

    public void load() {
        myReviews = authMB.isCustomer()
                ? reviewFacade.findByUser(authMB.getLoggedUser().getUserId())
                : List.of();
    }

    public void startEdit(Review r) {
        editing = r;
        editRating = r.getRating() != null ? r.getRating() : 5;
        editComment = r.getComment();
        editQuickTags = r.getQuickTags();
    }

    public void cancelEdit() { editing = null; }

    public void saveEdit() {
        FacesContext fc = FacesContext.getCurrentInstance();
        try {
            if (editing == null || !authMB.isCustomer()) return;
            reviewFacade.updateOwnReview(editing.getReviewId(), authMB.getLoggedUser().getUserId(),
                    editRating, editComment, editQuickTags);
            editing = null;
            load();
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Your review was updated.", null));
        } catch (Exception e) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, e.getMessage(), null));
        }
    }

    public List<Review> getMyReviews() { return myReviews; }
    public Review getEditing() { return editing; }
    public int getEditRating() { return editRating; }
    public void setEditRating(int editRating) { this.editRating = editRating; }
    public String getEditComment() { return editComment; }
    public void setEditComment(String editComment) { this.editComment = editComment; }
    public String getEditQuickTags() { return editQuickTags; }
    public void setEditQuickTags(String editQuickTags) { this.editQuickTags = editQuickTags; }
}
