package mypack.mbeans;

import jakarta.ejb.EJB;
import jakarta.enterprise.context.SessionScoped;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.io.Serializable;
import java.time.YearMonth;
import java.util.UUID;
import mypack.ebeans.LoginLog;
import mypack.ebeans.ShiftRegistration;
import mypack.ebeans.User;
import mypack.sbeans.LoginLogFacadeLocal;
import mypack.sbeans.ShiftFacadeLocal;
import mypack.sbeans.UserFacadeLocal;
import mypack.utils.SecurityUtil;

@Named("authMB")
@SessionScoped
public class AuthMB implements Serializable {
    private static final long serialVersionUID = 1L;

    @EJB private UserFacadeLocal userFacade;
    @EJB private ShiftFacadeLocal shiftFacade;
    @EJB private LoginLogFacadeLocal loginLogFacade;

    private User loggedUser;
    private Integer currentLoginLogId;
    private ShiftRegistration activeShift;

    // Login
    private String username;
    private String password;

    // Forgot password
    private String forgotEmail;

    // Register
    private User regUser = new User();
    private String regPassword;
    private String regConfirmPassword;
    private String rawCardNumber;

    // Profile edit & Change Password
    private String editRawCard;
    private String oldPassword;
    private String newPassword;
    private String confirmNewPassword;

    public String login() {
        FacesContext fc = FacesContext.getCurrentInstance();
        User u = userFacade.findByUsername(username != null ? username.trim() : "");
        String hashed = SecurityUtil.sha256Hex(password);

        if (u == null || !hashed.equalsIgnoreCase(u.getPasswordHash())) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR,
                    "Sign in failed: invalid username or password. Please check your credentials and try again.", null));
            return null;
        }
        if (Boolean.FALSE.equals(u.getActive())) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "This account is locked. Please contact MocMart support.", null));
            return null;
        }

        HttpServletRequest req = (HttpServletRequest) fc.getExternalContext().getRequest();
        String ip = req.getRemoteAddr();

        if ("Staff".equals(u.getRole())) {
            ShiftRegistration shift = shiftFacade.findActiveShiftNow(u.getUserId());
            if (shift == null) {
                loginLogFacade.recordLogin(u, ip, true);
                fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR,
                        "Outside working hours. Login rejected and recorded.", null));
                return null;
            }
            this.activeShift = shift;
        } else {
            this.activeShift = null;
        }

        LoginLog log = loginLogFacade.recordLogin(u, ip, false);
        this.currentLoginLogId = (log != null) ? log.getLogId() : null;
        this.loggedUser = u;

        HttpSession session = req.getSession(true);
        session.setAttribute("loggedUser", u);

        this.password = null;
        if (Boolean.TRUE.equals(u.getMustChangePassword())) {
            return "/secure/changePassword.xhtml?faces-redirect=true";
        }
        if ("Admin".equals(u.getRole()) || "Staff".equals(u.getRole())) {
            return "/admin/dashboard.xhtml?faces-redirect=true";
        }
        return "/index.xhtml?faces-redirect=true";
    }

    public String logout() {
        if (currentLoginLogId != null) {
            boolean overtime = false;
            if (loggedUser != null && "Staff".equals(loggedUser.getRole())) {
                overtime = (shiftFacade.findActiveShiftNow(loggedUser.getUserId()) == null);
            }
            loginLogFacade.recordLogout(currentLoginLogId, overtime);
        }
        FacesContext fc = FacesContext.getCurrentInstance();
        HttpSession session = (HttpSession) fc.getExternalContext().getSession(false);
        if (session != null) {
            session.invalidate();
        }
        loggedUser = null;
        currentLoginLogId = null;
        activeShift = null;
        return "/index.xhtml?faces-redirect=true";
    }

    public void forgotPassword() {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (forgotEmail == null || forgotEmail.isBlank()) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Please enter your registered email.", null));
            return;
        }
        User u = userFacade.findByEmail(forgotEmail.trim());
        if (u == null || !"Customer".equals(u.getRole())) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_WARN,
                    "No customer account found for this email (Staff passwords must be reset by Admin).", null));
            return;
        }
        String tempPass = "Mm@" + UUID.randomUUID().toString().substring(0, 6);
        u.setPasswordHash(SecurityUtil.sha256Hex(tempPass));
        u.setMustChangePassword(true);
        userFacade.edit(u);
        forgotEmail = "";
        fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO,
                "Temporary password generated (simulated email): " + tempPass + ". You must change it on next sign-in.", null));
    }

    public String register() {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (regUser.getUsername() == null || regUser.getUsername().isBlank() || userFacade.findByUsername(regUser.getUsername().trim()) != null) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Username is required and must be unique.", null));
            return null;
        }
        if (regUser.getEmail() == null || regUser.getEmail().isBlank() || userFacade.findByEmail(regUser.getEmail().trim()) != null) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Email is required and must be unique.", null));
            return null;
        }
        if (regPassword == null || regPassword.length() < 6 || !regPassword.equals(regConfirmPassword)) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Password must be at least 6 characters and match confirmation.", null));
            return null;
        }
        if (rawCardNumber != null && !rawCardNumber.isBlank()) {
            String digits = rawCardNumber.replaceAll("\\D", "");
            if (!isValidLuhn(digits)) {
                fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Credit card number failed Luhn check.", null));
                return null;
            }
            if (!isCardNotExpired(regUser.getCreditCardExpiry())) {
                fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Credit card expiry must be MM/YY and not expired.", null));
                return null;
            }
            regUser.setCreditCardNumber(SecurityUtil.maskCardNumber(digits));
        }

        regUser.setUsername(regUser.getUsername().trim());
        regUser.setEmail(regUser.getEmail().trim());
        regUser.setRole("Customer");
        regUser.setPasswordHash(SecurityUtil.sha256Hex(regPassword));
        regUser.setFullName(buildFullName(regUser.getFirstName(), regUser.getMiddleName(), regUser.getLastName()));
        regUser.setPhone(regUser.getMobile());
        if (regUser.getCountry() == null || regUser.getCountry().isBlank()) regUser.setCountry("Vietnam");
        regUser.setActive(true);
        regUser.setMustChangePassword(false);
        userFacade.create(regUser);

        regUser = new User();
        regPassword = null;
        regConfirmPassword = null;
        rawCardNumber = null;
        fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Registration successful! Please sign in.", null));
        return "/login.xhtml";
    }

    public void updateProfile() {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (loggedUser == null) return;
        if (editRawCard != null && !editRawCard.isBlank()) {
            String digits = editRawCard.replaceAll("\\D", "");
            if (!isValidLuhn(digits) || !isCardNotExpired(loggedUser.getCreditCardExpiry())) {
                fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Invalid credit card number or expiry (MM/YY).", null));
                return;
            }
            loggedUser.setCreditCardNumber(SecurityUtil.maskCardNumber(digits));
            editRawCard = null;
        }
        loggedUser.setFullName(buildFullName(loggedUser.getFirstName(), loggedUser.getMiddleName(), loggedUser.getLastName()));
        if (loggedUser.getMobile() != null && !loggedUser.getMobile().isBlank()) {
            loggedUser.setPhone(loggedUser.getMobile());
        }
        userFacade.edit(loggedUser);
        fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Profile updated successfully.", null));
    }

    public String changePassword() {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (loggedUser == null) return "/login.xhtml?faces-redirect=true";
        if (!SecurityUtil.sha256Hex(oldPassword).equalsIgnoreCase(loggedUser.getPasswordHash())) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Current password is incorrect.", null));
            return null;
        }
        if (newPassword == null || newPassword.length() < 6 || !newPassword.equals(confirmNewPassword)) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "New password must be at least 6 characters and match.", null));
            return null;
        }
        loggedUser.setPasswordHash(SecurityUtil.sha256Hex(newPassword));
        loggedUser.setMustChangePassword(false);
        userFacade.edit(loggedUser);
        oldPassword = newPassword = confirmNewPassword = null;
        fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Password changed successfully.", null));
        return ("Admin".equals(loggedUser.getRole()) || "Staff".equals(loggedUser.getRole()))
                ? "/admin/dashboard.xhtml?faces-redirect=true"
                : "/index.xhtml?faces-redirect=true";
    }

    public boolean isStaffOvertimeWarning() {
        if (loggedUser == null || !"Staff".equals(loggedUser.getRole())) return false;
        return shiftFacade.findActiveShiftNow(loggedUser.getUserId()) == null;
    }

    public static boolean isValidLuhn(String number) {
        if (number == null || number.length() < 13 || number.length() > 19) return false;
        int sum = 0;
        boolean alt = false;
        for (int i = number.length() - 1; i >= 0; i--) {
            int n = number.charAt(i) - '0';
            if (alt) {
                n *= 2;
                if (n > 9) n -= 9;
            }
            sum += n;
            alt = !alt;
        }
        return sum % 10 == 0;
    }

    public static boolean isCardNotExpired(String expiryMmYy) {
        if (expiryMmYy == null || !expiryMmYy.matches("(0[1-9]|1[0-2])/\\d{2}")) return false;
        String[] parts = expiryMmYy.split("/");
        int month = Integer.parseInt(parts[0]);
        int year = 2000 + Integer.parseInt(parts[1]);
        return !YearMonth.of(year, month).isBefore(YearMonth.now());
    }

    private String buildFullName(String f, String m, String l) {
        StringBuilder sb = new StringBuilder();
        if (f != null && !f.isBlank()) sb.append(f.trim()).append(" ");
        if (m != null && !m.isBlank()) sb.append(m.trim()).append(" ");
        if (l != null && !l.isBlank()) sb.append(l.trim());
        String res = sb.toString().trim();
        return res.isEmpty() ? (loggedUser != null ? loggedUser.getFullName() : "") : res;
    }

    public boolean isLoggedIn() { return loggedUser != null; }
    public boolean isAdmin() { return loggedUser != null && "Admin".equals(loggedUser.getRole()); }
    public boolean isStaff() { return loggedUser != null && "Staff".equals(loggedUser.getRole()); }
    public boolean isCustomer() { return loggedUser != null && "Customer".equals(loggedUser.getRole()); }

    public User getLoggedUser() { return loggedUser; }
    public ShiftRegistration getActiveShift() { return activeShift; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getForgotEmail() { return forgotEmail; }
    public void setForgotEmail(String forgotEmail) { this.forgotEmail = forgotEmail; }
    public User getRegUser() { return regUser; }
    public void setRegUser(User regUser) { this.regUser = regUser; }
    public String getRegPassword() { return regPassword; }
    public void setRegPassword(String regPassword) { this.regPassword = regPassword; }
    public String getRegConfirmPassword() { return regConfirmPassword; }
    public void setRegConfirmPassword(String regConfirmPassword) { this.regConfirmPassword = regConfirmPassword; }
    public String getRawCardNumber() { return rawCardNumber; }
    public void setRawCardNumber(String rawCardNumber) { this.rawCardNumber = rawCardNumber; }
    public String getEditRawCard() { return editRawCard; }
    public void setEditRawCard(String editRawCard) { this.editRawCard = editRawCard; }
    public String getOldPassword() { return oldPassword; }
    public void setOldPassword(String oldPassword) { this.oldPassword = oldPassword; }
    public String getNewPassword() { return newPassword; }
    public void setNewPassword(String newPassword) { this.newPassword = newPassword; }
    public String getConfirmNewPassword() { return confirmNewPassword; }
    public void setConfirmNewPassword(String confirmNewPassword) { this.confirmNewPassword = confirmNewPassword; }
}
