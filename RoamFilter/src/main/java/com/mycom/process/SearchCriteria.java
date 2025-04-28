package com.mycom.process;

import java.io.Serializable;
import java.util.Date;

/**
 * This class is used to store search and filter parameters.
 * It is used for data filtering operations in the application.
 */
public class SearchCriteria implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    // Date range criteria
    private Date startDate;
    private Date endDate;
    
    // Filter criteria
    private String filterType;
    private String filterOperator;
    private String filterValue;
    
    // Additional criteria
    private String selectedDevice;
    
    /**
     * Default constructor
     */
    public SearchCriteria() {
        // Set defaults if needed
    }
    
    /**
     * Constructor with date range
     * 
     * @param startDate The start date for the search
     * @param endDate The end date for the search
     */
    public SearchCriteria(Date startDate, Date endDate) {
        this.startDate = startDate;
        this.endDate = endDate;
    }
    
    /**
     * Get the start date
     * 
     * @return The start date
     */
    public Date getStartDate() {
        return startDate;
    }
    
    /**
     * Set the start date
     * 
     * @param startDate The start date to set
     */
    public void setStartDate(Date startDate) {
        this.startDate = startDate;
    }
    
    /**
     * Get the end date
     * 
     * @return The end date
     */
    public Date getEndDate() {
        return endDate;
    }
    
    /**
     * Set the end date
     * 
     * @param endDate The end date to set
     */
    public void setEndDate(Date endDate) {
        this.endDate = endDate;
    }
    
    /**
     * Get the filter type
     * 
     * @return The filter type
     */
    public String getFilterType() {
        return filterType;
    }
    
    /**
     * Set the filter type
     * 
     * @param filterType The filter type to set
     */
    public void setFilterType(String filterType) {
        this.filterType = filterType;
    }
    
    /**
     * Get the filter operator
     * 
     * @return The filter operator
     */
    public String getFilterOperator() {
        return filterOperator;
    }
    
    /**
     * Set the filter operator
     * 
     * @param filterOperator The filter operator to set
     */
    public void setFilterOperator(String filterOperator) {
        this.filterOperator = filterOperator;
    }
    
    /**
     * Get the filter value
     * 
     * @return The filter value
     */
    public String getFilterValue() {
        return filterValue;
    }
    
    /**
     * Set the filter value
     * 
     * @param filterValue The filter value to set
     */
    public void setFilterValue(String filterValue) {
        this.filterValue = filterValue;
    }
    
    /**
     * Get the selected device
     * 
     * @return The selected device
     */
    public String getSelectedDevice() {
        return selectedDevice;
    }
    
    /**
     * Set the selected device
     * 
     * @param selectedDevice The selected device to set
     */
    public void setSelectedDevice(String selectedDevice) {
        this.selectedDevice = selectedDevice;
    }
    
    @Override
    public String toString() {
        return "SearchCriteria{" +
                "startDate=" + startDate +
                ", endDate=" + endDate +
                ", filterType='" + filterType + '\'' +
                ", filterOperator='" + filterOperator + '\'' +
                ", filterValue='" + filterValue + '\'' +
                ", selectedDevice='" + selectedDevice + '\'' +
                '}';
    }
} 