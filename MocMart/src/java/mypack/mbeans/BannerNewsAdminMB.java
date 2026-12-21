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
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import mypack.ebeans.Banner;
import mypack.ebeans.News;
import mypack.ebeans.Product;
import mypack.sbeans.BannerFacadeLocal;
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
    @Inject private AuthMB authMB;

    private List<Banner> banners;
    private Banner formBanner = new Banner();
    private Part bannerImagePart;

    private List<News> newsList;
    private News formNews = new News();
    private Part newsThumbPart;
    private List<Product> allProducts;
    private List<Integer> linkedProductIds = new ArrayList<>();

    @PostConstruct
    public void init() {
        allProducts = productFacade.findAll();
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
    }

    public void editBanner(Banner b) { formBanner = b; }

    public void saveBanner() {
        FacesContext fc = FacesContext.getCurrentInstance();
        try {
            if (bannerImagePart != null && bannerImagePart.getSize() > 0) {
                ServletContext ctx = (ServletContext) fc.getExternalContext().getContext();
                formBanner.setImageUrl(SecurityUtil.saveUploadedImage(bannerImagePart, ctx, "banners"));
            }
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

    public void resetNews() {
        formNews = new News();
        formNews.setStatus("PUBLISHED");
        linkedProductIds = new ArrayList<>();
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
    public List<News> getNewsList() { return newsList; }
    public News getFormNews() { return formNews; }
    public void setFormNews(News formNews) { this.formNews = formNews; }
    public Part getNewsThumbPart() { return newsThumbPart; }
    public void setNewsThumbPart(Part newsThumbPart) { this.newsThumbPart = newsThumbPart; }
    public List<Product> getAllProducts() { return allProducts; }
    public List<Integer> getLinkedProductIds() { return linkedProductIds; }
    public void setLinkedProductIds(List<Integer> linkedProductIds) { this.linkedProductIds = linkedProductIds; }
}
