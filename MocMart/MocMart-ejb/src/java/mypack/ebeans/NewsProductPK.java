package mypack.ebeans;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class NewsProductPK implements Serializable {
    @Column(name = "NewsID")
    private Integer newsId;

    @Column(name = "ProductID")
    private Integer productId;

    public NewsProductPK() {}
    public NewsProductPK(Integer newsId, Integer productId) {
        this.newsId = newsId;
        this.productId = productId;
    }

    public Integer getNewsId() { return newsId; }
    public void setNewsId(Integer newsId) { this.newsId = newsId; }
    public Integer getProductId() { return productId; }
    public void setProductId(Integer productId) { this.productId = productId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof NewsProductPK that)) return false;
        return Objects.equals(newsId, that.newsId) && Objects.equals(productId, that.productId);
    }

    @Override
    public int hashCode() { return Objects.hash(newsId, productId); }
}
