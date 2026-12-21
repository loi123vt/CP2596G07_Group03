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
import java.util.List;
import mypack.ebeans.Order;
import mypack.ebeans.OrderDetail;
import mypack.ebeans.StaffActionLog;
import mypack.sbeans.OrderFacadeLocal;
import mypack.utils.SecurityUtil;

@Named("orderAdminMB")
@ViewScoped
public class OrderAdminMB implements Serializable {
    private static final long serialVersionUID = 1L;

    @EJB private OrderFacadeLocal orderFacade;
    @Inject private AuthMB authMB;

    private List<Order> orders;
    private String statusFilter = "ALL";
    private String keyword;
    private int page = 1;
    private final int pageSize = 10;

    // Detail page
    private Order selectedOrder;
    private List<OrderDetail> selectedDetails;
    private List<StaffActionLog> timeline;
    private String actionNote;

    @PostConstruct
    public void init() {
        String idParam = FacesContext.getCurrentInstance().getExternalContext().getRequestParameterMap().get("id");
        if (idParam != null && !idParam.isBlank()) {
            try {
                loadOrderDetail(Integer.valueOf(idParam));
            } catch (NumberFormatException ignored) {}
        }
        search();
    }

    public void search() {
        orders = orderFacade.searchOrders(statusFilter, keyword);
        page = 1;
    }

    public void filterByStatus(String st) {
        this.statusFilter = st;
        search();
    }

    public void loadOrderDetail(Integer orderId) {
        selectedOrder = orderFacade.find(orderId);
        if (selectedOrder != null) {
            selectedDetails = orderFacade.getOrderDetails(orderId);
            timeline = orderFacade.getOrderTimeline(orderId);
        } else {
            selectedDetails = List.of();
            timeline = List.of();
        }
    }

    public boolean isQrPaymentReported() {
        return "QR_NOTIFIED".equals(getLatestQrReceiptAction());
    }

    public boolean isQrPaymentNotReceived() {
        return "QR_PAYMENT_NOT_RECEIVED".equals(getLatestQrReceiptAction());
    }

    public boolean isQrPaymentVerified() {
        return selectedOrder != null && "QR".equals(selectedOrder.getPaymentMethod())
                && "PAID".equals(selectedOrder.getPaymentStatus())
                && timeline != null && timeline.stream()
                        .anyMatch(log -> "QR_PAYMENT_VERIFIED".equals(log.getActionType()));
    }

    private String getLatestQrReceiptAction() {
        if (timeline == null) return null;
        return timeline.stream()
                .filter(log -> "QR_NOTIFIED".equals(log.getActionType())
                        || "QR_PAYMENT_VERIFIED".equals(log.getActionType())
                        || "QR_PAYMENT_NOT_RECEIVED".equals(log.getActionType()))
                .reduce((first, second) -> second)
                .map(StaffActionLog::getActionType)
                .orElse(null);
    }

    public List<Order> getPagedOrders() {
        if (orders == null) return List.of();
        int from = (page - 1) * pageSize;
        if (from >= orders.size()) return List.of();
        return orders.subList(from, Math.min(from + pageSize, orders.size()));
    }

    public int getTotalPages() {
        if (orders == null || orders.isEmpty()) return 1;
        return (int) Math.ceil((double) orders.size() / pageSize);
    }

    public void nextPage() { if (page < getTotalPages()) page++; }
    public void prevPage() { if (page > 1) page--; }

    public long countByStatus(String st) {
        List<Order> all = orderFacade.findAll();
        if ("ALL".equals(st)) return all.size();
        if ("REFUND_PENDING".equals(st)) {
            return all.stream().filter(o -> "REFUND_PENDING".equals(o.getPaymentStatus())).count();
        }
        return all.stream().filter(o -> st.equals(o.getStatus())).count();
    }

    public void updateStatus(Integer orderId, String newStatus) {
        FacesContext fc = FacesContext.getCurrentInstance();
        try {
            orderFacade.adminUpdateStatus(orderId, authMB.getLoggedUser().getUserId(), newStatus, actionNote);
            actionNote = "";
            loadOrderDetail(orderId);
            search();
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Order updated to " + newStatus, null));
        } catch (Exception e) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, e.getMessage(), null));
        }
    }

    public void verifyQrPayment(Integer orderId) {
        FacesContext fc = FacesContext.getCurrentInstance();
        try {
            orderFacade.adminVerifyQrPayment(orderId, authMB.getLoggedUser().getUserId());
            loadOrderDetail(orderId);
            search();
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO,
                    "QR payment marked as received. You can now prepare or reject the order.", null));
        } catch (Exception e) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, e.getMessage(), null));
        }
    }

    public void verifyQrNotReceived(Integer orderId) {
        FacesContext fc = FacesContext.getCurrentInstance();
        try {
            orderFacade.adminVerifyQrNotReceived(orderId, authMB.getLoggedUser().getUserId());
            loadOrderDetail(orderId);
            search();
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO,
                    "QR receipt check saved: payment was not received.", null));
        } catch (Exception e) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, e.getMessage(), null));
        }
    }

    public void processCancel(Integer orderId, boolean approve) {
        FacesContext fc = FacesContext.getCurrentInstance();
        try {
            orderFacade.adminProcessCancelRequest(orderId, authMB.getLoggedUser().getUserId(), approve, actionNote);
            actionNote = "";
            loadOrderDetail(orderId);
            search();
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, approve ? "Cancellation approved." : "Cancellation rejected.", null));
        } catch (Exception e) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, e.getMessage(), null));
        }
    }

    public void processRefuse(Integer orderId, boolean approve) {
        FacesContext fc = FacesContext.getCurrentInstance();
        try {
            orderFacade.adminProcessRefuseRequest(orderId, authMB.getLoggedUser().getUserId(), approve, actionNote);
            actionNote = "";
            loadOrderDetail(orderId);
            search();
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO,
                    approve ? "Return request approved." : "Return request rejected; order completed.", null));
        } catch (Exception e) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, e.getMessage(), null));
        }
    }

    public void confirmRefunded(Integer orderId) {
        FacesContext fc = FacesContext.getCurrentInstance();
        try {
            orderFacade.adminConfirmRefunded(orderId, authMB.getLoggedUser().getUserId());
            loadOrderDetail(orderId);
            search();
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Refund confirmed by Admin.", null));
        } catch (Exception e) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, e.getMessage(), null));
        }
    }

    public String formatVnd(BigDecimal v) { return SecurityUtil.formatVnd(v); }

    public List<Order> getOrders() { return orders; }
    public String getStatusFilter() { return statusFilter; }
    public void setStatusFilter(String statusFilter) { this.statusFilter = statusFilter; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public int getPage() { return page; }
    public Order getSelectedOrder() { return selectedOrder; }
    public List<OrderDetail> getSelectedDetails() { return selectedDetails; }
    public List<StaffActionLog> getTimeline() { return timeline; }
    public String getActionNote() { return actionNote; }
    public void setActionNote(String actionNote) { this.actionNote = actionNote; }
}
