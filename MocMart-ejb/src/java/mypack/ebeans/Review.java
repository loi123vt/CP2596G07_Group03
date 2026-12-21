package mypack.ebeans;

import jakarta.persistence.*;
import java.io.Serializable;
import java.util.Date;

@Entity
@Table(name = "Review", uniqueConstraints = @UniqueConstraint(columnNames = {"OrderID", "ProductID"}))
public class Review implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ReviewID")
    private Integer reviewId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "OrderID", referencedColumnName = "OrderID")
    private Order order;

    @ManyToOne(optional = false)
    @JoinColumn(name = "ProductID", referencedColumnName = "ProductID")
    private Product product;

    @ManyToOne(optional = false)
    @JoinColumn(name = "UserID", referencedColumnName = "UserID")
    private User user;

    @ManyToOne
    @JoinColumn(name = "ModeratedBy", referencedColumnName = "UserID")
    private User moderatedBy;

    @ManyToOne
    @JoinColumn(name = "RepliedBy", referencedColumnName = "UserID")
    private User repliedBy;

    @ManyToOne
    @JoinColumn(name = "TemplateID", referencedColumnName = "TemplateID")
    private ReplyTemplate template;

    @Column(name = "Rating", nullable = false)
    private Integer rating;

    @Column(name = "Comment", length = 500)
    private String comment;

    @Column(name = "QuickTags", length = 200)
    private String quickTags;

    @Column(name = "Status", nullable = false, length = 10)
    private String status = "APPROVED"; // PENDING, APPROVED, REJECTED

    @Column(name = "CreatedAt", nullable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @Column(name = "ModeratedAt")
    @Temporal(TemporalType.TIMESTAMP)
    private Date moderatedAt;

    @Column(name = "ModerationReason", length = 200)
    private String moderationReason;

    @Column(name = "ReplyContent", length = 500)
    private String replyContent;

    @Column(name = "RepliedAt")
    @Temporal(TemporalType.TIMESTAMP)
    private Date repliedAt;

    public Review() {}
    public Integer getReviewId() { return reviewId; }
    public void setReviewId(Integer reviewId) { this.reviewId = reviewId; }
    public Order getOrder() { return order; }
    public void setOrder(Order order) { this.order = order; }
    public Product getProduct() { return product; }
    public void setProduct(Product product) { this.product = product; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public User getModeratedBy() { return moderatedBy; }
    public void setModeratedBy(User moderatedBy) { this.moderatedBy = moderatedBy; }
    public User getRepliedBy() { return repliedBy; }
    public void setRepliedBy(User repliedBy) { this.repliedBy = repliedBy; }
    public ReplyTemplate getTemplate() { return template; }
    public void setTemplate(ReplyTemplate template) { this.template = template; }
    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public String getQuickTags() { return quickTags; }
    public void setQuickTags(String quickTags) { this.quickTags = quickTags; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }
    public Date getModeratedAt() { return moderatedAt; }
    public void setModeratedAt(Date moderatedAt) { this.moderatedAt = moderatedAt; }
    public String getModerationReason() { return moderationReason; }
    public void setModerationReason(String moderationReason) { this.moderationReason = moderationReason; }
    public String getReplyContent() { return replyContent; }
    public void setReplyContent(String replyContent) { this.replyContent = replyContent; }
    public Date getRepliedAt() { return repliedAt; }
    public void setRepliedAt(Date repliedAt) { this.repliedAt = repliedAt; }
}
