package mypack.ebeans;

import jakarta.persistence.*;
import java.io.Serializable;
import java.util.Date;

@Entity
@Table(name = "LoginLog")
public class LoginLog implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "LogID")
    private Integer logId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "UserID", referencedColumnName = "UserID")
    private User user;

    @Column(name = "LoginTime", nullable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private Date loginTime = new Date();

    @Column(name = "LogoutTime")
    @Temporal(TemporalType.TIMESTAMP)
    private Date logoutTime;

    @Column(name = "IPAddress", length = 45)
    private String ipAddress;

    @Column(name = "IsOvertime", nullable = false)
    private Boolean overtime = false;

    public LoginLog() {}
    public Integer getLogId() { return logId; }
    public void setLogId(Integer logId) { this.logId = logId; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public Date getLoginTime() { return loginTime; }
    public void setLoginTime(Date loginTime) { this.loginTime = loginTime; }
    public Date getLogoutTime() { return logoutTime; }
    public void setLogoutTime(Date logoutTime) { this.logoutTime = logoutTime; }
    public String getIpAddress() { return ipAddress; }
    public void setIpAddress(String ipAddress) { this.ipAddress = ipAddress; }
    public Boolean getOvertime() { return overtime; }
    public void setOvertime(Boolean overtime) { this.overtime = overtime; }
}
