package mypack.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

public class AttendanceRowDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer userId;
    private String staffName;
    private String position;
    private Date workDate;
    private String shiftName;
    private String shiftWindow;
    private Date loginTime;
    private Date logoutTime;
    private BigDecimal validHours;
    private boolean overtime;
    private String systemNote;

    public Integer getUserId() { return userId; }
    public void setUserId(Integer userId) { this.userId = userId; }
    public String getStaffName() { return staffName; }
    public void setStaffName(String staffName) { this.staffName = staffName; }
    public String getPosition() { return position; }
    public void setPosition(String position) { this.position = position; }
    public Date getWorkDate() { return workDate; }
    public void setWorkDate(Date workDate) { this.workDate = workDate; }
    public String getShiftName() { return shiftName; }
    public void setShiftName(String shiftName) { this.shiftName = shiftName; }
    public String getShiftWindow() { return shiftWindow; }
    public void setShiftWindow(String shiftWindow) { this.shiftWindow = shiftWindow; }
    public Date getLoginTime() { return loginTime; }
    public void setLoginTime(Date loginTime) { this.loginTime = loginTime; }
    public Date getLogoutTime() { return logoutTime; }
    public void setLogoutTime(Date logoutTime) { this.logoutTime = logoutTime; }
    public BigDecimal getValidHours() { return validHours; }
    public void setValidHours(BigDecimal validHours) { this.validHours = validHours; }
    public boolean isOvertime() { return overtime; }
    public void setOvertime(boolean overtime) { this.overtime = overtime; }
    public String getSystemNote() { return systemNote; }
    public void setSystemNote(String systemNote) { this.systemNote = systemNote; }
}
