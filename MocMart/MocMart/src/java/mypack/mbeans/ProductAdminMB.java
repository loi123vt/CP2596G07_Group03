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
import java.time.format.DateTimeParseException;
import java.util.List;
import mypack.ebeans.Brand;
import mypack.ebeans.Category;
import mypack.ebeans.Product;
import mypack.ebeans.ProductPromotion;
import mypack.sbeans.BrandFacadeLocal;
import mypack.sbeans.CategoryFacadeLocal;
import mypack.sbeans.ProductFacadeLocal;
import mypack.sbeans.ProductPromotionFacadeLocal;
import mypack.utils.SecurityUtil;

@Named("productAdminMB")
@ViewScoped
public class ProductAdminMB implements Serializable {
    private static final long serialVersionUID = 1L;

    @EJB private ProductFacadeLocal productFacade;
    @EJB private CategoryFacadeLocal categoryFacade;
    @EJB private BrandFacadeLocal brandFacade;
    @EJB private ProductPromotionFacadeLocal promotionFacade;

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
    private List<ProductPromotion> campaigns = List.of();
    private String campaignType = "DISCOUNT";
    private Integer campaignDiscountPercent;
    private String campaignStart;
    private String campaignEnd;
    private String campaignError;

    @PostConstruct
    public void init() {
        categories = categoryFacade.findAll();
        brands = brandFacade.findAll();
        campaignType = "NONE";
        String idParam = FacesContext.getCurrentInstance().getExternalContext().getRequestParameterMap().get("id");
        if (idParam != null && !idParam.isBlank()) {
            try {
                Product p = productFacade.find(Integer.valueOf(idParam));
                if (p != null) {
                    campaignType = "DISCOUNT";
                    formProduct = copyProduct(p);
                    selectedCategoryId = (p.getCategory() != null) ? p.getCategory().getCategoryId() : null;
                    selectedBrandId = (p.getBrand() != null) ? p.getBrand().getBrandId() : null;
                    campaigns = promotionFacade.findByProductId(p.getProductId());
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

            boolean creating = formProduct.getProductId() == null;
            if (creating && !"NONE".equals(campaignType)) {
                String campaignValidation = validateCampaignDraft();
                if (campaignValidation != null) {
                    campaignError = campaignValidation;
                    return null;
                }
            }

            if (imagePart != null && imagePart.getSize() > 0) {
                ServletContext ctx = (ServletContext) fc.getExternalContext().getContext();
                formProduct.setImageUrl(SecurityUtil.saveUploadedImage(imagePart, ctx, "products"));
            }

            if (creating) {
                if (!"NONE".equals(campaignType)) {
                    productFacade.createWithPromotion(formProduct, campaignType,
                            campaignDiscountPercent, LocalDate.parse(campaignStart), LocalDate.parse(campaignEnd));
                } else {
                    productFacade.create(formProduct);
                }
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

    private String validateCampaignDraft() {
        if (!"DISCOUNT".equals(campaignType) && !"BUY1GET1".equals(campaignType)) {
            return "Select a valid campaign type.";
        }
        if (campaignStart == null || campaignStart.isBlank()
                || campaignEnd == null || campaignEnd.isBlank()) {
            return "Select both campaign start and end dates.";
        }
        try {
            LocalDate start = LocalDate.parse(campaignStart);
            LocalDate end = LocalDate.parse(campaignEnd);
            if (end.isBefore(start)) {
                return "Campaign end date must be on or after the start date.";
            }
            if (start.isBefore(LocalDate.parse(getMinCampaignStartDate()))) {
                return "Campaign start date must be after all active campaigns for this product.";
            }
        } catch (DateTimeParseException ex) {
            return "Enter valid campaign dates.";
        }
        if ("DISCOUNT".equals(campaignType)
                && (campaignDiscountPercent == null || campaignDiscountPercent < 1 || campaignDiscountPercent > 90)) {
            return "Discount must be between 1% and 90%.";
        }
        return null;
    }

    public void addCampaign() {
        campaignError = validateCampaignDraft();
        if (campaignError != null) return;
        try {
            promotionFacade.addCampaign(formProduct.getProductId(), campaignType,
                    campaignDiscountPercent, LocalDate.parse(campaignStart), LocalDate.parse(campaignEnd));
            campaignError = null;
            campaignDiscountPercent = null;
            campaignStart = null;
            campaignEnd = null;
            refreshCampaigns();
            FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(
                    FacesMessage.SEVERITY_INFO, "Campaign added successfully.", null));
        } catch (IllegalArgumentException ex) {
            campaignError = ex.getMessage();
        }
    }

    public String saveCampaignStatus(ProductPromotion campaign) {
        if (campaign == null || campaign.getPromoId() == null) {
            campaignError = "Could not identify the selected campaign.";
            return null;
        }
        boolean active = Boolean.TRUE.equals(campaign.getActive());
        try {
            promotionFacade.setCampaignActive(campaign.getPromoId(), active);
            campaignError = null;
            FacesContext facesContext = FacesContext.getCurrentInstance();
            facesContext.getExternalContext().getFlash().setKeepMessages(true);
            facesContext.addMessage(null, new FacesMessage(
                    FacesMessage.SEVERITY_INFO,
                    active ? "Campaign activated." : "Campaign deactivated.", null));
            return "/admin/product.xhtml?faces-redirect=true";
        } catch (IllegalArgumentException ex) {
            campaignError = ex.getMessage();
            refreshCampaigns();
            return null;
        }
    }

    private void refreshCampaigns() {
        if (formProduct != null && formProduct.getProductId() != null) {
            campaigns = promotionFacade.findByProductId(formProduct.getProductId());
        }
    }

    public String getMinPromoDate() {
        return LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).toString();
    }

    public String getMinCampaignStartDate() {
        LocalDate nextAvailableDate = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        for (ProductPromotion campaign : campaigns) {
            if (Boolean.TRUE.equals(campaign.getActive()) && campaign.getPromoEnd() != null
                    && !campaign.getPromoEnd().isBefore(nextAvailableDate)) {
                LocalDate afterCampaign = campaign.getPromoEnd().plusDays(1);
                if (afterCampaign.isAfter(nextAvailableDate)) {
                    nextAvailableDate = afterCampaign;
                }
            }
        }
        return nextAvailableDate.toString();
    }

    public List<ProductPromotion> getCampaigns() { return campaigns; }
    public String getCampaignType() { return campaignType; }
    public void setCampaignType(String campaignType) { this.campaignType = campaignType; }
    public Integer getCampaignDiscountPercent() { return campaignDiscountPercent; }
    public void setCampaignDiscountPercent(Integer campaignDiscountPercent) { this.campaignDiscountPercent = campaignDiscountPercent; }
    public String getCampaignStart() { return campaignStart; }
    public void setCampaignStart(String campaignStart) { this.campaignStart = campaignStart; }
    public String getCampaignEnd() { return campaignEnd; }
    public void setCampaignEnd(String campaignEnd) { this.campaignEnd = campaignEnd; }
    public String getCampaignError() { return campaignError; }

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
