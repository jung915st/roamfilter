package com.mycom.process;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Model to track cases where NCloud API returns no data
 * and to store related existing IPS records from local database
 */
public class NoDataInfo implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String srcIp;
    private String lkReason;
    private String startTime;
    private String endTime;
    private List<IpsRecord> existingRecords;
    
    public NoDataInfo() {
        this.existingRecords = new ArrayList<>();
    }
    
    public NoDataInfo(String srcIp, String lkReason, String startTime, String endTime) {
        this.srcIp = srcIp;
        this.lkReason = lkReason;
        this.startTime = startTime;
        this.endTime = endTime;
        this.existingRecords = new ArrayList<>();
    }
    
    public String getSrcIp() {
        return srcIp;
    }
    
    public void setSrcIp(String srcIp) {
        this.srcIp = srcIp;
    }
    
    public String getLkReason() {
        return lkReason;
    }
    
    public void setLkReason(String lkReason) {
        this.lkReason = lkReason;
    }
    
    public String getStartTime() {
        return startTime;
    }
    
    public void setStartTime(String startTime) {
        this.startTime = startTime;
    }
    
    public String getEndTime() {
        return endTime;
    }
    
    public void setEndTime(String endTime) {
        this.endTime = endTime;
    }
    
    public List<IpsRecord> getExistingRecords() {
        return existingRecords;
    }
    
    public void setExistingRecords(List<IpsRecord> existingRecords) {
        this.existingRecords = existingRecords;
    }
    
    public void addExistingRecord(IpsRecord record) {
        this.existingRecords.add(record);
    }
    
    public boolean hasExistingRecords() {
        return existingRecords != null && !existingRecords.isEmpty();
    }
    
    /**
     * Inner class to represent existing IPS records
     */
    public static class IpsRecord implements Serializable {
        private static final long serialVersionUID = 1L;
        
        private String srcIp;
        private String dstIp;
        private String eventData;
        private String logTime;
        private String severity;
        private String srcUser;
        
        public IpsRecord() {
            // Default constructor
        }
        
        public String getSrcIp() {
            return srcIp;
        }
        
        public void setSrcIp(String srcIp) {
            this.srcIp = srcIp;
        }
        
        public String getDstIp() {
            return dstIp;
        }
        
        public void setDstIp(String dstIp) {
            this.dstIp = dstIp;
        }
        
        public String getEvent() {
            return eventData;
        }
        
        public void setEvent(String eventData) {
            this.eventData = eventData;
        }
        
        public String getLogTime() {
            return logTime;
        }
        
        public void setLogTime(String logTime) {
            this.logTime = logTime;
        }
        
        public String getSeverity() {
            return severity;
        }
        
        public void setSeverity(String severity) {
            this.severity = severity;
        }
        
        public String getSrcUser() {
            return srcUser;
        }
        
        public void setSrcUser(String srcUser) {
            this.srcUser = srcUser;
        }
        
        @Override
        public String toString() {
            return "IpsRecord{" +
                    "srcIp='" + srcIp + '\'' +
                    ", dstIp='" + dstIp + '\'' +
                    ", eventData='" + eventData + '\'' +
                    ", logTime='" + logTime + '\'' +
                    ", severity='" + severity + '\'' +
                    ", srcUser='" + srcUser + '\'' +
                    '}';
        }
    }
    
    @Override
    public String toString() {
        return "NoDataInfo{" +
                "srcIp='" + srcIp + '\'' +
                ", lkReason='" + lkReason + '\'' +
                ", startTime='" + startTime + '\'' +
                ", endTime='" + endTime + '\'' +
                ", existingRecords=" + existingRecords.size() +
                '}';
    }
}

