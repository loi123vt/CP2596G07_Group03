package mypack.sbeans;

import jakarta.ejb.Local;
import mypack.ebeans.LoginLog;
import mypack.ebeans.User;

@Local
public interface LoginLogFacadeLocal {
    LoginLog recordLogin(User user, String ipAddress, boolean overtime);
    void recordLogout(Integer logId, boolean overtime);
    void logStaffAction(User user, String actionType, String targetTable, Integer targetId, String detail);
}
