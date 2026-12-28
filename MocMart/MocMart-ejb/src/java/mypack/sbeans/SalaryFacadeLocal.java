package mypack.sbeans;

import jakarta.ejb.Local;
import java.math.BigDecimal;
import java.util.List;
import mypack.ebeans.Salary;

@Local
public interface SalaryFacadeLocal {
    List<Salary> findByYearMonth(int year, int month);
    List<Salary> findByStaff(Integer userId);
    void generateOrRefreshMonthlyPayroll(int year, int month);
    void approveAndLockPayroll(int year, int month, Integer adminId) throws Exception;
    void updateAdjustment(Integer salaryId, BigDecimal bonus, BigDecimal manualDeduction, String note) throws Exception;
    void markPaid(Integer salaryId, String paymentMethod) throws Exception;
    int markMonthPaid(int year, int month, String paymentMethod) throws Exception;
}
