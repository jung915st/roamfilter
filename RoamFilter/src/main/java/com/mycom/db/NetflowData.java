package com.mycom.db;

import java.io.Serializable;
import java.sql.Timestamp;

/**
 * Entity class for Netflow data
 */
public class NetflowData implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    private Long id;
    private String ipAddress;
    private String unitId;
    private String unitName;
    private Timestamp startTime;
    private Timestamp endTime;
    private String reason;
    private String state;
    private Integer flowCount;
    private String wlanUser;
    private String macAddress;
    
    // Default constructor
    public NetflowData() {
    }
    
    // Constructor with essential fields
    public NetflowData(Long id, String ipAddress, String reason, Timestamp startTime) {
        this.id = id;
        this.ipAddress = ipAddress;
        this.reason = reason;
        this.startTime = startTime;
    }
    
    // Getters and setters
    public Long getId() {
        return id;
    }
    
    public void setId(Long id) {
        this.id = id;
    }
    
    public String getIpAddress() {
        return ipAddress;
    }
    
    public void setIpAddress(String ipAddress) {
        this.ipAddress = ipAddress;
    }
    
    public String getUnitId() {
        return unitId;
    }
    
    public void setUnitId(String unitId) {
        this.unitId = unitId;
    }
    
    public String getUnitName() {
        return unitName;
    }
    
    public void setUnitName(String unitName) {
        this.unitName = unitName;
    }
    
    public Timestamp getStartTime() {
        return startTime;
    }
    
    public void setStartTime(Timestamp startTime) {
        this.startTime = startTime;
    }
    
    public Timestamp getEndTime() {
        return endTime;
    }
    
    public void setEndTime(Timestamp endTime) {
        this.endTime = endTime;
    }
    
    public String getReason() {
        return reason;
    }
    
    public void setReason(String reason) {
        this.reason = reason;
    }
    
    public String getState() {
        return state;
    }
    
    public void setState(String state) {
        this.state = state;
    }
    
    public Integer getFlowCount() {
        return flowCount;
    }
    
    public void setFlowCount(Integer flowCount) {
        this.flowCount = flowCount;
    }
    
    public String getWlanUser() {
        return wlanUser;
    }
    
    public void setWlanUser(String wlanUser) {
        this.wlanUser = wlanUser;
    }
    
    public String getMacAddress() {
        return macAddress;
    }
    
    public void setMacAddress(String macAddress) {
        this.macAddress = macAddress;
    }
    
    @Override
    public String toString() {
        return "NetflowData{" +
                "id=" + id +
                ", ipAddress='" + ipAddress + '\'' +
                ", unitId='" + unitId + '\'' +
                ", startTime=" + startTime +
                ", reason='" + reason + '\'' +
                ", wlanUser='" + wlanUser + '\'' +
                ", macAddress='" + macAddress + '\'' +
                '}';
    }
} 