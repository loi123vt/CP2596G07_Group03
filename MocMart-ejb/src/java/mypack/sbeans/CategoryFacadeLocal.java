package mypack.sbeans;

import jakarta.ejb.Local;
import java.util.List;
import mypack.ebeans.Category;

@Local
public interface CategoryFacadeLocal {
    void create(Category category);
    void edit(Category category);
    void remove(Category category);
    Category find(Object id);
    List<Category> findAll();
    Category findByName(String name);
    Category findByNameExcluding(String name, Integer categoryId);
    long countProducts(Integer categoryId);
}
