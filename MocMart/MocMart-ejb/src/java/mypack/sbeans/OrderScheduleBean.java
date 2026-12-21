package mypack.sbeans;

import jakarta.ejb.EJB;
import jakarta.ejb.Schedule;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import java.util.logging.Logger;

@Singleton
@Startup
public class OrderScheduleBean {
    private static final Logger LOG = Logger.getLogger(OrderScheduleBean.class.getName());

    @EJB
    private OrderFacadeLocal orderFacade;

    @Schedule(hour = "*", minute = "*/15", persistent = false)
    public void runOrderMaintenance() {
        try {
            int cancelled = orderFacade.autoCancelExpiredQrOrders();
            if (cancelled > 0) {
                LOG.info("MocMart OrderScheduleBean: auto-cancelled QR=" + cancelled);
            }
        } catch (Exception e) {
            LOG.warning("OrderScheduleBean tick skipped: " + e.getMessage());
        }
    }
}
