package mypack.sbeans;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import mypack.dto.AttendanceRowDTO;
import mypack.ebeans.LoginLog;
import mypack.ebeans.Shift;
import mypack.ebeans.ShiftRegistration;
import mypack.ebeans.User;

@Stateless
public class ShiftFacade extends AbstractFacade<ShiftRegistration> implements ShiftFacadeLocal {
    @PersistenceContext(unitName = "MocMart-ejbPU")
    private EntityManager em;

    @Override
    protected EntityManager getEntityManager() { return em; }

    public ShiftFacade() { super(ShiftRegistration.class); }

    @Override
    public List<Shift> findAllShifts() {
        return em.createQuery("SELECT s FROM Shift s WHERE s.active = true ORDER BY s.startTime ASC", Shift.class).getResultList();
    }

    @Override
    public Shift findShift(Integer id) {
        return em.find(Shift.class, id);
    }

    @Override
    public List<ShiftRegistration> findAllRegistrations() {
        return em.createQuery("SELECT sr FROM ShiftRegistration sr ORDER BY sr.workDate DESC, sr.shift.startTime ASC", ShiftRegistration.class).getResultList();
    }

    @Override
    public List<ShiftRegistration> findByStaff(Integer userId) {
        return em.createQuery("SELECT sr FROM ShiftRegistration sr WHERE sr.user.userId = :uid ORDER BY sr.workDate DESC", ShiftRegistration.class)
                .setParameter("uid", userId).getResultList();
    }

    @Override
    public ShiftRegistration findActiveShiftNow(Integer userId) {
        ZoneId vn = ZoneId.of("Asia/Ho_Chi_Minh");
        LocalDate today = LocalDate.now(vn);
        LocalTime now = LocalTime.now(vn);
        Date sqlToday = java.sql.Date.valueOf(today);

        List<ShiftRegistration> list = em.createQuery(
                "SELECT sr FROM ShiftRegistration sr WHERE sr.user.userId = :uid AND sr.workDate = :wd AND sr.status = 'APPROVED'",
                ShiftRegistration.class).setParameter("uid", userId).setParameter("wd", sqlToday).getResultList();
        for (ShiftRegistration sr : list) {
            LocalTime start = sr.getShift().getStartTime().toLocalTime();
            LocalTime end = sr.getShift().getEndTime().toLocalTime();
            if (!now.isBefore(start) && !now.isAfter(end)) {
                return sr;
            }
        }
        return null;
    }

    @Override
    public void assignShift(Integer staffId, Integer shiftId, Date workDate, Integer adminId) throws Exception {
        ZoneId vn = ZoneId.of("Asia/Ho_Chi_Minh");
        LocalDate target = new java.sql.Date(workDate.getTime()).toLocalDate();
        if (target.isBefore(LocalDate.now(vn))) {
            throw new Exception("A shift cannot be assigned to a past date.");
        }
        Long exists = em.createQuery("SELECT COUNT(sr) FROM ShiftRegistration sr WHERE sr.user.userId = :uid AND sr.workDate = :wd", Long.class)
                .setParameter("uid", staffId).setParameter("wd", workDate).getSingleResult();
        if (exists != null && exists > 0) {
            throw new Exception("This staff member already has a shift on the selected date.");
        }
        User staff = em.find(User.class, staffId);
        Shift shift = em.find(Shift.class, shiftId);
        User admin = em.find(User.class, adminId);
        ShiftRegistration sr = new ShiftRegistration();
        sr.setUser(staff);
        sr.setShift(shift);
        sr.setWorkDate(workDate);
        sr.setStatus("APPROVED");
        sr.setReviewedBy(admin);
        sr.setReviewedAt(new Date());
        em.persist(sr);
    }

    @Override
    public void deleteRegistration(Integer regId) throws Exception {
        ShiftRegistration sr = em.find(ShiftRegistration.class, regId);
        if (sr == null) return;
        ZoneId vn = ZoneId.of("Asia/Ho_Chi_Minh");
        LocalDate d = new java.sql.Date(sr.getWorkDate().getTime()).toLocalDate();
        if (!d.isAfter(LocalDate.now(vn))) {
            throw new Exception("An ongoing or completed shift cannot be deleted.");
        }
        em.remove(sr);
    }

    @Override
    public List<AttendanceRowDTO> getAttendanceReport(Integer staffId, int year, int month) {
        ZoneId vn = ZoneId.of("Asia/Ho_Chi_Minh");
        LocalDate firstDay = LocalDate.of(year, month, 1);
        LocalDate lastDay = firstDay.withDayOfMonth(firstDay.lengthOfMonth());

        StringBuilder jpql = new StringBuilder("SELECT sr FROM ShiftRegistration sr WHERE sr.status = 'APPROVED' AND sr.workDate BETWEEN :d1 AND :d2");
        if (staffId != null && staffId > 0) jpql.append(" AND sr.user.userId = :uid");
        jpql.append(" ORDER BY sr.workDate DESC, sr.user.userId ASC");

        var q = em.createQuery(jpql.toString(), ShiftRegistration.class)
                .setParameter("d1", java.sql.Date.valueOf(firstDay))
                .setParameter("d2", java.sql.Date.valueOf(lastDay));
        if (staffId != null && staffId > 0) q.setParameter("uid", staffId);

        List<ShiftRegistration> regs = q.getResultList();
        List<AttendanceRowDTO> rows = new ArrayList<>();
        for (ShiftRegistration sr : regs) {
            AttendanceRowDTO dto = new AttendanceRowDTO();
            dto.setUserId(sr.getUser().getUserId());
            dto.setStaffName(sr.getUser().getDisplayName());
            dto.setPosition(sr.getUser().getPosition());
            dto.setWorkDate(sr.getWorkDate());
            dto.setShiftName(sr.getShift().getShiftName());
            dto.setShiftWindow(sr.getShift().getStartTime().toString().substring(0, 5) + " - " + sr.getShift().getEndTime().toString().substring(0, 5));

            LocalDate wd = new java.sql.Date(sr.getWorkDate().getTime()).toLocalDate();
            Date dayStart = Date.from(wd.atStartOfDay(vn).toInstant());
            Date dayEnd = Date.from(wd.plusDays(1).atStartOfDay(vn).toInstant());

            List<LoginLog> logs = em.createQuery(
                    "SELECT l FROM LoginLog l WHERE l.user.userId = :uid AND l.loginTime >= :s AND l.loginTime < :e ORDER BY l.loginTime ASC",
                    LoginLog.class).setParameter("uid", sr.getUser().getUserId())
                    .setParameter("s", dayStart).setParameter("e", dayEnd).getResultList();

            if (!logs.isEmpty()) {
                LoginLog first = logs.get(0);
                LoginLog last = logs.get(logs.size() - 1);
                dto.setLoginTime(first.getLoginTime());
                LocalTime shiftStart = sr.getShift().getStartTime().toLocalTime();
                LocalTime shiftEnd = sr.getShift().getEndTime().toLocalTime();
                LocalTime inTime = first.getLoginTime().toInstant().atZone(vn).toLocalTime();
                if (inTime.isBefore(shiftStart)) inTime = shiftStart;

                LocalTime outTime;
                boolean ot = logs.stream().anyMatch(l -> Boolean.TRUE.equals(l.getOvertime()));
                if (last.getLogoutTime() != null) {
                    dto.setLogoutTime(last.getLogoutTime());
                    outTime = last.getLogoutTime().toInstant().atZone(vn).toLocalTime();
                    if (outTime.isAfter(shiftEnd)) {
                        ot = true;
                        outTime = shiftEnd;
                    }
                } else {
                    outTime = shiftEnd;
                    dto.setLogoutTime(Date.from(wd.atTime(shiftEnd).atZone(vn).toInstant()));
                }
                long mins = Math.max(0, Duration.between(inTime, outTime).toMinutes());
                dto.setValidHours(BigDecimal.valueOf(mins).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP));
                dto.setOvertime(ot);
                dto.setSystemNote(ot ? "Outside shift hours (cutoff at " + shiftEnd.toString().substring(0, 5) + ")" : "Valid");
            } else {
                dto.setValidHours(BigDecimal.ZERO);
                dto.setSystemNote("No attendance record");
            }
            rows.add(dto);
        }
        return rows;
    }
}
