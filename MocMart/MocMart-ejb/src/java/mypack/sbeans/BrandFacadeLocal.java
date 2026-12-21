package mypack.sbeans;

import jakarta.ejb.Local;
import java.util.List;
import mypack.ebeans.Brand;

@Local
public interface BrandFacadeLocal {
    void create(Brand brand);
    void edit(Brand brand);
    void remove(Brand brand);
    Brand find(Object id);
    List<Brand> findAll();
    Brand findByName(String name);
    Brand findByNameExcluding(String name, Integer brandId);
    long countProducts(Integer brandId);
}
