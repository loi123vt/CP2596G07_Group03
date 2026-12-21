package mypack.mbeans;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.EJB;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Named;
import java.io.Serializable;
import java.util.List;
import java.util.Locale;
import mypack.ebeans.Brand;
import mypack.ebeans.Category;
import mypack.sbeans.BrandFacadeLocal;
import mypack.sbeans.CategoryFacadeLocal;

@Named("catalogAdminMB")
@ViewScoped
public class CatalogAdminMB implements Serializable {
    private static final long serialVersionUID = 1L;

    @EJB private BrandFacadeLocal brandFacade;
    @EJB private CategoryFacadeLocal categoryFacade;

    private List<Brand> brands;
    private List<Category> categories;

    private Brand formBrand = new Brand();
    private Category formCategory = new Category();
    private String searchBrand;
    private String searchCategory;

    @PostConstruct
    public void init() {
        loadAll();
    }

    public void loadAll() {
        brands = brandFacade.findAll();
        if (searchBrand != null && !searchBrand.isBlank()) {
            String kw = searchBrand.trim().toLowerCase(Locale.ROOT);
            brands.removeIf(b -> b.getBrandName() == null || !b.getBrandName().toLowerCase(Locale.ROOT).contains(kw));
        }
        categories = categoryFacade.findAll();
        if (searchCategory != null && !searchCategory.isBlank()) {
            String kw = searchCategory.trim().toLowerCase(Locale.ROOT);
            categories.removeIf(c -> c.getCategoryName() == null || !c.getCategoryName().toLowerCase(Locale.ROOT).contains(kw));
        }
    }

    public void editBrand(Brand b) { formBrand = b; }
    public void resetBrand() { formBrand = new Brand(); }

    public void saveBrand() {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (formBrand.getBrandName() == null || formBrand.getBrandName().isBlank()) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Brand name cannot be empty.", null));
            return;
        }
        Brand dup = brandFacade.findByNameExcluding(formBrand.getBrandName().trim(), formBrand.getBrandId());
        if (dup != null) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Brand name already exists.", null));
            return;
        }
        formBrand.setBrandName(formBrand.getBrandName().trim());
        if (formBrand.getBrandId() == null) brandFacade.create(formBrand);
        else brandFacade.edit(formBrand);
        formBrand = new Brand();
        loadAll();
        fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Brand saved successfully.", null));
    }

    public void deleteBrand(Brand b) {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (brandFacade.countProducts(b.getBrandId()) > 0) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Cannot delete brand that still has products.", null));
            return;
        }
        brandFacade.remove(b);
        loadAll();
        fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Brand deleted.", null));
    }

    public long countBrandProducts(Integer brandId) { return brandFacade.countProducts(brandId); }

    public void editCategory(Category c) { formCategory = c; }
    public void resetCategory() { formCategory = new Category(); }

    public void saveCategory() {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (formCategory.getCategoryName() == null || formCategory.getCategoryName().isBlank()) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Category name cannot be empty.", null));
            return;
        }
        Category dup = categoryFacade.findByNameExcluding(formCategory.getCategoryName().trim(), formCategory.getCategoryId());
        if (dup != null) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Category name already exists.", null));
            return;
        }
        formCategory.setCategoryName(formCategory.getCategoryName().trim());
        if (formCategory.getCategoryId() == null) categoryFacade.create(formCategory);
        else categoryFacade.edit(formCategory);
        formCategory = new Category();
        loadAll();
        fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Category saved successfully.", null));
    }

    public void deleteCategory(Category c) {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (categoryFacade.countProducts(c.getCategoryId()) > 0) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Cannot delete category that still has products.", null));
            return;
        }
        categoryFacade.remove(c);
        loadAll();
        fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Category deleted.", null));
    }

    public long countCategoryProducts(Integer catId) { return categoryFacade.countProducts(catId); }

    public List<Brand> getBrands() { return brands; }
    public List<Category> getCategories() { return categories; }
    public Brand getFormBrand() { return formBrand; }
    public void setFormBrand(Brand formBrand) { this.formBrand = formBrand; }
    public Category getFormCategory() { return formCategory; }
    public void setFormCategory(Category formCategory) { this.formCategory = formCategory; }
    public String getSearchBrand() { return searchBrand; }
    public void setSearchBrand(String searchBrand) { this.searchBrand = searchBrand; }
    public String getSearchCategory() { return searchCategory; }
    public void setSearchCategory(String searchCategory) { this.searchCategory = searchCategory; }
}
