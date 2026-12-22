package mypack.mbeans;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.EJB;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Named;
import jakarta.servlet.ServletContext;
import jakarta.servlet.http.Part;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import mypack.ebeans.Brand;
import mypack.ebeans.Category;
import mypack.ebeans.Product;
import mypack.sbeans.BrandFacadeLocal;
import mypack.sbeans.CategoryFacadeLocal;
import mypack.sbeans.ProductFacadeLocal;
import mypack.utils.SecurityUtil;

@Named("productAdminMB")
@ViewScoped
public class ProductAdminMB implements Serializable {
    private static final long serialVersionUID = 1L;

    @EJB private ProductFacadeLocal productFacade;
    @EJB private CategoryFacadeLocal categoryFacade;
    @EJB private BrandFacadeLocal brandFacade;

    private List<Product> products;
    private List<Category> categories;
    private List<Brand> brands;

    private String keyword;
    private Integer filterCategoryId;
    private Integer filterBrandId;
    private String stockFilter;
    private String reportPeriod = "30D";
    private int page = 1;
    private final int pageSize = 10;

    private Product formProduct = new Product();
    private Integer selectedCategoryId;
    private Integer selectedBrandId;
    private Part imagePart;

    // Quick-add Brand / Category triggered when AI Auto-Fill returns brandId=null or categoryId=null
    private String quickBrandName;
    private String quickCategoryName;

    @PostConstruct
    public void init() {
        categories = categoryFacade.findAll();
        brands = brandFacade.findAll();
        String idParam = FacesContext.getCurrentInstance().getExternalContext().getRequestParameterMap().get("id");
        if (idParam != null && !idParam.isBlank()) {
            try {
                Product p = productFacade.find(Integer.valueOf(idParam));
                if (p != null) {
                    formProduct = copyProduct(p);
                    selectedCategoryId = (p.getCategory() != null) ? p.getCategory().getCategoryId() : null;
                    selectedBrandId = (p.getBrand() != null) ? p.getBrand().getBrandId() : null;
                }
            } catch (NumberFormatException ignored) {}
        }
        if (formProduct.getActive() == null) formProduct.setActive(true);
        if (formProduct.getQuantity() == null) formProduct.setQuantity(0);
        if (formProduct.getUnitCost() == null) formProduct.setUnitCost(BigDecimal.ZERO);
        search();
    }

    private Product copyProduct(Product source) {
        Product copy = new Product();
        copy.setProductId(source.getProductId());
        copy.setCategory(source.getCategory());
        copy.setBrand(source.getBrand());
        copy.setProductName(source.getProductName());
        copy.setUnit(source.getUnit());
        copy.setQuantity(source.getQuantity());
        copy.setUnitCost(source.getUnitCost());
        copy.setTotalAmount(source.getTotalAmount());
        copy.setDescription(source.getDescription());
        copy.setImageUrl(source.getImageUrl());
        copy.setActive(source.getActive());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setPromoType(source.getPromoType());
        copy.setDiscountPercent(source.getDiscountPercent());
        copy.setPromoStart(source.getPromoStart());
        copy.setPromoEnd(source.getPromoEnd());
        return copy;
    }

    public void search() {
        products = productFacade.searchAdmin(keyword, filterCategoryId, filterBrandId, null, stockFilter);
        page = 1;
    }

    public List<Product> getPagedProducts() {
        if (products == null) return List.of();
        int from = (page - 1) * pageSize;
        if (from >= products.size()) return List.of();
        return products.subList(from, Math.min(from + pageSize, products.size()));
    }

    public int getTotalPages() {
        if (products == null || products.isEmpty()) return 1;
        return (int) Math.ceil((double) products.size() / pageSize);
    }

    public void nextPage() { if (page < getTotalPages()) page++; }
    public void prevPage() { if (page > 1) page--; }

    public String getReportPeriod() { return reportPeriod; }
    public void setReportPeriod(String reportPeriod) { this.reportPeriod = reportPeriod; }

    public long getPeriodProductCount() {
        if (products == null) return 0;
        return products.stream().filter(this::matchesReportPeriod).count();
    }

    public long getPeriodInventoryUnits() {
        if (products == null) return 0;
        return products.stream().filter(this::matchesReportPeriod)
                .mapToLong(Product::getQuantity).sum();
    }

    private boolean matchesReportPeriod(Product product) {
        if ("ALL".equals(reportPeriod)) return true;
        if (product.getCreatedAt() == null) return false;
        LocalDate created = product.getCreatedAt().toInstant()
                .atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDate();
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        if ("TODAY".equals(reportPeriod)) return created.equals(today);
        if ("7D".equals(reportPeriod)) return !created.isBefore(today.minusDays(6));
        if ("30D".equals(reportPeriod)) return !created.isBefore(today.minusDays(29));
        if ("MONTH".equals(reportPeriod)) return created.getYear() == today.getYear() && created.getMonthValue() == today.getMonthValue();
        if ("YEAR".equals(reportPeriod)) return created.getYear() == today.getYear();
        return true;
    }

    public long getLowStockCount() {
        return products == null ? 0 : products.stream().filter(Product::isLowStock).count();
    }

    public long getOutOfStockCount() {
        return products == null ? 0 : products.stream().filter(Product::isOutOfStock).count();
    }

    public void quickCreateBrand() {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (quickBrandName == null || quickBrandName.isBlank()) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Brand name cannot be empty.", null));
            return;
        }
        Brand existing = brandFacade.findByName(quickBrandName.trim());
        if (existing != null) {
            selectedBrandId = existing.getBrandId();
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Existing brand selected.", null));
        } else {
            Brand b = new Brand();
            b.setBrandName(quickBrandName.trim());
            brandFacade.create(b);
            brands = brandFacade.findAll();
            selectedBrandId = b.getBrandId();
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Brand added and selected.", null));
        }
        quickBrandName = "";
    }

    public void quickCreateCategory() {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (quickCategoryName == null || quickCategoryName.isBlank()) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Category name cannot be empty.", null));
            return;
        }
        Category existing = categoryFacade.findByName(quickCategoryName.trim());
        if (existing != null) {
            selectedCategoryId = existing.getCategoryId();
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Existing category selected.", null));
        } else {
            Category c = new Category();
            c.setCategoryName(quickCategoryName.trim());
            categoryFacade.create(c);
            categories = categoryFacade.findAll();
            selectedCategoryId = c.getCategoryId();
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Category added and selected.", null));
        }
        quickCategoryName = "";
    }

    public String saveProduct() {
        FacesContext fc = FacesContext.getCurrentInstance();
        try {
            String productName = formProduct.getProductName() == null ? "" : formProduct.getProductName().trim();
            if (productName.isEmpty()) {
                fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Product name cannot be empty.", null));
                return null;
            }
            Product duplicate = productFacade.findByNameExcluding(productName, formProduct.getProductId());
            if (duplicate != null) {
                if (formProduct.getProductId() != null) {
                    Product original = productFacade.find(formProduct.getProductId());
                    if (original != null) {
                        formProduct = copyProduct(original);
                        selectedCategoryId = original.getCategory() != null ? original.getCategory().getCategoryId() : null;
                        selectedBrandId = original.getBrand() != null ? original.getBrand().getBrandId() : null;
                    }
                }
                fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR,
                        "A product with this name already exists (names are case-insensitive).", null));
                return null;
            }
            formProduct.setProductName(productName);
            if (formProduct.getUnitCost() == null || formProduct.getUnitCost().compareTo(BigDecimal.ZERO) < 0
                    || formProduct.getQuantity() == null || formProduct.getQuantity() < 0) {
                fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Price and Stock cannot be negative.", null));
                return null;
            }
            Category cat = selectedCategoryId != null ? categoryFacade.find(selectedCategoryId) : null;
            Brand br = selectedBrandId != null ? brandFacade.find(selectedBrandId) : null;
            if (cat == null || br == null) {
                fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Please select both Category and Brand.", null));
                return null;
            }
            formProduct.setCategory(cat);
            formProduct.setBrand(br);

            String promoType = formProduct.getPromoType();
            if (promoType == null || "NONE".equals(promoType) || promoType.isBlank()) {
                formProduct.setPromoType(null);
                formProduct.setDiscountPercent(null);
                formProduct.setPromoStart(null);
                formProduct.setPromoEnd(null);
            } else {
                if (!"DISCOUNT".equals(promoType) && !"BUY1GET1".equals(promoType)) {
                    fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Invalid promotion type.", null));
                    return null;
                }
                if (formProduct.getPromoStart() == null || formProduct.getPromoEnd() == null) {
                    fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Select both promotion start and end dates.", null));
                    return null;
                }
                LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
                LocalDate startDate = toLocalDate(formProduct.getPromoStart());
                LocalDate endDate = toLocalDate(formProduct.getPromoEnd());
                if (startDate.isBefore(today)) {
                    fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Promotion start date cannot be in the past.", null));
                    return null;
                }
                if (endDate.isBefore(startDate)) {
                    fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Promotion end date must be on or after the start date.", null));
                    return null;
                }
                if ("DISCOUNT".equals(promoType)) {
                    Integer discount = formProduct.getDiscountPercent();
                    if (discount == null || discount < 1 || discount > 100) {
                        fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Discount must be between 1% and 100%.", null));
                        return null;
                    }
                } else {
                    formProduct.setDiscountPercent(null);
                }
            }

            if (imagePart != null && imagePart.getSize() > 0) {
                ServletContext ctx = (ServletContext) fc.getExternalContext().getContext();
                formProduct.setImageUrl(SecurityUtil.saveUploadedImage(imagePart, ctx, "products"));
            }

            boolean creating = formProduct.getProductId() == null;
            if (creating) {
                productFacade.create(formProduct);
            } else {
                productFacade.edit(formProduct);
            }
            imagePart = null;
            fc.getExternalContext().getFlash().setKeepMessages(true);
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO,
                    creating ? "Product added successfully." : "Product updated successfully.", null));
            return "/admin/product.xhtml?faces-redirect=true";
        } catch (Exception e) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, e.getMessage(), null));
            return null;
        }
    }

    private static LocalDate toLocalDate(java.util.Date value) {
        if (value instanceof java.sql.Date sqlDate) return sqlDate.toLocalDate();
        return value.toInstant().atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDate();
    }

    public String getMinPromoDate() {
        return LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).toString();
    }

    public void toggleActive(Product p) {
        p.setActive(!Boolean.TRUE.equals(p.getActive()));
        productFacade.edit(p);
        search();
        FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO,
                p.getActive() ? "Product is now visible." : "Product is now hidden.", null));
    }

    public void deleteOrHide(Product p) {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (productFacade.canDeleteProduct(p.getProductId())) {
            productFacade.deleteProductCleanly(p.getProductId());
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Product deleted cleanly.", null));
        } else {
            p.setActive(false);
            productFacade.edit(p);
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_WARN,
                    "Product is referenced in orders/reviews — hidden instead of deleted.", null));
        }
        search();
    }

    public boolean isEditMode() { return formProduct != null && formProduct.getProductId() != null; }
    public String formatVnd(BigDecimal v) { return SecurityUtil.formatVnd(v); }

    public List<Product> getProducts() { return products; }
    public List<Category> getCategories() { return categories; }
    public List<Brand> getBrands() { return brands; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public Integer getFilterCategoryId() { return filterCategoryId; }
    public void setFilterCategoryId(Integer filterCategoryId) { this.filterCategoryId = filterCategoryId; }
    public Integer getFilterBrandId() { return filterBrandId; }
    public void setFilterBrandId(Integer filterBrandId) { this.filterBrandId = filterBrandId; }
    public String getStockFilter() { return stockFilter; }
    public void setStockFilter(String stockFilter) { this.stockFilter = stockFilter; }
    public int getPage() { return page; }
    public Product getFormProduct() { return formProduct; }
    public void setFormProduct(Product formProduct) { this.formProduct = formProduct; }
    public Integer getSelectedCategoryId() { return selectedCategoryId; }
    public void setSelectedCategoryId(Integer selectedCategoryId) { this.selectedCategoryId = selectedCategoryId; }
    public Integer getSelectedBrandId() { return selectedBrandId; }
    public void setSelectedBrandId(Integer selectedBrandId) { this.selectedBrandId = selectedBrandId; }
    public Part getImagePart() { return imagePart; }
    public void setImagePart(Part imagePart) { this.imagePart = imagePart; }
    public String getQuickBrandName() { return quickBrandName; }
    public void setQuickBrandName(String quickBrandName) { this.quickBrandName = quickBrandName; }
    public String getQuickCategoryName() { return quickCategoryName; }
    public void setQuickCategoryName(String quickCategoryName) { this.quickCategoryName = quickCategoryName; }
}
