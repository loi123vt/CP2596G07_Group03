package mypack.sbeans;

import jakarta.ejb.Local;
import java.util.Date;
import java.util.List;
import mypack.dto.AttendanceRowDTO;
import mypack.ebeans.Shift;
import mypack.ebeans.ShiftRegistration;

@Local
public interface ShiftFacadeLocal {
    List<Shift> findAllShifts();
    Shift findShift(Integer id);
    List<ShiftRegistration> findAllRegistrations();
    List<ShiftRegistration> findByStaff(Integer userId);
    ShiftRegistration findActiveShiftNow(Integer userId);
    void assignShift(Integer staffId, Integer shiftId, Date workDate, Integer adminId) throws Exception;
    void deleteRegistration(Integer regId) throws Exception;
    List<AttendanceRowDTO> getAttendanceReport(Integer staffId, int year, int month);
}
