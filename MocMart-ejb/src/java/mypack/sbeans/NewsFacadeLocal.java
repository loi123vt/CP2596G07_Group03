package mypack.sbeans;

import jakarta.ejb.Local;
import java.util.List;
import mypack.ebeans.News;
import mypack.ebeans.Product;

@Local
public interface NewsFacadeLocal {
    void create(News n);
    void edit(News n);
    void remove(News n);
    News find(Object id);
    List<News> findAll();
    List<News> findPublished(String keyword);
    News viewPublishedDetail(Integer newsId);
    List<Product> getLinkedProducts(Integer newsId);
    void syncLinkedProducts(Integer newsId, List<Integer> productIds);
}
