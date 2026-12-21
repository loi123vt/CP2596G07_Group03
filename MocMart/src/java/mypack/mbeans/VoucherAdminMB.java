package mypack.mbeans;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.EJB;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Named;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import mypack.ebeans.Product;
import mypack.ebeans.Voucher;
import mypack.sbeans.ProductFacadeLocal;
import mypack.sbeans.VoucherFacadeLocal;
import mypack.utils.SecurityUtil;

@Named("voucherAdminMB")
@ViewScoped
public class VoucherAdminMB implements Serializable {
    private static final long serialVersionUID = 1L;

    @EJB private VoucherFacadeLocal voucherFacade;
    @EJB private ProductFacadeLocal productFacade;

    private List<Voucher> vouchers;
    private List<Product> allProducts;
    private String statusFilter = "ALL"; // ALL, ACTIVE, UPCOMING, EXPIRED
    private Voucher formVoucher = new Voucher();
    private List<Integer> selectedProductIds = new ArrayList<>();

    @PostConstruct
    public void init() {
        allProducts = productFacade.findAll();
        resetForm();
        loadVouchers();
    }

    public void loadVouchers() {
        vouchers = voucherFacade.findAll();
        if (!"ALL".equals(statusFilter)) {
            vouchers.removeIf(v -> !statusFilter.equals(v.getLifecycleStatus()));
        }
    }

    public void filterStatus(String st) {
        this.statusFilter = st;
        loadVouchers();
    }

    public void resetForm() {
        formVoucher = new Voucher();
        formVoucher.setDiscountType("PERCENT");
        formVoucher.setMinOrderAmount(BigDecimal.ZERO);
        formVoucher.setUsageLimit(100);
        formVoucher.setUsagePerCustomer(1);
        formVoucher.setUsedCount(0);
        formVoucher.setActive(true);
        formVoucher.setStartDate(new Date());
        selectedProductIds = new ArrayList<>();
    }

    public void editVoucher(Voucher v) {
        formVoucher = v;
        selectedProductIds = new ArrayList<>(voucherFacade.getRestrictedProductIds(v.getVoucherId()));
    }

    public void saveVoucher() {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (formVoucher.getCode() == null || formVoucher.getCode().isBlank()) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Voucher code is required.", null));
            return;
        }
        String code = formVoucher.getCode().trim().toUpperCase();
        Voucher dup = voucherFacade.findByCode(code);
        if (dup != null && !dup.getVoucherId().equals(formVoucher.getVoucherId())) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Voucher code already exists.", null));
            return;
        }
        formVoucher.setCode(code);
        if (formVoucher.getUsedCount() == null) formVoucher.setUsedCount(0);
        if (formVoucher.getVoucherId() == null) {
            voucherFacade.create(formVoucher);
        } else {
            voucherFacade.edit(formVoucher);
        }
        voucherFacade.saveVoucherProducts(formVoucher.getVoucherId(), selectedProductIds);
        resetForm();
        loadVouchers();
        fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Voucher saved successfully.", null));
    }

    public void toggleActive(Voucher v) {
        v.setActive(!Boolean.TRUE.equals(v.getActive()));
        voucherFacade.edit(v);
        loadVouchers();
    }

    public void deleteVoucher(Voucher v) {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (v.getUsedCount() != null && v.getUsedCount() > 0) {
            v.setActive(false);
            voucherFacade.edit(v);
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_WARN, "Voucher has been used — disabled instead of deleted.", null));
        } else {
            voucherFacade.remove(v);
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Voucher deleted.", null));
        }
        loadVouchers();
    }

    public BigDecimal getTotalDiscountGiven(Integer voucherId) {
        return voucherFacade.getTotalDiscountGiven(voucherId);
    }

    public String formatVnd(BigDecimal v) { return SecurityUtil.formatVnd(v); }

    public List<Voucher> getVouchers() { return vouchers; }
    public List<Product> getAllProducts() { return allProducts; }
    public String getStatusFilter() { return statusFilter; }
    public Voucher getFormVoucher() { return formVoucher; }
    public void setFormVoucher(Voucher formVoucher) { this.formVoucher = formVoucher; }
    public List<Integer> getSelectedProductIds() { return selectedProductIds; }
    public void setSelectedProductIds(List<Integer> selectedProductIds) { this.selectedProductIds = selectedProductIds; }
}
