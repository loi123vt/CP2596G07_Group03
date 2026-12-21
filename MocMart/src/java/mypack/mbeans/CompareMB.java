package mypack.mbeans;

import jakarta.ejb.EJB;
import jakarta.enterprise.context.SessionScoped;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.inject.Named;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import mypack.ebeans.Product;
import mypack.sbeans.ProductFacadeLocal;

@Named("compareMB")
@SessionScoped
public class CompareMB implements Serializable {
    private static final long serialVersionUID = 1L;

    @EJB private ProductFacadeLocal productFacade;
    private final List<Product> compareList = new ArrayList<>();

    public void addToCompare(Integer productId) {
        FacesContext fc = FacesContext.getCurrentInstance();
        for (Product p : compareList) {
            if (p.getProductId().equals(productId)) {
                fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Product is already in the comparison list.", null));
                return;
            }
        }
        if (compareList.size() >= 4) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_WARN, "You can compare up to 4 products at a time.", null));
            return;
        }
        Product p = productFacade.find(productId);
        if (p != null) {
            compareList.add(p);
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Added to compare: " + p.getProductName(), null));
        }
    }

    public void removeFromCompare(Integer productId) {
        compareList.removeIf(p -> p.getProductId().equals(productId));
    }

    public void clearAll() {
        compareList.clear();
    }

    public double getAvgRating(Integer productId) {
        return productFacade.getAverageRating(productId);
    }

    public long getSoldQty(Integer productId) {
        return productFacade.getSoldQuantity(productId);
    }

    public List<Product> getCompareList() { return compareList; }
    public int getCount() { return compareList.size(); }
}
