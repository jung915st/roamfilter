package com.mycom.process;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Wrapper class to hold both CSV data results and no-data information
 */
public class CsvDataResult implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private List<CsvModel> csvData;
    private List<NoDataInfo> noDataList;
    
    public CsvDataResult() {
        this.csvData = new ArrayList<>();
        this.noDataList = new ArrayList<>();
    }
    
    public List<CsvModel> getCsvData() {
        return csvData;
    }
    
    public void setCsvData(List<CsvModel> csvData) {
        this.csvData = csvData;
    }
    
    public List<NoDataInfo> getNoDataList() {
        return noDataList;
    }
    
    public void setNoDataList(List<NoDataInfo> noDataList) {
        this.noDataList = noDataList;
    }
    
    public void addCsvData(List<CsvModel> data) {
        if (data != null) {
            this.csvData.addAll(data);
        }
    }
    
    public void addNoDataInfo(NoDataInfo noDataInfo) {
        if (noDataInfo != null) {
            this.noDataList.add(noDataInfo);
        }
    }
    
    public boolean hasNoDataIssues() {
        return noDataList != null && !noDataList.isEmpty();
    }
    
    @Override
    public String toString() {
        return "CsvDataResult{" +
                "csvDataCount=" + (csvData != null ? csvData.size() : 0) +
                ", noDataCount=" + (noDataList != null ? noDataList.size() : 0) +
                '}';
    }
}

