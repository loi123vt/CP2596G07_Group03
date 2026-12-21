package mypack.sbeans;

import jakarta.ejb.Local;
import java.util.List;
import mypack.ebeans.Salary;

@Local
public interface SalaryFacadeLocal {
    List<Salary> findByYearMonth(int year, int month);
    List<Salary> findByStaff(Integer userId);
    void generateOrRefreshMonthlyPayroll(int year, int month);
    void approveAndLockPayroll(int year, int month, Integer adminId) throws Exception;
}
