package com.mycom.model;

import java.io.IOException;
import java.io.Serializable;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.apache.http.HttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mycom.process.CsvModel;
import com.mycom.process.DataHandler;
import com.mycom.services.ApiRequestHandler;
import com.mycom.services.DaoManager;
import com.mycom.utils.eduoid;

/**
 * Unified class for Netflow data, replacing both RoamDataModel and NetflowData
 */
public class NetflowData implements Serializable {
    private static final long serialVersionUID = 2616076958596634553L;
    private static final Logger logger = LoggerFactory.getLogger(NetflowData.class);
    private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

    // Core fields (present in both original classes)
    private Long id;                // Equivalent to lk_pid_id in RoamDataModel
    private String ipAddress;       // Equivalent to ip_addr in RoamDataModel
    private String unitId;          // Equivalent to u_id in RoamDataModel
    private String unitName;
    private Timestamp startTime;    // Equivalent to s_dt in RoamDataModel
    private Timestamp endTime;      // Equivalent to e_dt in RoamDataModel
    private String reason;          // Equivalent to lk_reason in RoamDataModel
    private String state;           // Equivalent to lk_state in RoamDataModel
    private Integer flowCount;      // Equivalent to flow in RoamDataModel
    private String wlanUser;        // Equivalent to wlan_user in RoamDataModel
    private String macAddress;
    
    // Additional fields from RoamDataModel
    private String lockTime;        // Equivalent to l_dt in RoamDataModel
    private List<String> logEntries; // Equivalent to log in RoamDataModel
    
    // Additional IP-related fields from RoamDataModel
    private String lk_ip4_in;
    private String lk_ip4_in_ips;

    // Default constructor
    public NetflowData() {
        this.logEntries = new ArrayList<>();
    }

    // Constructor with essential fields
    public NetflowData(Long id, String ipAddress, String reason, Timestamp startTime) {
        this();
        this.id = id;
        this.ipAddress = ipAddress;
        this.reason = reason;
        this.startTime = startTime;
    }

    // Static methods from RoamDataModel
    public static List<eduoid> getSchoolInfo(String schoolId) {
        List<eduoid> eduOids = new ArrayList<>();

        if (StringUtils.isNoneEmpty(schoolId)) {
            URI uri = URI.create(
                    "https://oidc.tanet.edu.tw/moeresource/api/v2/eduoid/single/eduid/" + schoolId);
            try (CloseableHttpClient httpAsyncClient = HttpClients.createDefault()) {
                HttpGet httpGet = new HttpGet(uri);
                HttpResponse response = httpAsyncClient.execute(httpGet);
                int statusCode = response.getStatusLine().getStatusCode();
                if (statusCode == 200) {
                    String result = EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8);
                    ObjectMapper objectMapper = new ObjectMapper();
                    eduOids = objectMapper.readValue(result, new TypeReference<>() {
                    });
                }
            } catch (IOException e) {
                logger.error("Error getting school information: {}", e.getMessage(), e);
                throw new RuntimeException(e);
            }
        }
        return eduOids;
    }

    public static List<NetflowData> getDataByUnitId(String id) {
        DaoManager dao = new DaoManager("db.properties");
        return dao.CheckDataByUID(id);
    }

    public static List<NetflowData> getDataByIpAddress(String ip) {
        DaoManager dao = new DaoManager("db.properties");
        return dao.CheckDataByIP(ip);
    }

    public static List<CsvModel> getCsvData() throws Exception {
        List<NetflowData> flowdata = DataHandler.getDataList();
        List<CsvModel> csvData = new ArrayList<>();
        ApiRequestHandler requestHandler = new ApiRequestHandler();
        
        for (NetflowData data : flowdata) {
            String stime = data.getStartTimeAsString();
            String etime = data.getEndTimeAsString();
            List<CsvModel> retrievedData = requestHandler.retrieveCsvData(stime, etime);
            if (retrievedData != null) {
                csvData.addAll(retrievedData);
            }
        }
        
        return csvData;
    }
    
    // Compatibility getters for RoamDataModel field names
    public String getLk_pid_id() {
        return id != null ? id.toString() : null;
    }
    
    public String getIp_addr() {
        return ipAddress;
    }
    
    public String getU_id() {
        return unitId;
    }
    
    public String getS_dt() {
        return getStartTimeAsString();
    }
    
    public String getE_dt() {
        return getEndTimeAsString();
    }
    
    public String getLk_reason() {
        return reason;
    }
    
    public String getLk_state() {
        return state;
    }
    
    public String getFlow() {
        return flowCount != null ? flowCount.toString() : null;
    }
    
    public String getWlan_user() {
        return wlanUser;
    }
    
    public String getL_dt() {
        return lockTime;
    }
    
    public List<String> getLog() {
        return logEntries;
    }
    
    // Getters and setters with standardized names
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
    
    public String getStartTimeAsString() {
        return startTime != null ? DATE_FORMAT.format(startTime) : null;
    }
    
    public void setStartTime(Timestamp startTime) {
        this.startTime = startTime;
    }
    
    public Timestamp getEndTime() {
        return endTime;
    }
    
    public String getEndTimeAsString() {
        return endTime != null ? DATE_FORMAT.format(endTime) : "0000";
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
    
    public String getLockTime() {
        return lockTime;
    }
    
    public void setLockTime(String lockTime) {
        this.lockTime = lockTime;
    }
    
    public List<String> getLogEntries() {
        return logEntries;
    }
    
    public void setLogEntries(List<String> logEntries) {
        this.logEntries = logEntries != null ? logEntries : new ArrayList<>();
    }

    public String getLk_ip4_in() {
        return lk_ip4_in;
    }

    public void setLk_ip4_in(String lk_ip4_in) {
        this.lk_ip4_in = lk_ip4_in;
    }

    public String getLk_ip4_in_ips() {
        return lk_ip4_in_ips;
    }

    public void setLk_ip4_in_ips(String lk_ip4_in_ips) {
        this.lk_ip4_in_ips = lk_ip4_in_ips;
    }

    @Override
    public String toString() {
        return "NetflowData{" +
                "id=" + id +
                ", ipAddress='" + ipAddress + '\'' +
                ", unitId='" + unitId + '\'' +
                ", startTime=" + startTime +
                ", endTime=" + endTime +
                ", reason='" + reason + '\'' +
                ", state='" + state + '\'' +
                ", flowCount=" + flowCount +
                ", wlanUser='" + wlanUser + '\'' +
                ", macAddress='" + macAddress + '\'' +
                ", logEntries=" + logEntries +
                '}';
    }
} 