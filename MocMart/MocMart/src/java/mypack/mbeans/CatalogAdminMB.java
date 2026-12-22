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
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.Set;
import mypack.ebeans.Product;
import mypack.ebeans.Brand;
import mypack.ebeans.Category;
import mypack.sbeans.BrandFacadeLocal;
import mypack.sbeans.CategoryFacadeLocal;
import mypack.sbeans.ProductFacadeLocal;

@Named("catalogAdminMB")
@ViewScoped
public class CatalogAdminMB implements Serializable {
    private static final long serialVersionUID = 1L;

    @EJB private BrandFacadeLocal brandFacade;
    @EJB private CategoryFacadeLocal categoryFacade;
    @EJB private ProductFacadeLocal productFacade;

    private List<Brand> brands;
    private List<Category> categories;

    private Brand formBrand = new Brand();
    private Category formCategory = new Category();
    private String searchBrand;
    private String searchCategory;
    private String reportPeriod = "30D";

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

    public String getReportPeriod() { return reportPeriod; }
    public void setReportPeriod(String reportPeriod) { this.reportPeriod = reportPeriod; }

    public long getPeriodBrandCount() {
        Set<Integer> ids = new HashSet<>();
        for (Product product : productFacade.findAll()) {
            if (matchesReportPeriod(product) && product.getBrand() != null) {
                ids.add(product.getBrand().getBrandId());
            }
        }
        return "ALL".equals(reportPeriod) ? (brands == null ? 0 : brands.size()) : ids.size();
    }

    public long getPeriodCategoryCount() {
        Set<Integer> ids = new HashSet<>();
        for (Product product : productFacade.findAll()) {
            if (matchesReportPeriod(product) && product.getCategory() != null) {
                ids.add(product.getCategory().getCategoryId());
            }
        }
        return "ALL".equals(reportPeriod) ? (categories == null ? 0 : categories.size()) : ids.size();
    }

    public long getPeriodBrandProductCount() {
        return productFacade.findAll().stream()
                .filter(this::matchesReportPeriod)
                .count();
    }

    public long getPeriodCategoryProductCount() {
        return productFacade.findAll().stream()
                .filter(this::matchesReportPeriod)
                .count();
    }

    public String getTopBrandName() {
        if (brands == null) return "—";
        Brand top = null;
        long topCount = -1;
        for (Brand brand : brands) {
            long count = productFacade.findAll().stream()
                    .filter(p -> p.getBrand() != null && p.getBrand().getBrandId().equals(brand.getBrandId()))
                    .filter(this::matchesReportPeriod)
                    .count();
            if (count > topCount) {
                top = brand;
                topCount = count;
            }
        }
        return topCount > 0 && top != null ? top.getBrandName() : "—";
    }

    public String getTopCategoryName() {
        if (categories == null) return "—";
        Category top = null;
        long topCount = -1;
        for (Category category : categories) {
            long count = productFacade.findAll().stream()
                    .filter(p -> p.getCategory() != null && p.getCategory().getCategoryId().equals(category.getCategoryId()))
                    .filter(this::matchesReportPeriod)
                    .count();
            if (count > topCount) {
                top = category;
                topCount = count;
            }
        }
        return topCount > 0 && top != null ? top.getCategoryName() : "—";
    }

    private boolean matchesReportPeriod(Product product) {
        if ("ALL".equals(reportPeriod)) return true;
        if (product.getCreatedAt() == null) return false;
        LocalDate created = product.getCreatedAt().toInstant().atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDate();
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        if ("TODAY".equals(reportPeriod)) return created.equals(today);
        if ("7D".equals(reportPeriod)) return !created.isBefore(today.minusDays(6));
        if ("30D".equals(reportPeriod)) return !created.isBefore(today.minusDays(29));
        if ("MONTH".equals(reportPeriod)) return created.getYear() == today.getYear() && created.getMonthValue() == today.getMonthValue();
        if ("YEAR".equals(reportPeriod)) return created.getYear() == today.getYear();
        return true;
    }

    public void editBrand(Brand b) {
        formBrand = new Brand();
        formBrand.setBrandId(b.getBrandId());
        formBrand.setBrandName(b.getBrandName());
    }
    public void resetBrand() { formBrand = new Brand(); }

    public void saveBrand() {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (formBrand.getBrandName() == null || formBrand.getBrandName().isBlank()) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Brand name cannot be empty.", null));
            return;
        }
        Brand dup = brandFacade.findByNameExcluding(formBrand.getBrandName().trim(), formBrand.getBrandId());
        if (dup != null) {
            if (formBrand.getBrandId() != null) {
                Brand original = brandFacade.find(formBrand.getBrandId());
                if (original != null) {
                    formBrand = new Brand();
                    formBrand.setBrandId(original.getBrandId());
                    formBrand.setBrandName(original.getBrandName());
                }
            }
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

    public void editCategory(Category c) {
        formCategory = new Category();
        formCategory.setCategoryId(c.getCategoryId());
        formCategory.setCategoryName(c.getCategoryName());
    }
    public void resetCategory() { formCategory = new Category(); }

    public void saveCategory() {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (formCategory.getCategoryName() == null || formCategory.getCategoryName().isBlank()) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Category name cannot be empty.", null));
            return;
        }
        Category dup = categoryFacade.findByNameExcluding(formCategory.getCategoryName().trim(), formCategory.getCategoryId());
        if (dup != null) {
            if (formCategory.getCategoryId() != null) {
                Category original = categoryFacade.find(formCategory.getCategoryId());
                if (original != null) {
                    formCategory = new Category();
                    formCategory.setCategoryId(original.getCategoryId());
                    formCategory.setCategoryName(original.getCategoryName());
                }
            }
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
