package mypack.sbeans;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import mypack.dto.CartItemDTO;
import mypack.ebeans.*;

@Stateless
public class OrderFacade extends AbstractFacade<Order> implements OrderFacadeLocal {
    @PersistenceContext(unitName = "MocMart-ejbPU")
    private EntityManager em;

    @EJB
    private VoucherFacadeLocal voucherFacade;

    @EJB
    private ShoppingCartItemFacadeLocal shoppingCartItemFacade;

    @EJB
    private ProductPromotionFacadeLocal promotionFacade;

    @Override
    protected EntityManager getEntityManager() { return em; }

    public OrderFacade() { super(Order.class); }

    @Override
    public List<Order> findByUser(Integer userId) {
        return em.createQuery("SELECT o FROM Order o WHERE o.user.userId = :uid ORDER BY o.dateOfPurchase DESC", Order.class)
                .setParameter("uid", userId).getResultList();
    }

    @Override
    public List<Order> searchOrders(String status, String keyword) {
        StringBuilder jpql = new StringBuilder("SELECT o FROM Order o WHERE 1=1");
        if (status != null && !status.isBlank() && !"ALL".equals(status)) {
            if ("REFUND_PENDING".equals(status)) {
                jpql.append(" AND (o.status = :st OR o.paymentStatus = :st)");
            } else {
                jpql.append(" AND o.status = :st");
            }
        }
        if (keyword != null && !keyword.isBlank()) {
            jpql.append(" AND (CAST(o.orderId AS string) LIKE :kw OR LOWER(o.user.username) LIKE :kw OR o.receiverPhone LIKE :kw)");
        }
        jpql.append(" ORDER BY o.dateOfPurchase DESC");
        TypedQuery<Order> q = em.createQuery(jpql.toString(), Order.class);
        if (status != null && !status.isBlank() && !"ALL".equals(status)) q.setParameter("st", status);
        if (keyword != null && !keyword.isBlank()) q.setParameter("kw", "%" + keyword.trim().toLowerCase() + "%");
        return q.getResultList();
    }

    @Override
    public List<OrderDetail> getOrderDetails(Integer orderId) {
        return em.createQuery("SELECT od FROM OrderDetail od WHERE od.order.orderId = :oid", OrderDetail.class)
                .setParameter("oid", orderId).getResultList();
    }

    @Override
    public List<StaffActionLog> getOrderTimeline(Integer orderId) {
        return em.createQuery("SELECT l FROM StaffActionLog l WHERE l.targetTable = 'Orders' AND l.targetId = :oid ORDER BY l.createdAt ASC, l.actionId ASC", StaffActionLog.class)
                .setParameter("oid", orderId).getResultList();
    }

    private void logAction(User actor, String actionType, Integer orderId, String detail) {
        if (actor == null) return;
        StaffActionLog log = new StaffActionLog();
        log.setUser(actor);
        log.setActionType(actionType);
        log.setTargetTable("Orders");
        log.setTargetId(orderId);
        log.setDetail(detail);
        em.persist(log);
    }

    public static BigDecimal resolveShippingFee(String shippingMethod) {
        return switch (shippingMethod) {
            case "EXPRESS" -> BigDecimal.valueOf(35000);
            case "FAST" -> BigDecimal.valueOf(20000);
            default -> BigDecimal.valueOf(12000);
        };
    }

    @Override
    public Order placeOrder(Integer userId, List<CartItemDTO> items, String shippingMethod,
                            String shippingAddress, String receiverPhone, String voucherCode,
                            String paymentMethod, String cardNumber, String cardExpiry) throws Exception {
        if (items == null || items.isEmpty()) throw new Exception("Your cart is empty.");
        User customer = em.find(User.class, userId);
        if (customer == null) throw new Exception("Customer account not found.");

        BigDecimal merchandiseSubtotal = BigDecimal.ZERO;
        for (CartItemDTO item : items) {
            Product lockedProduct = em.find(Product.class, item.getProduct().getProductId(), LockModeType.PESSIMISTIC_WRITE);
            if (lockedProduct == null || !Boolean.TRUE.equals(lockedProduct.getActive())) {
                throw new Exception("Product '" + item.getProduct().getProductName() + "' is no longer available.");
            }
            lockedProduct.setCurrentPromotion(promotionFacade.findCurrentByProductId(lockedProduct.getProductId()));
            int freeQty = "BUY1GET1".equals(lockedProduct.getActivePromoType()) ? item.getQuantity() : 0;
            int totalDeduct = item.getQuantity() + freeQty;
            if (lockedProduct.getQuantity() < totalDeduct) {
                throw new Exception("Insufficient stock for '" + lockedProduct.getProductName()
                        + "' (requested " + totalDeduct + ", available " + lockedProduct.getQuantity() + ").");
            }
            item.setProduct(lockedProduct);
            merchandiseSubtotal = merchandiseSubtotal.add(item.getLineTotal());
        }

        Voucher voucher = null;
        BigDecimal voucherDiscount = BigDecimal.ZERO;
        if (voucherCode != null && !voucherCode.isBlank()) {
            voucher = voucherFacade.findByCode(voucherCode);
            String err = voucherFacade.validateVoucherError(voucher, userId, items);
            if (err != null) throw new Exception(err);
            voucherDiscount = voucherFacade.calculateVoucherDiscount(voucher, userId, items);
        }

        BigDecimal shippingFee = resolveShippingFee(shippingMethod);
        BigDecimal totalAmount = merchandiseSubtotal.subtract(voucherDiscount).add(shippingFee);
        if (totalAmount.compareTo(BigDecimal.ZERO) < 0) totalAmount = BigDecimal.ZERO;

        Order order = new Order();
        order.setUser(customer);
        order.setVoucher(voucher);
        order.setDateOfPurchase(new Date());
        order.setBillDate(new Date());
        order.setAmount(totalAmount);
        order.setStatus("PENDING");
        order.setPaymentMethod(paymentMethod);
        order.setPaymentStatus("CARD".equals(paymentMethod) ? "PAID" : "UNPAID");
        order.setShippingMethod(shippingMethod);
        order.setShippingFee(shippingFee);
        order.setShippingAddress(shippingAddress);
        order.setReceiverPhone(receiverPhone);
        order.setVoucherDiscount(voucherDiscount);
        if ("CARD".equals(paymentMethod)) {
            order.setCreditCardNumber(cardNumber != null ? cardNumber : customer.getCreditCardNumber());
            order.setCreditCardExpiry(cardExpiry != null ? cardExpiry : customer.getCreditCardExpiry());
        }
        em.persist(order);
        em.flush();

        for (CartItemDTO item : items) {
            Product p = item.getProduct();
            int freeQty = "BUY1GET1".equals(p.getActivePromoType()) ? item.getQuantity() : 0;
            p.setQuantity(p.getQuantity() - (item.getQuantity() + freeQty));
            em.merge(p);
            OrderDetail od = new OrderDetail(order, p, item.getQuantity(), freeQty, p.getSalePrice());
            em.persist(od);
        }

        if (voucher != null) {
            voucher.setUsedCount(voucher.getUsedCount() + 1);
            em.merge(voucher);
        }

        logAction(customer, "ORDER_CREATED", order.getOrderId(), "Customer placed order " + order.getOrderCode());
        shoppingCartItemFacade.clearForUser(userId);
        return order;
    }

    private void restoreInventory(Integer orderId) {
        List<OrderDetail> details = getOrderDetails(orderId);
        for (OrderDetail od : details) {
            Product p = em.find(Product.class, od.getProduct().getProductId(), LockModeType.PESSIMISTIC_WRITE);
            if (p != null) {
                p.setQuantity(p.getQuantity() + od.getQuantity() + od.getFreeQty());
                em.merge(p);
            }
        }
    }

    private void restoreVoucher(Order order) {
        if (order.getVoucher() != null) {
            Voucher v = em.find(Voucher.class, order.getVoucher().getVoucherId(), LockModeType.PESSIMISTIC_WRITE);
            if (v != null && v.getUsedCount() > 0) {
                v.setUsedCount(v.getUsedCount() - 1);
                em.merge(v);
            }
        }
    }

    private Order findOrderForUpdate(Integer orderId) {
        return em.find(Order.class, orderId, LockModeType.PESSIMISTIC_WRITE);
    }

    private boolean hasQrTransferNotice(Integer orderId) {
        return "QR_NOTIFIED".equals(getLatestQrTransferAction(orderId));
    }

    private String getLatestQrTransferAction(Integer orderId) {
        List<String> actions = em.createQuery(
                        "SELECT l.actionType FROM StaffActionLog l WHERE l.targetTable = 'Orders' "
                                + "AND l.targetId = :orderId AND l.actionType IN "
                                + "('QR_NOTIFIED', 'QR_PAYMENT_VERIFIED', 'QR_PAYMENT_NOT_RECEIVED') "
                                + "ORDER BY l.actionId DESC",
                        String.class)
                .setParameter("orderId", orderId)
                .setMaxResults(1)
                .getResultList();
        return actions.isEmpty() ? null : actions.get(0);
    }

    private void requireReason(String reason, String message) throws Exception {
        if (reason == null || reason.isBlank()) throw new Exception(message);
        if (reason.trim().length() > 200) throw new Exception("Reason cannot exceed 200 characters.");
    }

    private void rejectPendingOrder(Order o, Integer orderId, String reason) throws Exception {
        requireReason(reason, "A rejection reason is required.");
        o.setStatus("REJECTED");
        o.setRejectReason(reason.trim());
        restoreInventory(orderId);
        restoreVoucher(o);
        if ("PAID".equals(o.getPaymentStatus()) && !"CASH".equals(o.getPaymentMethod())) {
            o.setPaymentStatus("REFUND_PENDING");
        }
    }

    @Override
    public void adminUpdateStatus(Integer orderId, Integer staffUserId, String newStatus, String reason) throws Exception {
        Order o = findOrderForUpdate(orderId);
        User actor = em.find(User.class, staffUserId);
        if (o == null) throw new Exception("Order not found.");
        if (actor == null) throw new Exception("Staff account not found.");
        String cur = o.getStatus();

        if ("REJECTED".equals(newStatus)) {
            if (!"PENDING".equals(cur)) throw new Exception("Only PENDING orders can be rejected.");
            if ("QR".equals(o.getPaymentMethod()) && "UNPAID".equals(o.getPaymentStatus())
                    && hasQrTransferNotice(orderId)) {
                throw new Exception("Check the QR receipt and confirm that payment was not received before rejecting this order.");
            }
            rejectPendingOrder(o, orderId, reason);
        } else if ("PREPARING".equals(newStatus) && "PENDING".equals(cur)) {
            if ("QR".equals(o.getPaymentMethod())) {
                if (!"PAID".equals(o.getPaymentStatus())
                        || !"QR_PAYMENT_VERIFIED".equals(getLatestQrTransferAction(orderId))) {
                    throw new Exception("An admin must verify the QR payment before moving this order to PREPARING.");
                }
            }
            o.setStatus("PREPARING");
        } else if ("SHIPPING".equals(newStatus) && "PREPARING".equals(cur)) {
            o.setStatus("SHIPPING");
        } else if ("DELIVERED".equals(newStatus) && "SHIPPING".equals(cur)) {
            o.setStatus("DELIVERED");
            if ("CASH".equals(o.getPaymentMethod())) o.setPaymentStatus("PAID");
        } else {
            throw new Exception("Cannot change order status from " + cur + " to " + newStatus + ".");
        }
        em.merge(o);
        logAction(actor, "STATUS_" + newStatus, orderId, "Status changed to " + newStatus
                + (reason != null && !reason.isBlank() ? " (" + reason + ")" : ""));
    }

    @Override
    public void adminVerifyQrPayment(Integer orderId, Integer staffUserId) throws Exception {
        Order o = findOrderForUpdate(orderId);
        User actor = em.find(User.class, staffUserId);
        if (o == null || !("PENDING".equals(o.getStatus()) || "CANCEL_REQUESTED".equals(o.getStatus())))
            throw new Exception("This order is not awaiting a QR payment check.");
        if (actor == null) throw new Exception("Staff account not found.");
        if (!"QR".equals(o.getPaymentMethod()) || !"UNPAID".equals(o.getPaymentStatus())) {
            throw new Exception("This order is not awaiting QR payment verification.");
        }
        if (!hasQrTransferNotice(orderId)) {
            throw new Exception("The customer has not reported a transfer for this order.");
        }
        o.setPaymentStatus("PAID");
        em.merge(o);
        logAction(actor, "QR_PAYMENT_VERIFIED", orderId, "Admin confirmed receipt of the QR payment.");
    }

    @Override
    public void adminVerifyQrNotReceived(Integer orderId, Integer staffUserId) throws Exception {
        Order o = findOrderForUpdate(orderId);
        User actor = em.find(User.class, staffUserId);
        if (o == null || !("PENDING".equals(o.getStatus()) || "CANCEL_REQUESTED".equals(o.getStatus())))
            throw new Exception("This order is not awaiting a QR payment check.");
        if (actor == null) throw new Exception("Staff account not found.");
        if (!"QR".equals(o.getPaymentMethod()) || !"UNPAID".equals(o.getPaymentStatus())
                || !hasQrTransferNotice(orderId)) {
            throw new Exception("Only a QR order with a pending transfer notice can be marked as payment not received.");
        }
        logAction(actor, "QR_PAYMENT_NOT_RECEIVED", orderId, "Admin checked and confirmed the QR payment was not received.");
    }

    @Override
    public void customerConfirmReceived(Integer orderId, Integer customerId) throws Exception {
        Order o = findOrderForUpdate(orderId);
        if (o == null || !o.getUser().getUserId().equals(customerId)) throw new Exception("You are not authorized to update this order.");
        if (!"DELIVERED".equals(o.getStatus())) throw new Exception("This order has not been delivered.");
        if (!"PAID".equals(o.getPaymentStatus())) throw new Exception("This order has not been paid.");
        o.setStatus("COMPLETED");
        em.merge(o);
        logAction(o.getUser(), "COMPLETED", orderId, "Customer confirmed receipt of the order.");
    }

    @Override
    public void customerMarkQrTransferred(Integer orderId, Integer customerId) throws Exception {
        Order o = findOrderForUpdate(orderId);
        if (o == null || !o.getUser().getUserId().equals(customerId)) throw new Exception("You are not authorized to update this order.");
        if (!"PENDING".equals(o.getStatus()) || !"QR".equals(o.getPaymentMethod())
                || !"UNPAID".equals(o.getPaymentStatus())) {
            throw new Exception("You can report a QR transfer only for an unpaid pending order.");
        }
        if ("QR_NOTIFIED".equals(getLatestQrTransferAction(orderId))) {
            throw new Exception("You have already reported a transfer for this order.");
        }
        logAction(o.getUser(), "QR_NOTIFIED", orderId, "Customer reported a QR transfer for " + o.getOrderCode());
    }

    @Override
    public boolean customerHasPendingQrTransferNotice(Integer orderId, Integer customerId) {
        Order order = em.find(Order.class, orderId);
        return order != null
                && order.getUser().getUserId().equals(customerId)
                && "PENDING".equals(order.getStatus())
                && "QR".equals(order.getPaymentMethod())
                && "UNPAID".equals(order.getPaymentStatus())
                && "QR_NOTIFIED".equals(getLatestQrTransferAction(orderId));
    }

    @Override
    public void customerRequestCancel(Integer orderId, Integer customerId, String reason, String bank, String accNum, String accName) throws Exception {
        Order o = findOrderForUpdate(orderId);
        if (o == null || !o.getUser().getUserId().equals(customerId)) throw new Exception("You are not authorized to update this order.");
        if (!"PENDING".equals(o.getStatus())) throw new Exception("Cancellation can only be requested for PENDING orders.");
        requireReason(reason, "Please enter a reason for cancelling the order.");
        boolean qrTransferReportedAndAwaitingRefund = "QR".equals(o.getPaymentMethod())
                && ("PAID".equals(o.getPaymentStatus()) || hasQrTransferNotice(orderId));
        if (qrTransferReportedAndAwaitingRefund
                && (isBlank(bank) || isBlank(accNum) || isBlank(accName))) {
            throw new Exception("Enter the bank, account number, and account holder name for the refund.");
        }
        o.setStatus("CANCEL_REQUESTED");
        o.setCancelReason(reason.trim());
        if (!qrTransferReportedAndAwaitingRefund) {
            o.setRefundBank(null);
            o.setRefundAccountNumber(null);
            o.setRefundAccountName(null);
        } else {
            o.setRefundBank(blankToNull(bank));
            o.setRefundAccountNumber(blankToNull(accNum));
            o.setRefundAccountName(blankToNull(accName));
        }
        em.merge(o);
        logAction(o.getUser(), "CANCEL_REQUESTED", orderId, "Customer requested cancellation: " + reason.trim());
    }

    @Override
    public void customerRefuseDelivery(Integer orderId, Integer customerId, String reason, String bank, String accNum, String accName) throws Exception {
        Order o = findOrderForUpdate(orderId);
        if (o == null || !o.getUser().getUserId().equals(customerId)) throw new Exception("You are not authorized to update this order.");
        if (!"DELIVERED".equals(o.getStatus())) throw new Exception("A return request can only be submitted for a DELIVERED order.");
        requireReason(reason, "Please enter a reason for returning the order.");
        if ("PAID".equals(o.getPaymentStatus()) && !"CASH".equals(o.getPaymentMethod())
                && (isBlank(bank) || isBlank(accNum) || isBlank(accName))) {
            throw new Exception("Enter the bank, account number, and account holder name for the refund.");
        }
        o.setStatus("REFUSE_REQUESTED");
        o.setRefuseReason(reason.trim());
        if ("CASH".equals(o.getPaymentMethod())) {
            o.setRefundBank(null);
            o.setRefundAccountNumber(null);
            o.setRefundAccountName(null);
        } else {
            o.setRefundBank(blankToNull(bank));
            o.setRefundAccountNumber(blankToNull(accNum));
            o.setRefundAccountName(blankToNull(accName));
        }
        em.merge(o);
        logAction(o.getUser(), "REFUSE_REQUESTED", orderId, "Customer requested a return/refund: " + reason.trim());
    }

    @Override
    public void adminProcessCancelRequest(Integer orderId, Integer actorId, boolean approve, String note) throws Exception {
        Order o = findOrderForUpdate(orderId);
        User actor = em.find(User.class, actorId);
        if (o == null || !"CANCEL_REQUESTED".equals(o.getStatus())) throw new Exception("This order has no pending cancellation request.");
        if (actor == null) throw new Exception("Staff account not found.");
        if (approve) {
            if ("QR".equals(o.getPaymentMethod()) && "UNPAID".equals(o.getPaymentStatus())
                    && hasQrTransferNotice(orderId)
                    && !"QR_PAYMENT_NOT_RECEIVED".equals(getLatestQrTransferAction(orderId))) {
                throw new Exception("Check the QR receipt before approving the cancellation request.");
            }
            restoreInventory(orderId);
            if ("PAID".equals(o.getPaymentStatus()) && !"CASH".equals(o.getPaymentMethod())) {
                o.setStatus("REFUND_PENDING");
                o.setPaymentStatus("REFUND_PENDING");
            } else {
                o.setStatus("CANCELLED");
            }
            logAction(actor, "CANCEL_APPROVED", orderId, "Cancellation approved" + (note != null ? ": " + note : ""));
        } else {
            o.setStatus("PENDING");
            o.setCancelReason(null);
            o.setRefundBank(null);
            o.setRefundAccountNumber(null);
            o.setRefundAccountName(null);
            logAction(actor, "CANCEL_REJECTED", orderId, "Cancellation request rejected" + (note != null ? ": " + note : ""));
        }
        em.merge(o);
    }

    @Override
    public void adminProcessRefuseRequest(Integer orderId, Integer actorId, boolean approve, String note) throws Exception {
        Order o = findOrderForUpdate(orderId);
        User actor = em.find(User.class, actorId);
        if (o == null || !"REFUSE_REQUESTED".equals(o.getStatus())) throw new Exception("This order has no pending return request.");
        if (actor == null) throw new Exception("Staff account not found.");
        if (approve) {
            restoreInventory(orderId);
            if ("PAID".equals(o.getPaymentStatus()) && !"CASH".equals(o.getPaymentMethod())) {
                o.setStatus("REFUND_PENDING");
                o.setPaymentStatus("REFUND_PENDING");
            } else {
                o.setStatus("RETURNED");
            }
            logAction(actor, "REFUSE_APPROVED", orderId, "Return request approved" + (note != null ? ": " + note : ""));
        } else {
            o.setStatus("COMPLETED");
            o.setRefuseReason(null);
            o.setRefundBank(null);
            o.setRefundAccountNumber(null);
            o.setRefundAccountName(null);
            logAction(actor, "REFUSE_REJECTED", orderId, "Return request rejected" + (note != null ? ": " + note : ""));
        }
        em.merge(o);
    }

    @Override
    public void adminConfirmRefunded(Integer orderId, Integer adminId) throws Exception {
        Order o = findOrderForUpdate(orderId);
        User admin = em.find(User.class, adminId);
        if (o == null) throw new Exception("Order not found.");
        if (admin == null || !"Admin".equals(admin.getRole())) throw new Exception("Only an admin can confirm a refund.");
        if (!"CARD".equals(o.getPaymentMethod()) && !"QR".equals(o.getPaymentMethod())) {
            throw new Exception("Cash orders cannot be refunded through this workflow.");
        }
        if (!"REFUND_PENDING".equals(o.getPaymentStatus())) throw new Exception("This order is not awaiting refund confirmation.");
        if (!"REJECTED".equals(o.getStatus()) && !"REFUND_PENDING".equals(o.getStatus())) {
            throw new Exception("This order is not in a valid state for refund confirmation.");
        }
        String finalStatus = null;
        if ("REFUND_PENDING".equals(o.getStatus())) {
            if (!isBlank(o.getRefuseReason())) {
                finalStatus = "RETURNED";
            } else if (!isBlank(o.getCancelReason())) {
                finalStatus = "CANCELLED";
            } else {
                throw new Exception("Could not determine the final order status after the refund.");
            }
        }
        o.setPaymentStatus("REFUNDED");
        o.setRefundedAt(new Date());
        if (finalStatus != null) o.setStatus(finalStatus);
        em.merge(o);
        logAction(admin, "REFUND_CONFIRMED", orderId, "Admin confirmed the refund transfer.");
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String blankToNull(String value) {
        return isBlank(value) ? null : value.trim();
    }

    @Override
    public int autoCancelExpiredQrOrders() {
        Date cutoff = new Date(System.currentTimeMillis() - 30L * 60L * 1000L);
        List<Order> expired = em.createQuery(
                "SELECT o FROM Order o WHERE o.status = 'PENDING' AND o.paymentMethod = 'QR' "
                        + "AND o.paymentStatus = 'UNPAID' AND o.dateOfPurchase < :cutoff "
                        + "AND NOT EXISTS (SELECT l.actionId FROM StaffActionLog l WHERE l.targetTable = 'Orders' "
                        + "AND l.targetId = o.orderId AND l.actionType = 'QR_NOTIFIED')",
                Order.class)
                .setParameter("cutoff", cutoff)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList();
        int cancelledCount = 0;
        for (Order o : expired) {
            if (!"PENDING".equals(o.getStatus()) || !"QR".equals(o.getPaymentMethod())
                    || !"UNPAID".equals(o.getPaymentStatus()) || hasQrTransferNotice(o.getOrderId())) {
                continue;
            }
            o.setStatus("CANCELLED");
            o.setCancelReason("Automatically cancelled because QR payment was not received within 30 minutes.");
            restoreInventory(o.getOrderId());
            restoreVoucher(o);
            em.merge(o);
            cancelledCount++;
        }
        return cancelledCount;
    }

}
