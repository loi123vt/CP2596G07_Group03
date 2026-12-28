package mypack.mbeans;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.EJB;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.ServletContext;
import jakarta.servlet.http.Part;
import java.io.Serializable;
import java.net.URI;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import mypack.ebeans.Banner;
import mypack.ebeans.News;
import mypack.ebeans.Product;
import mypack.sbeans.BannerFacadeLocal;
import mypack.dto.NewsAiDraftDTO;
import mypack.sbeans.NewsAiBeanLocal;
import mypack.sbeans.NewsFacadeLocal;
import mypack.sbeans.ProductFacadeLocal;
import mypack.utils.SecurityUtil;

@Named("bannerNewsMB")
@ViewScoped
public class BannerNewsAdminMB implements Serializable {
    private static final long serialVersionUID = 1L;

    @EJB private BannerFacadeLocal bannerFacade;
    @EJB private NewsFacadeLocal newsFacade;
    @EJB private ProductFacadeLocal productFacade;
    @EJB private NewsAiBeanLocal newsAiBean;
    @Inject private AuthMB authMB;

    private List<Banner> banners;
    private Banner formBanner = new Banner();
    private Part bannerImagePart;
    private String destinationType = "SHOP";
    private Integer selectedNewsId;
    private Integer selectedProductId;
    private String customUrl;

    private List<News> newsList;
    private News formNews = new News();
    private Part newsThumbPart;
    private List<Product> allProducts;
    private List<Product> activeBannerProducts;
    private List<Integer> linkedProductIds = new ArrayList<>();
    private String aiNote;

    @PostConstruct
    public void init() {
        allProducts = productFacade.findAll();
        activeBannerProducts = productFacade.findActiveProducts();
        resetBanner();
        resetNews();
        loadAll();
    }

    public void loadAll() {
        banners = bannerFacade.findAll();
        newsList = newsFacade.findAll();
    }

    public void resetBanner() {
        formBanner = new Banner();
        formBanner.setActive(true);
        formBanner.setDisplayOrder(1);
        formBanner.setStartDate(new Date());
        destinationType = "SHOP";
        selectedNewsId = null;
        selectedProductId = null;
        customUrl = null;
    }

    public void editBanner(Banner b) {
        formBanner = b;
        selectDestinationFromLink(b.getLinkUrl());
    }

    public void saveBanner() {
        FacesContext fc = FacesContext.getCurrentInstance();
        String linkUrl = resolveSelectedLinkUrl();
        if (linkUrl == null) return;
        try {
            if (bannerImagePart != null && bannerImagePart.getSize() > 0) {
                ServletContext ctx = (ServletContext) fc.getExternalContext().getContext();
                formBanner.setImageUrl(SecurityUtil.saveUploadedImage(bannerImagePart, ctx, "banners"));
            }
            formBanner.setLinkUrl(linkUrl);
            if (formBanner.getBannerId() == null) {
                formBanner.setCreatedBy(authMB.getLoggedUser());
                bannerFacade.create(formBanner);
            } else {
                bannerFacade.edit(formBanner);
            }
            resetBanner();
            loadAll();
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Banner saved.", null));
        } catch (Exception e) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, e.getMessage(), null));
        }
    }

    private String resolveSelectedLinkUrl() {
        if ("SHOP".equals(destinationType)) return "shop.xhtml";
        if ("NEWS".equals(destinationType)) {
            boolean available = selectedNewsId != null && getPublishedNews().stream()
                    .anyMatch(news -> selectedNewsId.equals(news.getNewsId()));
            if (available) return "newsDetail.xhtml?newsId=" + selectedNewsId;
            addDestinationError("Choose a published article for this banner.");
            return null;
        }
        if ("PRODUCT".equals(destinationType)) {
            boolean available = selectedProductId != null && activeBannerProducts.stream()
                    .anyMatch(product -> selectedProductId.equals(product.getProductId()));
            if (available) return "productDetail.xhtml?id=" + selectedProductId;
            addDestinationError("Choose an active product for this banner.");
            return null;
        }
        if ("CUSTOM".equals(destinationType)) {
            if (customUrl == null || customUrl.isBlank()) {
                addDestinationError("Enter a website URL or an application page.");
                return null;
            }
            try {
                URI uri = URI.create(customUrl.trim());
                if (uri.isAbsolute()) {
                    String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
                    if ((!scheme.equals("http") && !scheme.equals("https")) || uri.getHost() == null) {
                        addDestinationError("External links must use a valid http:// or https:// URL.");
                        return null;
                    }
                } else if (uri.getRawAuthority() != null) {
                    addDestinationError("Enter an application page or a full http:// or https:// URL.");
                    return null;
                }
                return uri.toString();
            } catch (IllegalArgumentException e) {
                addDestinationError("Enter a valid website URL or application page.");
                return null;
            }
        }
        addDestinationError("Choose a destination for this banner.");
        return null;
    }

    private void addDestinationError(String message) {
        FacesContext.getCurrentInstance().addMessage(null,
                new FacesMessage(FacesMessage.SEVERITY_ERROR, message, null));
    }

    private void selectDestinationFromLink(String linkUrl) {
        destinationType = "SHOP";
        selectedNewsId = null;
        selectedProductId = null;
        customUrl = null;
        if (linkUrl == null || linkUrl.isBlank()) return;

        String link = linkUrl.trim();
        if (link.equalsIgnoreCase("shop.xhtml") || link.toLowerCase(Locale.ROOT).endsWith("/shop.xhtml")) return;

        Integer newsId = extractQueryId(link, "newsDetail.xhtml", "newsId");
        if (newsId != null && getPublishedNews().stream().anyMatch(news -> newsId.equals(news.getNewsId()))) {
            destinationType = "NEWS";
            selectedNewsId = newsId;
            return;
        }

        Integer productId = extractQueryId(link, "productDetail.xhtml", "id");
        if (productId != null && activeBannerProducts.stream().anyMatch(product -> productId.equals(product.getProductId()))) {
            destinationType = "PRODUCT";
            selectedProductId = productId;
            return;
        }

        destinationType = "CUSTOM";
        customUrl = link;
    }

    private Integer extractQueryId(String url, String page, String parameter) {
        int pageIndex = url.indexOf(page);
        if (pageIndex < 0) return null;
        int parameterIndex = url.indexOf(parameter + "=", pageIndex + page.length());
        if (parameterIndex < 0) return null;
        int valueStart = parameterIndex + parameter.length() + 1;
        int valueEnd = url.indexOf('&', valueStart);
        String value = valueEnd < 0 ? url.substring(valueStart) : url.substring(valueStart, valueEnd);
        if (!value.matches("\\d+")) return null;
        try {
            return Integer.valueOf(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public String destinationLabel(Banner banner) {
        String link = banner.getLinkUrl();
        if (link == null || link.isBlank()
                || link.equalsIgnoreCase("shop.xhtml")
                || link.toLowerCase(Locale.ROOT).endsWith("/shop.xhtml")) {
            return "Shop home";
        }
        Integer newsId = extractQueryId(link, "newsDetail.xhtml", "newsId");
        if (newsId != null && newsList != null) {
            for (News news : newsList) {
                if (newsId.equals(news.getNewsId())) return "Article: " + news.getTitle();
            }
            return "News article";
        }
        Integer productId = extractQueryId(link, "productDetail.xhtml", "id");
        if (productId != null && allProducts != null) {
            for (Product product : allProducts) {
                if (productId.equals(product.getProductId())) return "Product: " + product.getProductName();
            }
            return "Product page";
        }
        return link.regionMatches(true, 0, "http://", 0, 7)
                || link.regionMatches(true, 0, "https://", 0, 8)
                ? "External website" : "Custom page";
    }

    public void toggleBanner(Banner b) {
        b.setActive(!Boolean.TRUE.equals(b.getActive()));
        bannerFacade.edit(b);
        loadAll();
    }

    public void deleteBanner(Banner b) {
        bannerFacade.remove(b);
        loadAll();
        FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Banner deleted.", null));
    }

    public List<News> getPublishedNews() {
        if (newsList == null) return List.of();
        return newsList.stream().filter(news -> "PUBLISHED".equals(news.getStatus())).collect(Collectors.toList());
    }

    public void resetNews() {
        formNews = new News();
        formNews.setStatus("DRAFT");
        linkedProductIds = new ArrayList<>();
        aiNote = null;
    }

    public void editNews(News n) {
        formNews = n;
        linkedProductIds = new ArrayList<>();
        for (Product p : newsFacade.getLinkedProducts(n.getNewsId())) {
            linkedProductIds.add(p.getProductId());
        }
    }

    public void saveNews() {
        FacesContext fc = FacesContext.getCurrentInstance();
        try {
            if (newsThumbPart != null && newsThumbPart.getSize() > 0) {
                ServletContext ctx = (ServletContext) fc.getExternalContext().getContext();
                formNews.setThumbnailUrl(SecurityUtil.saveUploadedImage(newsThumbPart, ctx, "news"));
            }
            if ("PUBLISHED".equals(formNews.getStatus()) && formNews.getPublishedAt() == null) {
                formNews.setPublishedAt(new Date());
            }
            if (formNews.getNewsId() == null) {
                formNews.setCreatedBy(authMB.getLoggedUser());
                newsFacade.create(formNews);
            } else {
                newsFacade.edit(formNews);
            }
            newsFacade.syncLinkedProducts(formNews.getNewsId(), linkedProductIds);
            resetNews();
            loadAll();
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Article saved.", null));
        } catch (Exception e) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, e.getMessage(), null));
        }
    }

    /** AI Draft: the admin ticks the products, the AI writes title/summary/content, the admin edits and publishes. */
    public void generateAiDraft() {
        FacesContext fc = FacesContext.getCurrentInstance();
        NewsAiDraftDTO draft = newsAiBean.draftNews(linkedProductIds, aiNote);
        if (!draft.isSuccess()) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, draft.getErrorMessage(), null));
            return;
        }
        formNews.setTitle(draft.getTitle());
        formNews.setSummary(draft.getSummary());
        formNews.setContent(draft.getContent());
        formNews.setStatus("DRAFT"); // never auto-publish: admin must review first
        fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO,
                "AI draft created (" + draft.getModelUsed() + "). Review and edit it, then set the status to Published.", null));
    }

    public void deleteNews(News n) {
        newsFacade.remove(n);
        loadAll();
        FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Article deleted.", null));
    }

    public List<Banner> getBanners() { return banners; }
    public Banner getFormBanner() { return formBanner; }
    public void setFormBanner(Banner formBanner) { this.formBanner = formBanner; }
    public Part getBannerImagePart() { return bannerImagePart; }
    public void setBannerImagePart(Part bannerImagePart) { this.bannerImagePart = bannerImagePart; }
    public String getDestinationType() { return destinationType; }
    public void setDestinationType(String destinationType) { this.destinationType = destinationType; }
    public Integer getSelectedNewsId() { return selectedNewsId; }
    public void setSelectedNewsId(Integer selectedNewsId) { this.selectedNewsId = selectedNewsId; }
    public Integer getSelectedProductId() { return selectedProductId; }
    public void setSelectedProductId(Integer selectedProductId) { this.selectedProductId = selectedProductId; }
    public String getCustomUrl() { return customUrl; }
    public void setCustomUrl(String customUrl) { this.customUrl = customUrl; }
    public List<News> getNewsList() { return newsList; }
    public News getFormNews() { return formNews; }
    public void setFormNews(News formNews) { this.formNews = formNews; }
    public Part getNewsThumbPart() { return newsThumbPart; }
    public void setNewsThumbPart(Part newsThumbPart) { this.newsThumbPart = newsThumbPart; }
    public List<Product> getAllProducts() { return allProducts; }
    public List<Product> getActiveBannerProducts() { return activeBannerProducts; }
    public String getAiNote() { return aiNote; }
    public void setAiNote(String aiNote) { this.aiNote = aiNote; }
    public List<Integer> getLinkedProductIds() { return linkedProductIds; }
    public void setLinkedProductIds(List<Integer> linkedProductIds) { this.linkedProductIds = linkedProductIds; }
    public String resolveImageUrl(String imageUrl) {
        String contextPath = FacesContext.getCurrentInstance().getExternalContext().getRequestContextPath();
        return SecurityUtil.resolveImageUrl(contextPath, imageUrl);
    }
}
