package mypack.mbeans;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.EJB;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import mypack.ebeans.User;
import mypack.sbeans.UserFacadeLocal;
import mypack.utils.SecurityUtil;

@Named("userAdminMB")
@ViewScoped
public class UserAdminMB implements Serializable {
    private static final long serialVersionUID = 1L;

    @EJB private UserFacadeLocal userFacade;
    @Inject private AuthMB authMB;

    private List<User> users;
    private String keyword;
    private String roleFilter = "ALL";
    private String activeFilter = "ALL";
    private int page = 1;
    private final int pageSize = 10;

    // Staff create/edit form
    private User formUser = new User();
    private String formPassword;

    @PostConstruct
    public void init() {
        resetStaffForm();
        search();
    }

    public void search() {
        Boolean act = "ACTIVE".equals(activeFilter) ? Boolean.TRUE : ("LOCKED".equals(activeFilter) ? Boolean.FALSE : null);
        users = userFacade.searchUsers(keyword, "ALL".equals(roleFilter) ? null : roleFilter, act);
        page = 1;
    }

    public List<User> getPagedUsers() {
        if (users == null) return List.of();
        int from = (page - 1) * pageSize;
        if (from >= users.size()) return List.of();
        return users.subList(from, Math.min(from + pageSize, users.size()));
    }

    public int getTotalPages() {
        if (users == null || users.isEmpty()) return 1;
        return (int) Math.ceil((double) users.size() / pageSize);
    }

    public void nextPage() { if (page < getTotalPages()) page++; }
    public void prevPage() { if (page > 1) page--; }

    public long getActiveCustomerCount() {
        return userFacade.findAll().stream().filter(u -> "Customer".equals(u.getRole()) && Boolean.TRUE.equals(u.getActive())).count();
    }
    public long getStaffCount() { return userFacade.findByRole("Staff").size(); }
    public long getAdminCount() { return userFacade.findByRole("Admin").size(); }
    public long getLockedCount() {
        return userFacade.findAll().stream().filter(u -> Boolean.FALSE.equals(u.getActive())).count();
    }

    public void resetStaffForm() {
        formUser = new User();
        formUser.setRole("Staff");
        formUser.setActive(true);
        formUser.setHourlyRate(new BigDecimal("35000"));
        formUser.setOvertimePenalty(new BigDecimal("20000"));
        formUser.setHireDate(new Date());
        formPassword = "";
    }

    public void editStaff(User u) {
        formUser = u;
        formPassword = "";
    }

    public void saveStaff() {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (formUser.getUsername() == null || formUser.getUsername().isBlank() || formUser.getEmail() == null || formUser.getEmail().isBlank()) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Username and Email are required.", null));
            return;
        }
        User dupU = userFacade.findByUsername(formUser.getUsername().trim());
        if (dupU != null && !dupU.getUserId().equals(formUser.getUserId())) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Username already exists.", null));
            return;
        }
        User dupE = userFacade.findByEmail(formUser.getEmail().trim());
        if (dupE != null && !dupE.getUserId().equals(formUser.getUserId())) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Email already exists.", null));
            return;
        }
        if (formUser.getUserId() == null) {
            String pwd = (formPassword != null && formPassword.length() >= 6) ? formPassword : "Staff@123";
            formUser.setPasswordHash(SecurityUtil.sha256Hex(pwd));
            formUser.setRole("Staff");
            formUser.setActive(true);
            formUser.setMustChangePassword(true);
            userFacade.create(formUser);
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Staff created (initial password: " + pwd + ").", null));
        } else {
            if (formPassword != null && formPassword.length() >= 6) {
                formUser.setPasswordHash(SecurityUtil.sha256Hex(formPassword));
            }
            userFacade.edit(formUser);
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "Staff account updated.", null));
        }
        resetStaffForm();
        search();
    }

    public void toggleLock(User u) {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (u.getUserId().equals(authMB.getLoggedUser().getUserId())) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "You cannot lock your own account.", null));
            return;
        }
        u.setActive(!Boolean.TRUE.equals(u.getActive()));
        userFacade.edit(u);
        search();
        fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO,
                Boolean.TRUE.equals(u.getActive()) ? "Account unlocked." : "Account locked.", null));
    }

    public void resetPassword(User u) {
        FacesContext fc = FacesContext.getCurrentInstance();
        String temp = "MocMart@123";
        u.setPasswordHash(SecurityUtil.sha256Hex(temp));
        u.setMustChangePassword(true);
        userFacade.edit(u);
        fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO,
                "Password for " + u.getUsername() + " reset to: " + temp + " (must change on login).", null));
    }

    public void deleteUser(User u) {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (u.getUserId().equals(authMB.getLoggedUser().getUserId())) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Cannot delete your own account.", null));
            return;
        }
        if (userFacade.canDeleteUser(u.getUserId())) {
            userFacade.remove(u);
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, "User permanently deleted.", null));
        } else {
            u.setActive(false);
            userFacade.edit(u);
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_WARN,
                    "User has related orders/reviews/shifts/salary — account locked instead.", null));
        }
        search();
    }

    public String formatVnd(BigDecimal v) { return SecurityUtil.formatVnd(v); }

    public List<User> getUsers() { return users; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public String getRoleFilter() { return roleFilter; }
    public void setRoleFilter(String roleFilter) { this.roleFilter = roleFilter; }
    public String getActiveFilter() { return activeFilter; }
    public void setActiveFilter(String activeFilter) { this.activeFilter = activeFilter; }
    public int getPage() { return page; }
    public User getFormUser() { return formUser; }
    public void setFormUser(User formUser) { this.formUser = formUser; }
    public String getFormPassword() { return formPassword; }
    public void setFormPassword(String formPassword) { this.formPassword = formPassword; }
}
