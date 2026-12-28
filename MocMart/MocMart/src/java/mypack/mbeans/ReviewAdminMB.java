package mypack.mbeans;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.EJB;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import java.io.Serializable;
import java.util.Date;
import java.util.List;
import mypack.ebeans.ReplyTemplate;
import mypack.ebeans.Review;
import mypack.sbeans.ReviewFacadeLocal;

@Named("reviewAdminMB")
@ViewScoped
public class ReviewAdminMB implements Serializable {
    private static final long serialVersionUID = 1L;

    @EJB private ReviewFacadeLocal reviewFacade;
    @Inject private AuthMB authMB;

    private List<Review> reviews;
    private List<ReplyTemplate> templates;
    private String filter = "ALL";

    private Review selectedReview;
    private String replyText;
    private Integer selectedTemplateId;
    private String moderationReason;

    private ReplyTemplate newTemplate = new ReplyTemplate();

    @PostConstruct
    public void init() {
        loadData();
    }

    public void loadData() {
        reviews = reviewFacade.searchAdmin(filter);
        templates = reviewFacade.findAllTemplates();
    }

    public void setFilterAndLoad(String f) {
        this.filter = f;
        loadData();
    }

    public double getOverallAvgRating() { return reviewFacade.averageApprovedRating(); }
    public long getTotalReviewCount() { return reviewFacade.countAll(); }
    public long getApprovedReviewCount() { return reviewFacade.countByStatus("APPROVED"); }
    public long getHiddenReviewCount() { return reviewFacade.countByStatus("REJECTED"); }
    public long getPendingReviewCount() { return reviewFacade.countByStatus("PENDING"); }

    public long getUnrepliedCount() {
        return reviewFacade.searchAdmin("UNREPLIED").size();
    }

    public void selectForReply(Review r) {
        selectedReview = r;
        replyText = r.getReplyContent() != null ? r.getReplyContent() : "";
        moderationReason = r.getModerationReason() != null ? r.getModerationReason() : "";
    }

    public void applyTemplate() {
        if (selectedTemplateId == null) return;
        for (ReplyTemplate t : templates) {
            if (t.getTemplateId().equals(selectedTemplateId)) {
                replyText = t.getContent();
                break;
            }
        }
    }

    public void saveReply() {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (selectedReview == null || replyText == null || replyText.isBlank()) return;
        selectedReview.setReplyContent(replyText.trim());
        selectedReview.setRepliedBy(authMB.getLoggedUser());
        selectedReview.setRepliedAt(new Date());
        reviewFacade.edit(selectedReview);
        selectedReview = null;
        replyText = "";
        loadData();
        fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Reply posted as MộcMart.", null));
    }

    public void toggleStatus(Review r, String status) {
        r.setStatus(status);
        r.setModeratedBy(authMB.getLoggedUser());
        r.setModeratedAt(new Date());
        if (moderationReason != null && !moderationReason.isBlank()) {
            r.setModerationReason(moderationReason.trim());
        }
        reviewFacade.edit(r);
        loadData();
        FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Review status updated to " + status, null));
    }

    public void deleteReview(Review r) {
        reviewFacade.remove(r);
        loadData();
        FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Review deleted.", null));
    }

    public void saveTemplate() {
        if (newTemplate.getTitle() == null || newTemplate.getTitle().isBlank() || newTemplate.getContent() == null || newTemplate.getContent().isBlank()) return;
        boolean isNew = newTemplate.getTemplateId() == null;
        if (isNew) newTemplate.setCreatedBy(authMB.getLoggedUser());
        newTemplate.setUpdatedAt(new Date());
        reviewFacade.saveTemplate(newTemplate);
        newTemplate = new ReplyTemplate();
        loadData();
        FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO,
                isNew ? "Reply template added." : "Reply template updated.", null));
    }

    public void editTemplate(ReplyTemplate t) {
        newTemplate = t;
    }

    public void cancelEditTemplate() {
        newTemplate = new ReplyTemplate();
    }

    public void deleteTemplate(ReplyTemplate t) {
        reviewFacade.deleteTemplate(t.getTemplateId());
        if (newTemplate.getTemplateId() != null && newTemplate.getTemplateId().equals(t.getTemplateId())) {
            newTemplate = new ReplyTemplate();
        }
        loadData();
        FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Reply template deleted.", null));
    }

    public List<Review> getReviews() { return reviews; }
    public List<ReplyTemplate> getTemplates() { return templates; }
    public String getFilter() { return filter; }
    public Review getSelectedReview() { return selectedReview; }
    public String getReplyText() { return replyText; }
    public void setReplyText(String replyText) { this.replyText = replyText; }
    public Integer getSelectedTemplateId() { return selectedTemplateId; }
    public void setSelectedTemplateId(Integer selectedTemplateId) { this.selectedTemplateId = selectedTemplateId; }
    public String getModerationReason() { return moderationReason; }
    public void setModerationReason(String moderationReason) { this.moderationReason = moderationReason; }
    public ReplyTemplate getNewTemplate() { return newTemplate; }
    public void setNewTemplate(ReplyTemplate newTemplate) { this.newTemplate = newTemplate; }
}
