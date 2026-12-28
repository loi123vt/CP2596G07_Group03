package mypack.sbeans;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import mypack.dto.AttendanceRowDTO;
import mypack.ebeans.Salary;
import mypack.ebeans.User;

@Stateless
public class SalaryFacade extends AbstractFacade<Salary> implements SalaryFacadeLocal {
    @PersistenceContext(unitName = "MocMart-ejbPU")
    private EntityManager em;

    @EJB
    private UserFacadeLocal userFacade;

    @EJB
    private ShiftFacadeLocal shiftFacade;

    @Override
    protected EntityManager getEntityManager() { return em; }

    public SalaryFacade() { super(Salary.class); }

    @Override
    public List<Salary> findByYearMonth(int year, int month) {
        return em.createQuery("SELECT s FROM Salary s WHERE s.payYear = :y AND s.payMonth = :m ORDER BY s.user.userId ASC", Salary.class)
                .setParameter("y", (short) year).setParameter("m", (short) month).getResultList();
    }

    @Override
    public List<Salary> findByStaff(Integer userId) {
        return em.createQuery("SELECT s FROM Salary s WHERE s.user.userId = :uid ORDER BY s.payYear DESC, s.payMonth DESC", Salary.class)
                .setParameter("uid", userId).getResultList();
    }

    @Override
    public void generateOrRefreshMonthlyPayroll(int year, int month) {
        List<User> staffList = userFacade.findByRole("Staff");
        for (User staff : staffList) {
            List<Salary> existing = em.createQuery("SELECT s FROM Salary s WHERE s.user.userId = :uid AND s.payYear = :y AND s.payMonth = :m", Salary.class)
                    .setParameter("uid", staff.getUserId()).setParameter("y", (short) year).setParameter("m", (short) month).getResultList();
            Salary sal = existing.isEmpty() ? new Salary() : existing.get(0);
            if (!"DRAFT".equals(sal.getStatus()) && sal.getSalaryId() != null) {
                continue;
            }
            List<AttendanceRowDTO> attRows = shiftFacade.getAttendanceReport(staff.getUserId(), year, month);
            BigDecimal totalHours = BigDecimal.ZERO;
            int otCount = 0;
            for (AttendanceRowDTO r : attRows) {
                totalHours = totalHours.add(r.getValidHours());
                if (r.isOvertime()) otCount++;
            }
            BigDecimal rate = staff.getHourlyRate() != null ? staff.getHourlyRate() : BigDecimal.ZERO;
            BigDecimal penaltyPerOt = staff.getOvertimePenalty() != null ? staff.getOvertimePenalty() : BigDecimal.ZERO;
            BigDecimal base = totalHours.multiply(rate).setScale(0, RoundingMode.HALF_UP);
            // Keep the manual deduction typed by Admin: old total deduction minus the old automatic overtime penalty.
            BigDecimal manualDeduction = BigDecimal.ZERO;
            if (sal.getSalaryId() != null) {
                BigDecimal oldAuto = penaltyPerOt.multiply(BigDecimal.valueOf(sal.getOvertimeCount() != null ? sal.getOvertimeCount() : 0));
                BigDecimal oldDeduction = sal.getDeduction() != null ? sal.getDeduction() : BigDecimal.ZERO;
                manualDeduction = oldDeduction.subtract(oldAuto).max(BigDecimal.ZERO);
            }
            BigDecimal deduction = penaltyPerOt.multiply(BigDecimal.valueOf(otCount)).add(manualDeduction);
            BigDecimal net = base.add(sal.getBonus() != null ? sal.getBonus() : BigDecimal.ZERO).subtract(deduction);
            if (net.compareTo(BigDecimal.ZERO) < 0) net = BigDecimal.ZERO;

            sal.setUser(staff);
            sal.setPayYear((short) year);
            sal.setPayMonth((short) month);
            sal.setTotalHours(totalHours);
            sal.setOvertimeCount(otCount);
            sal.setHourlyRate(rate);
            sal.setBaseAmount(base);
            sal.setDeduction(deduction);
            sal.setNetAmount(net);
            if (sal.getSalaryId() == null) em.persist(sal);
            else em.merge(sal);
        }
    }

    @Override
    public void approveAndLockPayroll(int year, int month, Integer adminId) throws Exception {
        LocalDate now = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        LocalDate endOfTarget = LocalDate.of(year, month, 1).withDayOfMonth(LocalDate.of(year, month, 1).lengthOfMonth());
        if (!now.isAfter(endOfTarget)) {
            throw new Exception("Month " + month + "/" + year + " has not ended; payroll cannot be finalized yet.");
        }
        generateOrRefreshMonthlyPayroll(year, month);
        User admin = em.find(User.class, adminId);
        List<Salary> list = findByYearMonth(year, month);
        for (Salary s : list) {
            if ("DRAFT".equals(s.getStatus())) {
                s.setStatus("APPROVED");
                s.setApprovedBy(admin);
                s.setApprovedAt(new Date());
                em.merge(s);
            }
        }
    }

    @Override
    public void updateAdjustment(Integer salaryId, BigDecimal bonus, BigDecimal manualDeduction, String note) throws Exception {
        Salary s = em.find(Salary.class, salaryId);
        if (s == null) throw new Exception("Salary record not found.");
        if (!"DRAFT".equals(s.getStatus())) {
            throw new Exception("Only a draft payroll can be adjusted. This one is already " + s.getStatus() + ".");
        }
        BigDecimal b = bonus != null ? bonus : BigDecimal.ZERO;
        BigDecimal d = manualDeduction != null ? manualDeduction : BigDecimal.ZERO;
        if (b.signum() < 0 || d.signum() < 0) throw new Exception("Bonus and deduction must not be negative.");
        if (note != null && note.length() > 200) throw new Exception("Note must not exceed 200 characters.");
        BigDecimal penalty = s.getUser().getOvertimePenalty() != null ? s.getUser().getOvertimePenalty() : BigDecimal.ZERO;
        BigDecimal auto = penalty.multiply(BigDecimal.valueOf(s.getOvertimeCount() != null ? s.getOvertimeCount() : 0));
        BigDecimal totalDeduction = auto.add(d);
        BigDecimal net = s.getBaseAmount().add(b).subtract(totalDeduction);
        if (net.signum() < 0) net = BigDecimal.ZERO;
        s.setBonus(b);
        s.setDeduction(totalDeduction);
        s.setNetAmount(net);
        s.setNote(note == null || note.isBlank() ? null : note.trim());
        em.merge(s);
    }

    @Override
    public void markPaid(Integer salaryId, String paymentMethod) throws Exception {
        Salary s = em.find(Salary.class, salaryId);
        if (s == null) throw new Exception("Salary record not found.");
        if (!"APPROVED".equals(s.getStatus())) {
            throw new Exception("Only a finalized (APPROVED) payroll can be marked as paid.");
        }
        s.setStatus("PAID");
        s.setPaidAt(new Date());
        s.setPaymentMethod(paymentMethod == null || paymentMethod.isBlank() ? "BANK" : paymentMethod.trim());
        em.merge(s);
    }

    @Override
    public int markMonthPaid(int year, int month, String paymentMethod) throws Exception {
        int n = 0;
        for (Salary s : findByYearMonth(year, month)) {
            if ("APPROVED".equals(s.getStatus())) {
                markPaid(s.getSalaryId(), paymentMethod);
                n++;
            }
        }
        if (n == 0) throw new Exception("No finalized payroll to pay for " + month + "/" + year + ".");
        return n;
    }
}
