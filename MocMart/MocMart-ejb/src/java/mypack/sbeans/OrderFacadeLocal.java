package mypack.sbeans;

import jakarta.ejb.Local;
import java.util.List;
import mypack.dto.CartItemDTO;
import mypack.ebeans.Order;
import mypack.ebeans.OrderDetail;
import mypack.ebeans.StaffActionLog;

@Local
public interface OrderFacadeLocal {
    Order find(Object id);
    List<Order> findAll();
    List<Order> findByUser(Integer userId);
    List<Order> searchOrders(String status, String keyword);
    List<OrderDetail> getOrderDetails(Integer orderId);
    List<StaffActionLog> getOrderTimeline(Integer orderId);
    Order placeOrder(Integer userId, List<CartItemDTO> items, String shippingMethod,
                     String shippingAddress, String receiverPhone, String voucherCode,
                     String paymentMethod, String cardNumber, String cardExpiry) throws Exception;
    void adminUpdateStatus(Integer orderId, Integer staffUserId, String newStatus, String reason) throws Exception;
    void adminVerifyQrPayment(Integer orderId, Integer staffUserId) throws Exception;
    void adminVerifyQrNotReceived(Integer orderId, Integer staffUserId) throws Exception;
    boolean customerHasPendingQrTransferNotice(Integer orderId, Integer customerId);
    void customerConfirmReceived(Integer orderId, Integer customerId) throws Exception;
    void customerRequestCancel(Integer orderId, Integer customerId, String reason, String bank, String accNum, String accName) throws Exception;
    void customerRefuseDelivery(Integer orderId, Integer customerId, String reason, String bank, String accNum, String accName) throws Exception;
    void adminProcessCancelRequest(Integer orderId, Integer actorId, boolean approve, String note) throws Exception;
    void adminProcessRefuseRequest(Integer orderId, Integer actorId, boolean approve, String note) throws Exception;
    void adminConfirmRefunded(Integer orderId, Integer adminId) throws Exception;
    void customerMarkQrTransferred(Integer orderId, Integer customerId) throws Exception;
    int autoCancelExpiredQrOrders();
}
