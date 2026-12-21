package mypack.sbeans;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.Date;
import mypack.ebeans.LoginLog;
import mypack.ebeans.StaffActionLog;
import mypack.ebeans.User;

@Stateless
public class LoginLogFacade extends AbstractFacade<LoginLog> implements LoginLogFacadeLocal {
    @PersistenceContext(unitName = "MocMart-ejbPU")
    private EntityManager em;

    @Override
    protected EntityManager getEntityManager() { return em; }

    public LoginLogFacade() { super(LoginLog.class); }

    @Override
    public LoginLog recordLogin(User user, String ipAddress, boolean overtime) {
        LoginLog log = new LoginLog();
        log.setUser(user);
        log.setLoginTime(new Date());
        log.setIpAddress(ipAddress);
        log.setOvertime(overtime);
        em.persist(log);
        em.flush();
        return log;
    }

    @Override
    public void recordLogout(Integer logId, boolean overtime) {
        if (logId == null) return;
        LoginLog log = em.find(LoginLog.class, logId);
        if (log != null) {
            log.setLogoutTime(new Date());
            if (overtime) log.setOvertime(true);
            em.merge(log);
        }
    }

    @Override
    public void logStaffAction(User user, String actionType, String targetTable, Integer targetId, String detail) {
        if (user == null) return;
        StaffActionLog act = new StaffActionLog();
        act.setUser(user);
        act.setActionType(actionType);
        act.setTargetTable(targetTable);
        act.setTargetId(targetId);
        act.setDetail(detail);
        em.persist(act);
    }
}
