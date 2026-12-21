package mypack.ebeans;

import jakarta.persistence.*;
import java.io.Serializable;
import java.sql.Time;
import java.time.Duration;
import java.time.LocalTime;

@Entity
@Table(name = "Shift")
public class Shift implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ShiftID")
    private Integer shiftId;

    @Column(name = "ShiftName", nullable = false, length = 50)
    private String shiftName;

    @Column(name = "StartTime", nullable = false)
    private Time startTime;

    @Column(name = "EndTime", nullable = false)
    private Time endTime;

    @Column(name = "IsActive", nullable = false)
    private Boolean active = true;

    public Shift() {}

    public double getDurationHours() {
        if (startTime == null || endTime == null) return 0;
        LocalTime s = startTime.toLocalTime();
        LocalTime e = endTime.toLocalTime();
        return Duration.between(s, e).toMinutes() / 60.0;
    }

    public Integer getShiftId() { return shiftId; }
    public void setShiftId(Integer shiftId) { this.shiftId = shiftId; }
    public String getShiftName() { return shiftName; }
    public void setShiftName(String shiftName) { this.shiftName = shiftName; }
    public Time getStartTime() { return startTime; }
    public void setStartTime(Time startTime) { this.startTime = startTime; }
    public Time getEndTime() { return endTime; }
    public void setEndTime(Time endTime) { this.endTime = endTime; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
}
