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
import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import mypack.dto.AttendanceRowDTO;
import mypack.ebeans.Salary;
import mypack.ebeans.Shift;
import mypack.ebeans.ShiftRegistration;
import mypack.ebeans.User;
import mypack.sbeans.SalaryFacadeLocal;
import mypack.sbeans.ShiftFacadeLocal;
import mypack.sbeans.UserFacadeLocal;
import mypack.utils.SecurityUtil;

@Named("shiftSalaryMB")
@ViewScoped
public class ShiftSalaryAdminMB implements Serializable {
    private static final long serialVersionUID = 1L;

    @EJB private ShiftFacadeLocal shiftFacade;
    @EJB private SalaryFacadeLocal salaryFacade;
    @EJB private UserFacadeLocal userFacade;
    @Inject private AuthMB authMB;

    private List<Shift> shifts;
    private List<User> staffList;
    private List<ShiftRegistration> registrations;
    private List<AttendanceRowDTO> attendanceRows;
    private List<Salary> payrollList;

    // Assign form
    private Integer assignStaffId;
    private Integer assignShiftId;
    private Date assignWorkDate;

    // Filter year/month/staff
    private Integer filterStaffId;
    private int selectedYear = LocalDate.now().getYear();
    private int selectedMonth = LocalDate.now().getMonthValue();

    // Bonus / deduction adjustment and payment
    private Salary adjSalary;
    private BigDecimal adjBonus = BigDecimal.ZERO;
    private BigDecimal adjDeduction = BigDecimal.ZERO;
    private String adjNote;
    private String payMethod = "BANK";

    @PostConstruct
    public void init() {
        shifts = shiftFacade.findAllShifts();
        staffList = userFacade.findByRole("Staff");
        assignWorkDate = new Date();
        loadShiftAndAttendance();
        loadPayroll();
    }

    public void loadShiftAndAttendance() {
        registrations = shiftFacade.findAllRegistrations();
        attendanceRows = shiftFacade.getAttendanceReport(filterStaffId, selectedYear, selectedMonth);
    }

    public void assignShift() {
        FacesContext fc = FacesContext.getCurrentInstance();
        try {
            if (assignStaffId == null || assignShiftId == null || assignWorkDate == null) {
                fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Please select Staff, Shift, and Work Date.", null));
                return;
            }
            shiftFacade.assignShift(assignStaffId, assignShiftId, assignWorkDate, authMB.getLoggedUser().getUserId());
            loadShiftAndAttendance();
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Shift assigned successfully.", null));
        } catch (Exception e) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, e.getMessage(), null));
        }
    }

    public void deleteRegistration(Integer regId) {
        FacesContext fc = FacesContext.getCurrentInstance();
        try {
            shiftFacade.deleteRegistration(regId);
            loadShiftAndAttendance();
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Shift assignment removed.", null));
        } catch (Exception e) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, e.getMessage(), null));
        }
    }

    public void loadPayroll() {
        payrollList = salaryFacade.findByYearMonth(selectedYear, selectedMonth);
    }

    public void calculateMonthlyPayroll() {
        salaryFacade.generateOrRefreshMonthlyPayroll(selectedYear, selectedMonth);
        loadPayroll();
        FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO,
                "Monthly payroll refreshed from attendance logs for " + selectedMonth + "/" + selectedYear, null));
    }

    public void approvePayroll() {
        FacesContext fc = FacesContext.getCurrentInstance();
        try {
            salaryFacade.approveAndLockPayroll(selectedYear, selectedMonth, authMB.getLoggedUser().getUserId());
            loadPayroll();
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Payroll finalized and locked.", null));
        } catch (Exception e) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, e.getMessage(), null));
        }
    }

    public void openAdjust(Salary s) {
        adjSalary = s;
        adjBonus = s.getBonus() != null ? s.getBonus() : BigDecimal.ZERO;
        BigDecimal penalty = s.getUser().getOvertimePenalty() != null ? s.getUser().getOvertimePenalty() : BigDecimal.ZERO;
        BigDecimal auto = penalty.multiply(BigDecimal.valueOf(s.getOvertimeCount() != null ? s.getOvertimeCount() : 0));
        BigDecimal total = s.getDeduction() != null ? s.getDeduction() : BigDecimal.ZERO;
        adjDeduction = total.subtract(auto).max(BigDecimal.ZERO); // manual part only
        adjNote = s.getNote();
    }

    public void cancelAdjust() { adjSalary = null; }

    public void saveAdjust() {
        FacesContext fc = FacesContext.getCurrentInstance();
        try {
            if (adjSalary == null) return;
            salaryFacade.updateAdjustment(adjSalary.getSalaryId(), adjBonus, adjDeduction, adjNote);
            adjSalary = null;
            loadPayroll();
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Bonus and deduction saved.", null));
        } catch (Exception e) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, e.getMessage(), null));
        }
    }

    public void markPaid(Salary s) {
        FacesContext fc = FacesContext.getCurrentInstance();
        try {
            salaryFacade.markPaid(s.getSalaryId(), payMethod);
            loadPayroll();
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Marked as paid for " + s.getUser().getFullName() + ".", null));
        } catch (Exception e) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, e.getMessage(), null));
        }
    }

    public void markMonthPaid() {
        FacesContext fc = FacesContext.getCurrentInstance();
        try {
            int n = salaryFacade.markMonthPaid(selectedYear, selectedMonth, payMethod);
            loadPayroll();
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, n + " payslip(s) marked as paid.", null));
        } catch (Exception e) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, e.getMessage(), null));
        }
    }

    public BigDecimal getTotalPayrollExpense() {
        if (payrollList == null) return BigDecimal.ZERO;
        return payrollList.stream().map(Salary::getNetAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // Staff self-service views
    public List<ShiftRegistration> getMyShifts() {
        if (!authMB.isLoggedIn()) return List.of();
        return shiftFacade.findByStaff(authMB.getLoggedUser().getUserId());
    }

    public List<Salary> getMySalaries() {
        if (!authMB.isLoggedIn()) return List.of();
        return salaryFacade.findByStaff(authMB.getLoggedUser().getUserId());
    }

    public String formatVnd(BigDecimal v) { return SecurityUtil.formatVnd(v); }

    public Salary getAdjSalary() { return adjSalary; }
    public BigDecimal getAdjBonus() { return adjBonus; }
    public void setAdjBonus(BigDecimal adjBonus) { this.adjBonus = adjBonus; }
    public BigDecimal getAdjDeduction() { return adjDeduction; }
    public void setAdjDeduction(BigDecimal adjDeduction) { this.adjDeduction = adjDeduction; }
    public String getAdjNote() { return adjNote; }
    public void setAdjNote(String adjNote) { this.adjNote = adjNote; }
    public String getPayMethod() { return payMethod; }
    public void setPayMethod(String payMethod) { this.payMethod = payMethod; }
    public List<Shift> getShifts() { return shifts; }
    public List<User> getStaffList() { return staffList; }
    public List<ShiftRegistration> getRegistrations() { return registrations; }
    public List<AttendanceRowDTO> getAttendanceRows() { return attendanceRows; }
    public List<Salary> getPayrollList() { return payrollList; }
    public Integer getAssignStaffId() { return assignStaffId; }
    public void setAssignStaffId(Integer assignStaffId) { this.assignStaffId = assignStaffId; }
    public Integer getAssignShiftId() { return assignShiftId; }
    public void setAssignShiftId(Integer assignShiftId) { this.assignShiftId = assignShiftId; }
    public Date getAssignWorkDate() { return assignWorkDate; }
    public void setAssignWorkDate(Date assignWorkDate) { this.assignWorkDate = assignWorkDate; }
    public Integer getFilterStaffId() { return filterStaffId; }
    public void setFilterStaffId(Integer filterStaffId) { this.filterStaffId = filterStaffId; }
    public int getSelectedYear() { return selectedYear; }
    public void setSelectedYear(int selectedYear) { this.selectedYear = selectedYear; }
    public int getSelectedMonth() { return selectedMonth; }
    public void setSelectedMonth(int selectedMonth) { this.selectedMonth = selectedMonth; }
}
