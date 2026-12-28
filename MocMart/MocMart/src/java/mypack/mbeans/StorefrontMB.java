package mypack.mbeans;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.EJB;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import mypack.ebeans.*;
import mypack.sbeans.*;
import mypack.utils.SecurityUtil;

@Named("storeMB")
@ViewScoped
public class StorefrontMB implements Serializable {
    private static final long serialVersionUID = 1L;

    @EJB private ProductFacadeLocal productFacade;
    @EJB private CategoryFacadeLocal categoryFacade;
    @EJB private BrandFacadeLocal brandFacade;
    @EJB private BannerFacadeLocal bannerFacade;
    @EJB private WishlistFacadeLocal wishlistFacade;
    @EJB private ReviewFacadeLocal reviewFacade;
    @EJB private NewsFacadeLocal newsFacade;
    @Inject private AuthMB authMB;

    private List<Banner> activeBanners;
    private List<Category> categories;
    private List<Brand> brands;
    private List<Product> allMatchingProducts;

    // Shop filters & pagination
    private String keyword;
    private Integer categoryId;
    private Integer brandId;
    private String priceRange; // UNDER_250, 250_500, OVER_500
    private String sortBy = "POPULAR";
    private int page = 1;
    private final int pageSize = 6;

    // Product detail
    private Product detailProduct;
    private List<Review> productReviews;
    private List<Product> relatedProducts;
    private int detailQty = 1;

    // News
    private String newsKeyword;
    private List<News> newsList;
    private News detailNews;
    private List<Product> newsLinkedProducts;

    @PostConstruct
    public void init() {
        categories = categoryFacade.findAll();
        brands = brandFacade.findAll();
        activeBanners = bannerFacade.findActiveVisibleBanners();

        Map<String, String> params = FacesContext.getCurrentInstance().getExternalContext().getRequestParameterMap();
        if (params.get("cat") != null && !params.get("cat").isBlank()) {
            try { categoryId = Integer.valueOf(params.get("cat")); } catch (NumberFormatException ignored) {}
        }
        if (params.get("q") != null) {
            keyword = params.get("q");
        }
        if (params.get("id") != null && !params.get("id").isBlank()) {
            try {
                Integer pid = Integer.valueOf(params.get("id"));
                detailProduct = productFacade.find(pid);
                if (detailProduct != null) {
                    productReviews = reviewFacade.findApprovedByProduct(pid);
                    relatedProducts = productFacade.findRelatedProducts(detailProduct.getCategory().getCategoryId(), pid, 4);
                }
            } catch (NumberFormatException ignored) {}
        }
        if (params.get("newsId") != null && !params.get("newsId").isBlank()) {
            try {
                Integer nid = Integer.valueOf(params.get("newsId"));
                detailNews = newsFacade.viewPublishedDetail(nid);
                if (detailNews != null) {
                    newsLinkedProducts = newsFacade.getLinkedProducts(nid);
                }
            } catch (NumberFormatException ignored) {}
        }
        applyShopFilter();
        searchNews();
    }

    public void applyShopFilter() {
        allMatchingProducts = productFacade.searchStorefront(keyword, categoryId, brandId, priceRange, sortBy);
        if ("RATING".equals(sortBy)) {
            allMatchingProducts.sort(Comparator.comparingDouble((Product p) -> productFacade.getAverageRating(p.getProductId())).reversed());
        } else if ("POPULAR".equals(sortBy)) {
            allMatchingProducts.sort(Comparator.comparingLong((Product p) -> productFacade.getSoldQuantity(p.getProductId())).reversed());
        }
        page = 1;
    }

    public void resetFilters() {
        keyword = null;
        categoryId = null;
        brandId = null;
        priceRange = null;
        sortBy = "POPULAR";
        applyShopFilter();
    }

    public List<Product> getPagedProducts() {
        if (allMatchingProducts == null) return List.of();
        int from = (page - 1) * pageSize;
        if (from >= allMatchingProducts.size()) return List.of();
        int to = Math.min(from + pageSize, allMatchingProducts.size());
        return allMatchingProducts.subList(from, to);
    }

    public int getTotalPages() {
        if (allMatchingProducts == null || allMatchingProducts.isEmpty()) return 1;
        return (int) Math.ceil((double) allMatchingProducts.size() / pageSize);
    }

    public int getMatchingProductCount() {
        return allMatchingProducts == null ? 0 : allMatchingProducts.size();
    }

    public List<Integer> getPageNumbers() {
        List<Integer> pageNumbers = new ArrayList<>();
        for (int pageNumber = 1; pageNumber <= getTotalPages(); pageNumber++) {
            pageNumbers.add(pageNumber);
        }
        return pageNumbers;
    }

    public void goToPage(int targetPage) {
        if (targetPage >= 1 && targetPage <= getTotalPages()) {
            page = targetPage;
        }
    }

    public void nextPage() { if (page < getTotalPages()) page++; }
    public void prevPage() { if (page > 1) page--; }

    public List<Product> getFeaturedProducts() {
        List<Product> active = productFacade.findActiveProducts();
        return active.size() > 8 ? active.subList(0, 8) : active;
    }

    public List<Product> getNewArrivals() {
        List<Product> active = new ArrayList<>(productFacade.findActiveProducts());
        active.sort((a, b) -> {
            if (b.getCreatedAt() == null || a.getCreatedAt() == null) return 0;
            return b.getCreatedAt().compareTo(a.getCreatedAt());
        });
        return active.size() > 4 ? active.subList(0, 4) : active;
    }

    public String toggleWishlist(Integer productId) {
        if (!authMB.isLoggedIn()) return "/login.xhtml?faces-redirect=true";
        boolean added = wishlistFacade.toggleWishlist(authMB.getLoggedUser().getUserId(), productId);
        FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO,
                added ? "Saved to your Wishlist." : "Removed from your Wishlist.", null));
        return null;
    }

    public boolean isWishlisted(Integer productId) {
        if (!authMB.isLoggedIn()) return false;
        return wishlistFacade.isWishlisted(authMB.getLoggedUser().getUserId(), productId);
    }

    public List<Wishlist> getMyWishlist() {
        if (!authMB.isLoggedIn()) return List.of();
        List<Wishlist> list = wishlistFacade.findByUser(authMB.getLoggedUser().getUserId());
        list.removeIf(w -> w.getProduct() == null || !Boolean.TRUE.equals(w.getProduct().getActive()));
        return list;
    }

    public void searchNews() {
        newsList = newsFacade.findPublished(newsKeyword);
    }

    public double getAvgRating(Integer productId) { return productFacade.getAverageRating(productId); }
    public long getReviewCount(Integer productId) { return productFacade.getApprovedReviewCount(productId); }
    public long getSoldQty(Integer productId) { return productFacade.getSoldQuantity(productId); }
    public String formatVnd(BigDecimal v) { return SecurityUtil.formatVnd(v); }
    public String resolveImageUrl(String imageUrl) {
        String contextPath = FacesContext.getCurrentInstance().getExternalContext().getRequestContextPath();
        return SecurityUtil.resolveImageUrl(contextPath, imageUrl);
    }

    public String resolveBannerLinkUrl(String linkUrl) {
        String contextPath = FacesContext.getCurrentInstance().getExternalContext().getRequestContextPath();
        if (linkUrl == null || linkUrl.isBlank()) return contextPath + "/shop.xhtml";

        String link = linkUrl.trim();
        if (link.regionMatches(true, 0, "http://", 0, 7)
                || link.regionMatches(true, 0, "https://", 0, 8)) {
            return link;
        }
        return contextPath + (link.startsWith("/") ? link : "/" + link);
    }

    // Getters & Setters
    public List<Banner> getActiveBanners() { return activeBanners; }
    public List<Banner> getLatestBanners() {
        if (activeBanners == null) return List.of();
        List<Banner> sorted = new ArrayList<>(activeBanners);
        sorted.removeIf(b -> b.getImageUrl() == null || b.getImageUrl().isBlank());
        sorted.sort(Comparator
                .comparing(Banner::getCreatedAt, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(Banner::getBannerId)
                .reversed());
        return sorted.size() > 4 ? new ArrayList<>(sorted.subList(0, 4)) : sorted;
    }
    public List<Category> getCategories() { return categories; }
    public List<Brand> getBrands() { return brands; }
    public List<Product> getAllMatchingProducts() { return allMatchingProducts; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public Integer getCategoryId() { return categoryId; }
    public void setCategoryId(Integer categoryId) { this.categoryId = categoryId; }
    public Integer getBrandId() { return brandId; }
    public void setBrandId(Integer brandId) { this.brandId = brandId; }
    public String getPriceRange() { return priceRange; }
    public void setPriceRange(String priceRange) { this.priceRange = priceRange; }
    public String getSortBy() { return sortBy; }
    public void setSortBy(String sortBy) { this.sortBy = sortBy; }
    public int getPage() { return page; }
    public Product getDetailProduct() { return detailProduct; }
    public List<Review> getProductReviews() { return productReviews; }
    public List<Product> getRelatedProducts() { return relatedProducts; }
    public int getDetailQty() { return detailQty; }
    public void setDetailQty(int detailQty) { this.detailQty = detailQty; }
    public String getNewsKeyword() { return newsKeyword; }
    public void setNewsKeyword(String newsKeyword) { this.newsKeyword = newsKeyword; }
    public List<News> getNewsList() { return newsList; }
    public News getDetailNews() { return detailNews; }
    public List<Product> getNewsLinkedProducts() { return newsLinkedProducts; }
}
