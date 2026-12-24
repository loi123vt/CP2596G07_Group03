package mypack.mbeans;

import jakarta.ejb.EJB;
import jakarta.enterprise.context.SessionScoped;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import mypack.dto.CartItemDTO;
import mypack.ebeans.*;
import mypack.sbeans.*;
import mypack.utils.SecurityUtil;

@Named("cartMB")
@SessionScoped
public class CartCheckoutMB implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final String CART_REFRESHED_REQUEST_KEY = CartCheckoutMB.class.getName() + ".refreshed";

    @EJB private ProductFacadeLocal productFacade;
    @EJB private VoucherFacadeLocal voucherFacade;
    @EJB private OrderFacadeLocal orderFacade;
    @EJB private ReviewFacadeLocal reviewFacade;
    @EJB private ShoppingCartItemFacadeLocal shoppingCartItemFacade;
    @Inject private AuthMB authMB;

    private final List<CartItemDTO> items = new ArrayList<>();
    private Integer loadedCartUserId;
    private boolean cartLoaded;
    private String shippingMethod = "STANDARD";
    private String paymentMethod = "CASH"; // CASH, CARD, QR
    private String shippingAddress;
    private String receiverPhone;
    private String voucherCode;
    private BigDecimal voucherDiscount = BigDecimal.ZERO;
    private String appliedVoucherCode;

    // Customer Order actions (Cancel / Refuse / Review / Invoice)
    private Integer actionOrderId;
    private String actionType;
    private String actionReason;
    private String refundBank;
    private String refundAccNum;
    private String refundAccName;

    // Review form
    private Integer reviewOrderId;
    private Integer reviewProductId;
    private int reviewRating = 5;
    private String reviewComment;
    private String reviewQuickTag;

    public String addToCart(Integer productId, int qty) {
        if (!authMB.isLoggedIn()) return "/login.xhtml?faces-redirect=true";
        ensureCartLoaded();
        FacesContext fc = FacesContext.getCurrentInstance();
        Product p = productFacade.find(productId);
        if (p == null || p.isOutOfStock() || !Boolean.TRUE.equals(p.getActive())) {
            addStockLimitMessage(fc, "This product is no longer available.");
            return null;
        }
        int safeQty = Math.max(1, qty);
        for (CartItemDTO item : items) {
            if (item.getProduct().getProductId().equals(productId)) {
                int newQty = item.getQuantity() + safeQty;
                int stockNeeded = "BUY1GET1".equals(p.getActivePromoType()) ? newQty * 2 : newQty;
                if (stockNeeded > p.getQuantity()) {
                    addStockLimitMessage(fc, "Requested quantity exceeds available stock.");
                    return null;
                }
                item.setProduct(p);
                item.setQuantity(newQty);
                recalculateVoucher();
                shoppingCartItemFacade.saveForUser(authMB.getLoggedUser().getUserId(), productId, newQty);
                return null;
            }
        }
        CartItemDTO dto = new CartItemDTO(p, safeQty);
        if (dto.getTotalStockNeeded() > p.getQuantity()) {
            addStockLimitMessage(fc, "Requested quantity exceeds available stock.");
            return null;
        }
        items.add(dto);
        recalculateVoucher();
        shoppingCartItemFacade.saveForUser(authMB.getLoggedUser().getUserId(), productId, safeQty);
        return null;
    }

    public void updateQty(Integer productId, int delta) {
        ensureCartLoaded();
        FacesContext fc = FacesContext.getCurrentInstance();
        for (int i = 0; i < items.size(); i++) {
            CartItemDTO item = items.get(i);
            if (item.getProduct().getProductId().equals(productId)) {
                int next = item.getQuantity() + delta;
                if (next <= 0) {
                    items.remove(i);
                    shoppingCartItemFacade.removeForUser(authMB.getLoggedUser().getUserId(), productId);
                } else {
                    Product fresh = productFacade.find(productId);
                    if (fresh == null) {
                        addStockLimitMessage(fc, "This product is no longer available.");
                        return;
                    }
                    if (delta > 0 && !Boolean.TRUE.equals(fresh.getActive())) {
                        addStockLimitMessage(fc, "This product is no longer available.");
                        return;
                    }
                    int needed = "BUY1GET1".equals(fresh.getActivePromoType()) ? next * 2 : next;
                    if (delta > 0 && needed > fresh.getQuantity()) {
                        addStockLimitMessage(fc, "Requested quantity exceeds available stock.");
                        return;
                    }
                    item.setProduct(fresh);
                    item.setQuantity(next);
                    shoppingCartItemFacade.saveForUser(authMB.getLoggedUser().getUserId(), productId, next);
                }
                recalculateVoucher();
                return;
            }
        }
    }

    public void removeItem(Integer productId) {
        ensureCartLoaded();
        items.removeIf(i -> i.getProduct().getProductId().equals(productId));
        shoppingCartItemFacade.removeForUser(authMB.getLoggedUser().getUserId(), productId);
        recalculateVoucher();
    }

    public void applyVoucher() {
        FacesContext fc = FacesContext.getCurrentInstance();
        ensureCartLoaded();
        voucherDiscount = BigDecimal.ZERO;
        appliedVoucherCode = null;
        if (voucherCode == null || voucherCode.isBlank()) return;

        Voucher v = voucherFacade.findByCode(voucherCode.trim());
        String err = voucherFacade.validateVoucherError(v, authMB.getLoggedUser().getUserId(), items);
        if (err != null) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, err, null));
            return;
        }
        voucherDiscount = voucherFacade.calculateVoucherDiscount(v, authMB.getLoggedUser().getUserId(), items);
        appliedVoucherCode = v.getCode();
    }

    private void ensureCartLoaded() {
        if (!authMB.isLoggedIn()) {
            items.clear();
            loadedCartUserId = null;
            cartLoaded = false;
            return;
        }
        Integer userId = authMB.getLoggedUser().getUserId();
        if (cartLoaded && userId.equals(loadedCartUserId)) {
            refreshCartProductsForRequest();
            return;
        }

        items.clear();
        for (ShoppingCartItem savedItem : shoppingCartItemFacade.findByUser(userId)) {
            Product product = productFacade.find(savedItem.getProduct().getProductId());
            if (product != null) {
                items.add(new CartItemDTO(product, savedItem.getQuantity()));
            }
        }
        loadedCartUserId = userId;
        cartLoaded = true;
        markCartRefreshedForRequest();
    }

    private void refreshCartProductsForRequest() {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (fc == null) return;
        java.util.Map<String, Object> requestMap = fc.getExternalContext().getRequestMap();
        if (Boolean.TRUE.equals(requestMap.get(CART_REFRESHED_REQUEST_KEY))) return;
        for (CartItemDTO item : items) {
            Product fresh = productFacade.find(item.getProduct().getProductId());
            if (fresh != null) item.setProduct(fresh);
        }
        requestMap.put(CART_REFRESHED_REQUEST_KEY, Boolean.TRUE);
        recalculateVoucher();
    }

    private void markCartRefreshedForRequest() {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (fc != null) {
            fc.getExternalContext().getRequestMap().put(CART_REFRESHED_REQUEST_KEY, Boolean.TRUE);
        }
    }

    private void addStockLimitMessage(FacesContext context, String detail) {
        context.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_WARN,
                "Stock limit reached: " + detail, null));
    }

    private void recalculateVoucher() {
        if (appliedVoucherCode != null && authMB.isLoggedIn()) {
            Voucher v = voucherFacade.findByCode(appliedVoucherCode);
            if (voucherFacade.validateVoucherError(v, authMB.getLoggedUser().getUserId(), items) == null) {
                voucherDiscount = voucherFacade.calculateVoucherDiscount(v, authMB.getLoggedUser().getUserId(), items);
            } else {
                voucherDiscount = BigDecimal.ZERO;
                appliedVoucherCode = null;
            }
        }
    }

    public String goToCheckout() {
        if (!authMB.isLoggedIn()) return "/login.xhtml?faces-redirect=true";
        User u = authMB.getLoggedUser();
        if (shippingAddress == null || shippingAddress.isBlank()) shippingAddress = u.getFormattedAddress();
        if (receiverPhone == null || receiverPhone.isBlank()) receiverPhone = u.getPrimaryPhone();
        return "/secure/checkout.xhtml?faces-redirect=true";
    }

    public String placeOrder() {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (!authMB.isLoggedIn()) return "/login.xhtml?faces-redirect=true";
        ensureCartLoaded();
        if (items.isEmpty()) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_WARN, "Cart is empty.", null));
            return null;
        }
        try {
            User u = authMB.getLoggedUser();
            if ("CARD".equals(paymentMethod) && (u.getCreditCardNumber() == null || u.getCreditCardNumber().isBlank())) {
                fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "No saved credit card in your profile. Please add a card or choose COD / VietQR.", null));
                return null;
            }
            orderFacade.placeOrder(u.getUserId(), items, shippingMethod, shippingAddress, receiverPhone,
                    appliedVoucherCode, paymentMethod, u.getCreditCardNumber(), u.getCreditCardExpiry());
            items.clear();
            voucherCode = null;
            appliedVoucherCode = null;
            voucherDiscount = BigDecimal.ZERO;
            loadedCartUserId = u.getUserId();
            cartLoaded = true;
            return "/secure/orders.xhtml?faces-redirect=true";
        } catch (Exception e) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, e.getMessage(), null));
            return null;
        }
    }

    // Customer Order Management
    public List<Order> getMyOrders() {
        if (!authMB.isLoggedIn()) return List.of();
        return orderFacade.findByUser(authMB.getLoggedUser().getUserId());
    }

    public List<OrderDetail> getOrderDetails(Integer orderId) {
        return orderFacade.getOrderDetails(orderId);
    }

    public List<StaffActionLog> getOrderTimeline(Integer orderId) {
        return orderFacade.getOrderTimeline(orderId);
    }

    public Order findOrderForInvoice() {
        String idParam = FacesContext.getCurrentInstance().getExternalContext().getRequestParameterMap().get("id");
        if (idParam == null || !authMB.isLoggedIn()) return null;
        try {
            Order o = orderFacade.find(Integer.valueOf(idParam));
            if (o != null && (authMB.isAdmin() || authMB.isStaff() || o.getUser().getUserId().equals(authMB.getLoggedUser().getUserId()))) {
                return o;
            }
        } catch (NumberFormatException ignored) {}
        return null;
    }

    public void confirmReceived(Integer orderId) {
        FacesContext fc = FacesContext.getCurrentInstance();
        try {
            orderFacade.customerConfirmReceived(orderId, authMB.getLoggedUser().getUserId());
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Order marked as Completed. Thank you!", null));
        } catch (Exception e) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, e.getMessage(), null));
        }
    }

    public void notifyQrTransferred(Integer orderId) {
        FacesContext fc = FacesContext.getCurrentInstance();
        try {
            orderFacade.customerMarkQrTransferred(orderId, authMB.getLoggedUser().getUserId());
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Transfer notification sent to staff for verification.", null));
        } catch (Exception e) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, e.getMessage(), null));
        }
    }

    public boolean hasPendingQrTransferNotice(Integer orderId) {
        return authMB.isLoggedIn()
                && orderFacade.customerHasPendingQrTransferNotice(orderId, authMB.getLoggedUser().getUserId());
    }

    public void submitCancelRequest() {
        FacesContext fc = FacesContext.getCurrentInstance();
        try {
            if (!"CANCEL".equals(actionType) || actionOrderId == null) {
                throw new Exception("Select a pending order before submitting a cancellation request.");
            }
            orderFacade.customerRequestCancel(actionOrderId, authMB.getLoggedUser().getUserId(),
                    actionReason, refundBank, refundAccNum, refundAccName);
            clearOrderAction();
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO,
                    "Cancellation request submitted. The order is now awaiting staff review.", null));
        } catch (Exception e) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, e.getMessage(), null));
        }
    }

    public void submitRefuseRequest() {
        FacesContext fc = FacesContext.getCurrentInstance();
        try {
            if (!"REFUSE".equals(actionType) || actionOrderId == null) {
                throw new Exception("Select a delivered order before submitting a return request.");
            }
            orderFacade.customerRefuseDelivery(actionOrderId, authMB.getLoggedUser().getUserId(),
                    actionReason, refundBank, refundAccNum, refundAccName);
            clearOrderAction();
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO,
                    "Return and refund request submitted. The order is now awaiting staff review.", null));
        } catch (Exception e) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, e.getMessage(), null));
        }
    }

    public void openCancelRequest(Integer orderId) {
        actionOrderId = orderId;
        actionType = "CANCEL";
        actionReason = refundBank = refundAccNum = refundAccName = "";
    }

    public void openRefuseRequest(Integer orderId) {
        actionOrderId = orderId;
        actionType = "REFUSE";
        actionReason = refundBank = refundAccNum = refundAccName = "";
    }

    public void clearOrderAction() {
        actionOrderId = null;
        actionType = null;
        actionReason = refundBank = refundAccNum = refundAccName = "";
    }

    public boolean hasReviewed(Integer orderId, Integer productId) {
        return reviewFacade.hasReviewed(orderId, productId);
    }

    public void submitReview() {
        FacesContext fc = FacesContext.getCurrentInstance();
        try {
            if (!authMB.isLoggedIn() || reviewOrderId == null || reviewProductId == null) {
                fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Choose an eligible delivered order to review this product.", null));
                return;
            }
            Order order = orderFacade.find(reviewOrderId);
            boolean ownsEligibleOrder = order != null
                    && order.getUser().getUserId().equals(authMB.getLoggedUser().getUserId())
                    && ("DELIVERED".equals(order.getStatus()) || "COMPLETED".equals(order.getStatus()))
                    && orderFacade.getOrderDetails(reviewOrderId).stream()
                            .anyMatch(detail -> detail.getProduct().getProductId().equals(reviewProductId));
            if (!ownsEligibleOrder) {
                fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "This order is not eligible for a review.", null));
                return;
            }
            if (reviewFacade.hasReviewed(reviewOrderId, reviewProductId)) {
                fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_WARN, "You already reviewed this product for this order.", null));
                return;
            }
            Product p = productFacade.find(reviewProductId);
            Review r = new Review();
            r.setOrder(order);
            r.setProduct(p);
            r.setUser(authMB.getLoggedUser());
            r.setRating(Math.max(1, Math.min(5, reviewRating)));
            r.setComment(reviewComment);
            r.setQuickTags(reviewQuickTag);
            r.setStatus("APPROVED");
            r.setCreatedAt(new Date());
            reviewFacade.create(r);
            reviewComment = "";
            reviewQuickTag = "";
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Thank you for your review!", null));
        } catch (Exception e) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, e.getMessage(), null));
        }
    }

    public BigDecimal getSubtotal() {
        ensureCartLoaded();
        return items.stream().map(CartItemDTO::getLineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal getShippingFee() {
        if ("EXPRESS".equals(shippingMethod)) return new BigDecimal("35000");
        if ("FAST".equals(shippingMethod)) return new BigDecimal("20000");
        return new BigDecimal("12000");
    }

    public BigDecimal getGrandTotal() {
        BigDecimal total = getSubtotal().subtract(voucherDiscount).add(getShippingFee());
        return total.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : total;
    }

    public int getTotalItemCount() {
        ensureCartLoaded();
        return items.stream().mapToInt(CartItemDTO::getQuantity).sum();
    }

    public List<Order> getReviewableOrders(Integer productId) {
        if (!authMB.isCustomer() || productId == null) return List.of();
        List<Order> reviewable = new ArrayList<>();
        for (Order order : orderFacade.findByUser(authMB.getLoggedUser().getUserId())) {
            if (!"DELIVERED".equals(order.getStatus()) && !"COMPLETED".equals(order.getStatus())) continue;
            boolean containsProduct = orderFacade.getOrderDetails(order.getOrderId()).stream()
                    .anyMatch(detail -> detail.getProduct().getProductId().equals(productId));
            if (containsProduct && !reviewFacade.hasReviewed(order.getOrderId(), productId)) {
                reviewable.add(order);
            }
        }
        return reviewable;
    }

    public BigDecimal getOrderSubtotal(Integer orderId) {
        return orderFacade.getOrderDetails(orderId).stream()
                .map(OrderDetail::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public String getVietQrUrl(Order o) {
        if (o == null) return "";
        return SecurityUtil.buildVietQrUrl(o.getOrderCode(), o.getAmount());
    }

    public String formatVnd(BigDecimal v) { return SecurityUtil.formatVnd(v); }

    // Getters & Setters
    public List<CartItemDTO> getItems() { ensureCartLoaded(); return items; }
    public String getShippingMethod() { return shippingMethod; }
    public void setShippingMethod(String shippingMethod) { this.shippingMethod = shippingMethod; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public String getShippingAddress() { return shippingAddress; }
    public void setShippingAddress(String shippingAddress) { this.shippingAddress = shippingAddress; }
    public String getReceiverPhone() { return receiverPhone; }
    public void setReceiverPhone(String receiverPhone) { this.receiverPhone = receiverPhone; }
    public String getVoucherCode() { return voucherCode; }
    public void setVoucherCode(String voucherCode) { this.voucherCode = voucherCode; }
    public BigDecimal getVoucherDiscount() { return voucherDiscount; }
    public String getAppliedVoucherCode() { return appliedVoucherCode; }
    public Integer getActionOrderId() { return actionOrderId; }
    public void setActionOrderId(Integer actionOrderId) { this.actionOrderId = actionOrderId; }
    public String getActionType() { return actionType; }
    public String getActionReason() { return actionReason; }
    public void setActionReason(String actionReason) { this.actionReason = actionReason; }
    public String getRefundBank() { return refundBank; }
    public void setRefundBank(String refundBank) { this.refundBank = refundBank; }
    public String getRefundAccNum() { return refundAccNum; }
    public void setRefundAccNum(String refundAccNum) { this.refundAccNum = refundAccNum; }
    public String getRefundAccName() { return refundAccName; }
    public void setRefundAccName(String refundAccName) { this.refundAccName = refundAccName; }
    public Integer getReviewOrderId() { return reviewOrderId; }
    public void setReviewOrderId(Integer reviewOrderId) { this.reviewOrderId = reviewOrderId; }
    public Integer getReviewProductId() { return reviewProductId; }
    public void setReviewProductId(Integer reviewProductId) { this.reviewProductId = reviewProductId; }
    public int getReviewRating() { return reviewRating; }
    public void setReviewRating(int reviewRating) { this.reviewRating = reviewRating; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public String getReviewQuickTag() { return reviewQuickTag; }
    public void setReviewQuickTag(String reviewQuickTag) { this.reviewQuickTag = reviewQuickTag; }
}
