package com.interior.model;

import java.math.BigDecimal;

public class Project {
    public int id;
    public int clientId;
    public String clientName; // joined for display
    public String title;
    public String roomType;
    public String style;
    public BigDecimal budget;
    public String status;     // PLANNED, IN_PROGRESS, COMPLETED
    public String startDate;  // yyyy-mm-dd (kept as string for simple JSON)
    public String dueDate;
    public String notes;

    public Project() {}
}
