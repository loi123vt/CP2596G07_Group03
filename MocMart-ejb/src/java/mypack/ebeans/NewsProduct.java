package mypack.ebeans;

import jakarta.persistence.*;
import java.io.Serializable;

@Entity
@Table(name = "NewsProduct")
public class NewsProduct implements Serializable {
    private static final long serialVersionUID = 1L;

    @EmbeddedId
    private NewsProductPK id;

    @ManyToOne(optional = false)
    @MapsId("newsId")
    @JoinColumn(name = "NewsID")
    private News news;

    @ManyToOne(optional = false)
    @MapsId("productId")
    @JoinColumn(name = "ProductID")
    private Product product;

    public NewsProduct() {}
    public NewsProduct(News news, Product product) {
        this.news = news;
        this.product = product;
        this.id = new NewsProductPK(news.getNewsId(), product.getProductId());
    }

    public NewsProductPK getId() { return id; }
    public void setId(NewsProductPK id) { this.id = id; }
    public News getNews() { return news; }
    public void setNews(News news) { this.news = news; }
    public Product getProduct() { return product; }
    public void setProduct(Product product) { this.product = product; }
}
