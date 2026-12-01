package com.mycom.services;

import java.io.Serializable;
import java.util.List;
import com.mycom.process.CsvModel;
import com.mycom.process.NoDataInfo;
import com.mycom.process.RoamDataModel;
import com.mycom.process.wlanUserData;

public class HomePageCacheData implements Serializable {
    private static final long serialVersionUID = 1L;

    private List<RoamDataModel> roamData;
    private List<CsvModel> csvData;
    private List<NoDataInfo> noDataList;
    private List<wlanUserData> wlanUserDataList;
    // Non-null when the NCloud API was unavailable server-side (e.g. expired License MA).
    private String apiStatusMessage;
    // Non-null when a MySQL/MariaDB connection issue occurred during the last update job.
    private String dbStatusMessage;

    public HomePageCacheData(List<RoamDataModel> roamData, List<CsvModel> csvData,
                             List<NoDataInfo> noDataList, List<wlanUserData> wlanUserDataList) {
        this(roamData, csvData, noDataList, wlanUserDataList, null, null);
    }

    public HomePageCacheData(List<RoamDataModel> roamData, List<CsvModel> csvData,
                             List<NoDataInfo> noDataList, List<wlanUserData> wlanUserDataList,
                             String apiStatusMessage) {
        this(roamData, csvData, noDataList, wlanUserDataList, apiStatusMessage, null);
    }

    public HomePageCacheData(List<RoamDataModel> roamData, List<CsvModel> csvData,
                             List<NoDataInfo> noDataList, List<wlanUserData> wlanUserDataList,
                             String apiStatusMessage, String dbStatusMessage) {
        this.roamData = roamData;
        this.csvData = csvData;
        this.noDataList = noDataList;
        this.wlanUserDataList = wlanUserDataList;
        this.apiStatusMessage = apiStatusMessage;
        this.dbStatusMessage = dbStatusMessage;
    }

    public List<RoamDataModel> getRoamData() {
        return roamData;
    }

    public List<CsvModel> getCsvData() {
        return csvData;
    }

    public List<NoDataInfo> getNoDataList() {
        return noDataList;
    }

    public List<wlanUserData> getWlanUserDataList() {
        return wlanUserDataList;
    }

    public String getApiStatusMessage() {
        return apiStatusMessage;
    }

    public String getDbStatusMessage() {
        return dbStatusMessage;
    }
}
