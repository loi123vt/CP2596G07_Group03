package mypack.mbeans;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.EJB;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Named;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import mypack.ebeans.*;
import mypack.sbeans.*;
import mypack.utils.SecurityUtil;

@Named("dashboardMB")
@ViewScoped
public class DashboardMB implements Serializable {
    private static final long serialVersionUID = 1L;

    @EJB private OrderFacadeLocal orderFacade;
    @EJB private ProductFacadeLocal productFacade;
    @EJB private SalaryFacadeLocal salaryFacade;
    @EJB private UserFacadeLocal userFacade;

    private int selectedYear = LocalDate.now().getYear();
    private int selectedMonth = LocalDate.now().getMonthValue();

    private BigDecimal monthlyRevenue = BigDecimal.ZERO;
    private long totalOrders;
    private long totalProducts;
    private long totalCustomers;
    private BigDecimal totalRevenue = BigDecimal.ZERO;
    private long pendingOrders;
    private long cancelRequests;
    private BigDecimal monthlyPayroll = BigDecimal.ZERO;
    private List<Product> lowStockProducts;
    private List<Order> urgentOrders;

    private String revenueChartLabelsJson = "[]";
    private String revenueChartValuesJson = "[]";
    private String categoryLabelsJson = "[]";
    private String categoryValuesJson = "[]";
    private String brandLabelsJson = "[]";
    private String brandValuesJson = "[]";
    private String topCategory = "—";
    private String topBrand = "—";

    @PostConstruct
    public void init() {
        refresh();
    }

    public void refresh() {
        ZoneId vn = ZoneId.of("Asia/Ho_Chi_Minh");
        List<Order> allOrders = orderFacade.findAll();
        totalOrders = allOrders.size();
        totalProducts = productFacade.count();
        totalCustomers = userFacade.countByRole("Customer");
        totalRevenue = BigDecimal.ZERO;
        pendingOrders = allOrders.stream().filter(o -> "PENDING".equals(o.getStatus())).count();
        cancelRequests = allOrders.stream().filter(o -> "CANCEL_REQUESTED".equals(o.getStatus()) || "REFUSE_REQUESTED".equals(o.getStatus())).count();

        urgentOrders = new ArrayList<>();
        for (Order o : allOrders) {
            if ("CANCEL_REQUESTED".equals(o.getStatus()) || "REFUSE_REQUESTED".equals(o.getStatus())
                    || ("PENDING".equals(o.getStatus()) && "QR".equals(o.getPaymentMethod()))) {
                urgentOrders.add(o);
            }
        }
        if (urgentOrders.size() > 8) urgentOrders = urgentOrders.subList(0, 8);

        lowStockProducts = productFacade.findLowStockProducts();

        // Monthly revenue (DELIVERED or COMPLETED, excluding shippingFee)
        monthlyRevenue = BigDecimal.ZERO;
        Map<Integer, BigDecimal> dayRevenue = new TreeMap<>();
        Map<String, BigDecimal> catRev = new LinkedHashMap<>();
        Map<String, BigDecimal> brandRev = new LinkedHashMap<>();

        for (Order o : allOrders) {
            if (!"DELIVERED".equals(o.getStatus()) && !"COMPLETED".equals(o.getStatus())) continue;
            if (o.getDateOfPurchase() == null) continue;
            // All-time revenue (delivered or completed orders, shipping fee excluded)
            BigDecimal allFee = o.getShippingFee() != null ? o.getShippingFee() : BigDecimal.ZERO;
            BigDecimal allNet = o.getAmount().subtract(allFee);
            if (allNet.signum() > 0) totalRevenue = totalRevenue.add(allNet);
            LocalDate ld = o.getDateOfPurchase().toInstant().atZone(vn).toLocalDate();
            if (ld.getYear() == selectedYear && ld.getMonthValue() == selectedMonth) {
                BigDecimal fee = o.getShippingFee() != null ? o.getShippingFee() : BigDecimal.ZERO;
                BigDecimal netMerch = o.getAmount().subtract(fee);
                if (netMerch.compareTo(BigDecimal.ZERO) < 0) netMerch = BigDecimal.ZERO;
                monthlyRevenue = monthlyRevenue.add(netMerch);
                dayRevenue.merge(ld.getDayOfMonth(), netMerch, BigDecimal::add);

                for (OrderDetail od : orderFacade.getOrderDetails(o.getOrderId())) {
                    String cname = od.getProduct().getCategory().getCategoryName();
                    String bname = od.getProduct().getBrand().getBrandName();
                    catRev.merge(cname, od.getLineTotal(), BigDecimal::add);
                    brandRev.merge(bname, od.getLineTotal(), BigDecimal::add);
                }
            }
        }

        List<Salary> salaries = salaryFacade.findByYearMonth(selectedYear, selectedMonth);
        monthlyPayroll = salaries.stream().map(Salary::getNetAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        // Build Chart.js JSON strings
        List<String> dLabels = new ArrayList<>();
        List<Long> dVals = new ArrayList<>();
        for (Map.Entry<Integer, BigDecimal> e : dayRevenue.entrySet()) {
            dLabels.add("Day " + e.getKey());
            dVals.add(e.getValue().longValue());
        }
        revenueChartLabelsJson = toJsonStrArray(dLabels);
        revenueChartValuesJson = toJsonNumArray(dVals);

        topCategory = findTopKey(catRev);
        topBrand = findTopKey(brandRev);
        categoryLabelsJson = toJsonStrArray(new ArrayList<>(catRev.keySet()));
        categoryValuesJson = toJsonNumArray(catRev.values().stream().map(BigDecimal::longValue).toList());
        brandLabelsJson = toJsonStrArray(new ArrayList<>(brandRev.keySet()));
        brandValuesJson = toJsonNumArray(brandRev.values().stream().map(BigDecimal::longValue).toList());
    }

    private String findTopKey(Map<String, BigDecimal> map) {
        return map.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("—");
    }

    private String toJsonStrArray(List<String> list) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append("\"").append(list.get(i).replace("\"", "\\\"")).append("\"");
        }
        return sb.append("]").toString();
    }

    private String toJsonNumArray(List<Long> list) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(list.get(i));
        }
        return sb.append("]").toString();
    }

    public String formatVnd(BigDecimal v) { return SecurityUtil.formatVnd(v); }

    public int getSelectedYear() { return selectedYear; }
    public void setSelectedYear(int selectedYear) { this.selectedYear = selectedYear; }
    public int getSelectedMonth() { return selectedMonth; }
    public void setSelectedMonth(int selectedMonth) { this.selectedMonth = selectedMonth; }
    public BigDecimal getMonthlyRevenue() { return monthlyRevenue; }
    public long getTotalOrders() { return totalOrders; }
    public long getTotalProducts() { return totalProducts; }
    public long getTotalCustomers() { return totalCustomers; }
    public BigDecimal getTotalRevenue() { return totalRevenue; }
    public long getPendingOrders() { return pendingOrders; }
    public long getCancelRequests() { return cancelRequests; }
    public BigDecimal getMonthlyPayroll() { return monthlyPayroll; }
    public List<Product> getLowStockProducts() { return lowStockProducts; }
    public List<Order> getUrgentOrders() { return urgentOrders; }
    public String getRevenueChartLabelsJson() { return revenueChartLabelsJson; }
    public String getRevenueChartValuesJson() { return revenueChartValuesJson; }
    public String getCategoryLabelsJson() { return categoryLabelsJson; }
    public String getCategoryValuesJson() { return categoryValuesJson; }
    public String getBrandLabelsJson() { return brandLabelsJson; }
    public String getBrandValuesJson() { return brandValuesJson; }
    public String getTopCategory() { return topCategory; }
    public String getTopBrand() { return topBrand; }
}
