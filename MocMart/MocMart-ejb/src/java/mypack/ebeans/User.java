package mypack.ebeans;

import jakarta.persistence.*;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

@Entity
@Table(name = "[User]")
public class User implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "UserID")
    private Integer userId;

    @Column(name = "Username", nullable = false, unique = true, length = 50)
    private String username;

    @Column(name = "PasswordHash", nullable = false, length = 64)
    private String passwordHash;

    @Column(name = "Role", nullable = false, length = 20)
    private String role; // Admin, Staff, Customer

    @Column(name = "Email", nullable = false, unique = true, length = 100)
    private String email;

    @Column(name = "IsActive", nullable = false)
    private Boolean active = true;

    @Column(name = "CreatedAt", nullable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @Column(name = "MustChangePassword", nullable = false)
    private Boolean mustChangePassword = false;

    @Column(name = "FirstName", length = 50)
    private String firstName;

    @Column(name = "MiddleName", length = 50)
    private String middleName;

    @Column(name = "LastName", length = 50)
    private String lastName;

    @Column(name = "FullName", length = 100)
    private String fullName;

    @Column(name = "Street", length = 150)
    private String street;

    @Column(name = "City", length = 100)
    private String city;

    @Column(name = "State", length = 100)
    private String state;

    @Column(name = "Country", length = 100)
    private String country = "Việt Nam";

    @Column(name = "HomePhone", length = 15)
    private String homePhone;

    @Column(name = "Mobile", length = 15)
    private String mobile;

    @Column(name = "Phone", length = 15)
    private String phone;

    @Column(name = "CreditCardNumber", length = 19)
    private String creditCardNumber;

    @Column(name = "CreditCardExpiry", length = 5)
    private String creditCardExpiry;

    @Column(name = "Position", length = 50)
    private String position;

    @Column(name = "HourlyRate", nullable = false, precision = 12, scale = 0)
    private BigDecimal hourlyRate = BigDecimal.ZERO;

    @Column(name = "OvertimePenalty", nullable = false, precision = 12, scale = 0)
    private BigDecimal overtimePenalty = BigDecimal.ZERO;

    @Column(name = "HireDate")
    @Temporal(TemporalType.DATE)
    private Date hireDate;

    public User() {}

    public String getCustomerCode() {
        if (userId == null) return "KH-00000";
        return String.format("KH-%05d", userId);
    }

    public String getDisplayName() {
        if (fullName != null && !fullName.isBlank()) return fullName;
        StringBuilder sb = new StringBuilder();
        if (lastName != null && !lastName.isBlank()) sb.append(lastName).append(" ");
        if (middleName != null && !middleName.isBlank()) sb.append(middleName).append(" ");
        if (firstName != null && !firstName.isBlank()) sb.append(firstName);
        String res = sb.toString().trim();
        return res.isEmpty() ? username : res;
    }

    public String getFormattedAddress() {
        StringBuilder sb = new StringBuilder();
        if (street != null && !street.isBlank()) sb.append(street);
        if (city != null && !city.isBlank()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(city);
        }
        if (state != null && !state.isBlank()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(state);
        }
        if (country != null && !country.isBlank()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(country);
        }
        return sb.toString();
    }

    public String getPrimaryPhone() {
        if (mobile != null && !mobile.isBlank()) return mobile;
        if (phone != null && !phone.isBlank()) return phone;
        return homePhone != null ? homePhone : "";
    }

    public Integer getUserId() { return userId; }
    public void setUserId(Integer userId) { this.userId = userId; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
    public Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }
    public Boolean getMustChangePassword() { return mustChangePassword; }
    public void setMustChangePassword(Boolean mustChangePassword) { this.mustChangePassword = mustChangePassword; }
    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public String getMiddleName() { return middleName; }
    public void setMiddleName(String middleName) { this.middleName = middleName; }
    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getStreet() { return street; }
    public void setStreet(String street) { this.street = street; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }
    public String getHomePhone() { return homePhone; }
    public void setHomePhone(String homePhone) { this.homePhone = homePhone; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getCreditCardNumber() { return creditCardNumber; }
    public void setCreditCardNumber(String creditCardNumber) { this.creditCardNumber = creditCardNumber; }
    public String getCreditCardExpiry() { return creditCardExpiry; }
    public void setCreditCardExpiry(String creditCardExpiry) { this.creditCardExpiry = creditCardExpiry; }
    public String getPosition() { return position; }
    public void setPosition(String position) { this.position = position; }
    public BigDecimal getHourlyRate() { return hourlyRate; }
    public void setHourlyRate(BigDecimal hourlyRate) { this.hourlyRate = hourlyRate; }
    public BigDecimal getOvertimePenalty() { return overtimePenalty; }
    public void setOvertimePenalty(BigDecimal overtimePenalty) { this.overtimePenalty = overtimePenalty; }
    public Date getHireDate() { return hireDate; }
    public void setHireDate(Date hireDate) { this.hireDate = hireDate; }
}
