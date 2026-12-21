package mypack.ebeans;

import jakarta.persistence.*;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

@Entity
@Table(name = "Orders")
public class Order implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "OrderID")
    private Integer orderId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "UserID", referencedColumnName = "UserID")
    private User user;

    @ManyToOne
    @JoinColumn(name = "VoucherID", referencedColumnName = "VoucherID")
    private Voucher voucher;

    @Column(name = "DateOfPurchase", nullable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private Date dateOfPurchase = new Date();

    @Column(name = "Amount", nullable = false, precision = 14, scale = 0)
    private BigDecimal amount = BigDecimal.ZERO;

    @Column(name = "Status", nullable = false, length = 20)
    private String status = "PENDING";

    @Column(name = "PaymentMethod", nullable = false, length = 10)
    private String paymentMethod; // QR, CARD, CASH

    @Column(name = "PaymentStatus", nullable = false, length = 15)
    private String paymentStatus = "UNPAID"; // UNPAID, PAID, REFUND_PENDING, REFUNDED

    @Column(name = "RefundedAt")
    @Temporal(TemporalType.TIMESTAMP)
    private Date refundedAt;

    @Column(name = "ShippingMethod", nullable = false, length = 20)
    private String shippingMethod; // EXPRESS, FAST, STANDARD

    @Column(name = "ShippingFee", nullable = false, precision = 12, scale = 0)
    private BigDecimal shippingFee = BigDecimal.ZERO;

    @Column(name = "ShippingAddress", nullable = false, length = 250)
    private String shippingAddress;

    @Column(name = "ReceiverPhone", nullable = false, length = 15)
    private String receiverPhone;

    @Column(name = "VoucherDiscount", nullable = false, precision = 12, scale = 0)
    private BigDecimal voucherDiscount = BigDecimal.ZERO;

    @Column(name = "RejectReason", length = 200)
    private String rejectReason;

    @Column(name = "CancelReason", length = 200)
    private String cancelReason;

    @Column(name = "RefuseReason", length = 200)
    private String refuseReason;

    @Column(name = "RefundBank", length = 100)
    private String refundBank;

    @Column(name = "RefundAccountNumber", length = 30)
    private String refundAccountNumber;

    @Column(name = "RefundAccountName", length = 100)
    private String refundAccountName;

    @Column(name = "CreditCardNumber", length = 19)
    private String creditCardNumber;

    @Column(name = "CreditCardExpiry", length = 5)
    private String creditCardExpiry;

    @Column(name = "BillDate", nullable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private Date billDate = new Date();

    public Order() {}

    public String getOrderCode() {
        if (orderId == null) return "MM-00000";
        return String.format("MM-%05d", orderId);
    }

    public Integer getOrderId() { return orderId; }
    public void setOrderId(Integer orderId) { this.orderId = orderId; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public Voucher getVoucher() { return voucher; }
    public void setVoucher(Voucher voucher) { this.voucher = voucher; }
    public Date getDateOfPurchase() { return dateOfPurchase; }
    public void setDateOfPurchase(Date dateOfPurchase) { this.dateOfPurchase = dateOfPurchase; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
    public Date getRefundedAt() { return refundedAt; }
    public void setRefundedAt(Date refundedAt) { this.refundedAt = refundedAt; }
    public String getShippingMethod() { return shippingMethod; }
    public void setShippingMethod(String shippingMethod) { this.shippingMethod = shippingMethod; }
    public BigDecimal getShippingFee() { return shippingFee; }
    public void setShippingFee(BigDecimal shippingFee) { this.shippingFee = shippingFee; }
    public String getShippingAddress() { return shippingAddress; }
    public void setShippingAddress(String shippingAddress) { this.shippingAddress = shippingAddress; }
    public String getReceiverPhone() { return receiverPhone; }
    public void setReceiverPhone(String receiverPhone) { this.receiverPhone = receiverPhone; }
    public BigDecimal getVoucherDiscount() { return voucherDiscount; }
    public void setVoucherDiscount(BigDecimal voucherDiscount) { this.voucherDiscount = voucherDiscount; }
    public String getRejectReason() { return rejectReason; }
    public void setRejectReason(String rejectReason) { this.rejectReason = rejectReason; }
    public String getCancelReason() { return cancelReason; }
    public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }
    public String getRefuseReason() { return refuseReason; }
    public void setRefuseReason(String refuseReason) { this.refuseReason = refuseReason; }
    public String getRefundBank() { return refundBank; }
    public void setRefundBank(String refundBank) { this.refundBank = refundBank; }
    public String getRefundAccountNumber() { return refundAccountNumber; }
    public void setRefundAccountNumber(String refundAccountNumber) { this.refundAccountNumber = refundAccountNumber; }
    public String getRefundAccountName() { return refundAccountName; }
    public void setRefundAccountName(String refundAccountName) { this.refundAccountName = refundAccountName; }
    public String getCreditCardNumber() { return creditCardNumber; }
    public void setCreditCardNumber(String creditCardNumber) { this.creditCardNumber = creditCardNumber; }
    public String getCreditCardExpiry() { return creditCardExpiry; }
    public void setCreditCardExpiry(String creditCardExpiry) { this.creditCardExpiry = creditCardExpiry; }
    public Date getBillDate() { return billDate; }
    public void setBillDate(Date billDate) { this.billDate = billDate; }
}
