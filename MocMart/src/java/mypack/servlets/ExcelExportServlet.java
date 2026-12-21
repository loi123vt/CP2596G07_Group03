package mypack.servlets;

import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import mypack.dto.AttendanceRowDTO;
import mypack.ebeans.*;
import mypack.sbeans.*;

@WebServlet(name = "ExcelExportServlet", urlPatterns = {"/admin/export-excel"})
public class ExcelExportServlet extends HttpServlet {

    @EJB private OrderFacadeLocal orderFacade;
    @EJB private ProductFacadeLocal productFacade;
    @EJB private SalaryFacadeLocal salaryFacade;
    @EJB private UserFacadeLocal userFacade;
    @EJB private BrandFacadeLocal brandFacade;
    @EJB private CategoryFacadeLocal categoryFacade;
    @EJB private VoucherFacadeLocal voucherFacade;
    @EJB private ShiftFacadeLocal shiftFacade;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession(false);
        User user = (session != null) ? (User) session.getAttribute("loggedUser") : null;
        if (user == null || (!"Admin".equals(user.getRole()) && !"my-salary".equals(req.getParameter("type")))) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        String type = req.getParameter("type");
        if (type == null || type.isBlank()) type = "orders";
        SimpleDateFormat df = new SimpleDateFormat("dd/MM/yyyy");
        SimpleDateFormat dtf = new SimpleDateFormat("dd/MM/yyyy HH:mm");

        resp.setCharacterEncoding(StandardCharsets.UTF_8.name());
        resp.setContentType("application/vnd.ms-excel; charset=UTF-8");
        resp.setHeader("Content-Disposition", "attachment; filename=\"MocMart_" + type + "_" + LocalDate.now() + ".xls\"");

        try (PrintWriter out = resp.getWriter()) {
            out.write('\uFEFF');
            out.println("<html><head><meta charset='UTF-8'><style>th{background:#421F06;color:#FFF;font-weight:bold;padding:6px;}td{padding:5px;border:1px solid #CCC;}</style></head><body><table border='1'>");

            switch (type) {
                case "products" -> {
                    out.println("<tr><th>ID</th><th>Product Name</th><th>Category</th><th>Brand</th><th>Unit</th><th>Stock</th><th>Unit Price (VND)</th><th>Promo</th><th>Status</th></tr>");
                    for (Product p : productFacade.findAll()) {
                        out.printf("<tr><td>%d</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%d</td><td>%s</td><td>%s</td><td>%s</td></tr>%n",
                                p.getProductId(), esc(p.getProductName()), esc(p.getCategory().getCategoryName()),
                                esc(p.getBrand().getBrandName()), esc(p.getUnit()), p.getQuantity(),
                                p.getUnitCost().toPlainString(), esc(p.getActivePromoType()),
                                Boolean.TRUE.equals(p.getActive()) ? "Active" : "Hidden");
                    }
                }
                case "users" -> {
                    out.println("<tr><th>Code</th><th>Username</th><th>Full Name</th><th>Role</th><th>Email</th><th>Phone</th><th>Status</th><th>Created</th></tr>");
                    for (User u : userFacade.findAll()) {
                        out.printf("<tr><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td></tr>%n",
                                esc(u.getCustomerCode()), esc(u.getUsername()), esc(u.getDisplayName()), esc(u.getRole()),
                                esc(u.getEmail()), esc(u.getPrimaryPhone()), Boolean.TRUE.equals(u.getActive()) ? "Active" : "Locked",
                                fmt(u.getCreatedAt(), df));
                    }
                }
                case "brands" -> {
                    out.println("<tr><th>ID</th><th>Brand Name</th><th>Product Count</th></tr>");
                    for (Brand b : brandFacade.findAll()) {
                        out.printf("<tr><td>%d</td><td>%s</td><td>%d</td></tr>%n",
                                b.getBrandId(), esc(b.getBrandName()), brandFacade.countProducts(b.getBrandId()));
                    }
                }
                case "categories" -> {
                    out.println("<tr><th>ID</th><th>Category Name</th><th>Product Count</th></tr>");
                    for (Category c : categoryFacade.findAll()) {
                        out.printf("<tr><td>%d</td><td>%s</td><td>%d</td></tr>%n",
                                c.getCategoryId(), esc(c.getCategoryName()), categoryFacade.countProducts(c.getCategoryId()));
                    }
                }
                case "vouchers" -> {
                    out.println("<tr><th>Code</th><th>Type</th><th>Value</th><th>Min Order</th><th>Used/Limit</th><th>Total Discount (VND)</th><th>Status</th></tr>");
                    for (Voucher v : voucherFacade.findAll()) {
                        out.printf("<tr><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%d/%d</td><td>%s</td><td>%s</td></tr>%n",
                                esc(v.getCode()), esc(v.getDiscountType()), v.getDiscountValue().toPlainString(),
                                v.getMinOrderAmount().toPlainString(), v.getUsedCount(), v.getUsageLimit(),
                                voucherFacade.getTotalDiscountGiven(v.getVoucherId()).toPlainString(), esc(v.getLifecycleStatus()));
                    }
                }
                case "attendance" -> {
                    int year = parseIntOr(req.getParameter("year"), LocalDate.now().getYear());
                    int month = parseIntOr(req.getParameter("month"), LocalDate.now().getMonthValue());
                    out.println("<tr><th>Staff</th><th>Position</th><th>Work Date</th><th>Shift</th><th>Check-In</th><th>Check-Out</th><th>Valid Hours</th><th>Overtime</th><th>Note</th></tr>");
                    for (AttendanceRowDTO r : shiftFacade.getAttendanceReport(null, year, month)) {
                        out.printf("<tr><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td></tr>%n",
                                esc(r.getStaffName()), esc(r.getPosition()), fmt(r.getWorkDate(), df), esc(r.getShiftName()),
                                fmt(r.getLoginTime(), dtf), fmt(r.getLogoutTime(), dtf), r.getValidHours().toPlainString(),
                                r.isOvertime() ? "Yes" : "No", esc(r.getSystemNote()));
                    }
                }
                case "salary", "my-salary" -> {
                    int year = parseIntOr(req.getParameter("year"), LocalDate.now().getYear());
                    int month = parseIntOr(req.getParameter("month"), LocalDate.now().getMonthValue());
                    List<Salary> list = "my-salary".equals(type) ? salaryFacade.findByStaff(user.getUserId()) : salaryFacade.findByYearMonth(year, month);
                    out.println("<tr><th>Staff</th><th>Position</th><th>Period</th><th>Valid Hours</th><th>OT Count</th><th>Hourly Rate</th><th>Deduction</th><th>Net Salary (VND)</th><th>Status</th></tr>");
                    for (Salary s : list) {
                        out.printf("<tr><td>%s</td><td>%s</td><td>%02d/%d</td><td>%s</td><td>%d</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td></tr>%n",
                                esc(s.getUser().getDisplayName()), esc(s.getUser().getPosition()), s.getPayMonth(), s.getPayYear(),
                                s.getTotalHours().toPlainString(), s.getOvertimeCount(), s.getHourlyRate().toPlainString(),
                                s.getDeduction().toPlainString(), s.getNetAmount().toPlainString(), esc(s.getStatus()));
                    }
                }
                default -> {
                    out.println("<tr><th>Order Code</th><th>Customer</th><th>Phone</th><th>Date</th><th>Payment</th><th>Shipping</th><th>Shipping Fee</th><th>Voucher Discount</th><th>Total (VND)</th><th>Status</th></tr>");
                    for (Order o : orderFacade.findAll()) {
                        out.printf("<tr><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%s (%s)</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td></tr>%n",
                                esc(o.getOrderCode()), esc(o.getUser().getDisplayName()), esc(o.getReceiverPhone()),
                                fmt(o.getDateOfPurchase(), dtf), esc(o.getPaymentMethod()), esc(o.getPaymentStatus()),
                                esc(o.getShippingMethod()), o.getShippingFee().toPlainString(), o.getVoucherDiscount().toPlainString(),
                                o.getAmount().toPlainString(), esc(o.getStatus()));
                    }
                }
            }
            out.println("</table></body></html>");
        }
    }

    private String fmt(Date d, SimpleDateFormat f) { return d == null ? "" : f.format(d); }
    private int parseIntOr(String v, int def) { try { return Integer.parseInt(v); } catch (Exception e) { return def; } }
    private String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
