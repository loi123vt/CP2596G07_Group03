package mypack.sbeans;

import jakarta.ejb.Local;
import java.util.List;
import mypack.ebeans.Banner;

@Local
public interface BannerFacadeLocal {
    void create(Banner b);
    void edit(Banner b);
    void remove(Banner b);
    Banner find(Object id);
    List<Banner> findAll();
    List<Banner> findActiveVisibleBanners();
}
