package com.mycom;

import static com.mycom.DataPage.createListView;
import com.mycom.process.CsvModel;
import com.mycom.model.NetflowData;
import com.mycom.process.DataHandler;
import com.mycom.services.ApiRequestHandler;
import com.mycom.utils.csvParser;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.regex.Pattern;

import org.apache.wicket.Component;
import org.apache.wicket.markup.html.form.StatelessForm;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.slf4j.Logger;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.WebMarkupContainer;
import com.mycom.DataPage;
import org.wicketstuff.annotation.mount.MountPath;
import org.json.JSONObject;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.ajax.markup.html.AjaxLink;
import org.apache.wicket.model.Model;
import org.apache.wicket.feedback.FeedbackMessage;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.markup.html.link.Link;
import java.io.IOException;
import java.io.ObjectInputStream;

/**
 * NCloud API Data Type Test Page
 * Tests and analyzes data types in NCloud API responses according to API specification
 */
@MountPath("/ncloud-test")
public class NCloudApiTestPage extends BasePage {
    private static final long serialVersionUID = 1L;
    private static final Logger logger = org.slf4j.LoggerFactory.getLogger(NCloudApiTestPage.class);
    
    private Label testResultsLabel;
    private WebMarkupContainer testContainer;
    private WebMarkupContainer loadingOverlay;
    private StatelessForm<Void> testForm;
    private FeedbackPanel feedbackPanel;
    
    // Data type analysis results
    private List<DataTypeTestResult> testResults;
    
    /**
     * Inner class to hold data type analysis results
     */
    public static class DataTypeTestResult implements java.io.Serializable {
        private static final long serialVersionUID = 1L;
        
        private String columnName;
        private Map<String, Integer> dataTypes;
        private List<String> sampleValues;
        private int nullCount;
        private int totalCount;
        private String primaryType;
        
        public DataTypeTestResult() {
            this.dataTypes = new HashMap<>();
            this.sampleValues = new ArrayList<>();
        }
        
        // Getters and setters
        public String getColumnName() { return columnName; }
        public void setColumnName(String columnName) { this.columnName = columnName; }
        
        public Map<String, Integer> getDataTypes() { return dataTypes; }
        public void setDataTypes(Map<String, Integer> dataTypes) { this.dataTypes = dataTypes; }
        
        public List<String> getSampleValues() { return sampleValues; }
        public void setSampleValues(List<String> sampleValues) { this.sampleValues = sampleValues; }
        
        public int getNullCount() { return nullCount; }
        public void setNullCount(int nullCount) { this.nullCount = nullCount; }
        
        public int getTotalCount() { return totalCount; }
        public void setTotalCount(int totalCount) { this.totalCount = totalCount; }
        
        public String getPrimaryType() { return primaryType; }
        public void setPrimaryType(String primaryType) { this.primaryType = primaryType; }
        
        public String getTypeDistribution() {
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<String, Integer> entry : dataTypes.entrySet()) {
                if (sb.length() > 0) sb.append(", ");
                double percentage = (double) entry.getValue() / totalCount * 100;
                sb.append(String.format("%s: %d (%.1f%%)", entry.getKey(), entry.getValue(), percentage));
            }
            return sb.toString();
        }
        
        public String getSampleValuesString() {
            if (sampleValues.isEmpty()) return "No samples available";
            return String.join(", ", sampleValues.subList(0, Math.min(3, sampleValues.size())));
        }
    }

    public NCloudApiTestPage(final PageParameters parameters) {
        super(parameters);
        
        logger.info("Initializing NCloud API Test Page");
        
        testContainer = new WebMarkupContainer("container");
        testContainer.setOutputMarkupId(true);
        
        // Add loading overlay, initially hidden
        loadingOverlay = new WebMarkupContainer("loadingOverlay");
        loadingOverlay.setOutputMarkupPlaceholderTag(true);
        loadingOverlay.setVisible(false);
        testContainer.add(loadingOverlay);
        
        // Initialize test results
        testResults = new ArrayList<>();
        
        // Create form and add components
        testForm = new StatelessForm<Void>("testForm");
        testForm.setOutputMarkupId(true);
        
        // Add feedback panel
        feedbackPanel = new FeedbackPanel("feedbackPanel");
        feedbackPanel.setOutputMarkupId(true);
        testForm.add(feedbackPanel);
        
        // Add test results label
        testResultsLabel = new Label("testResults");
        testResultsLabel.setEscapeModelStrings(false);
        testForm.add(testResultsLabel);
        
        // Add the test button
        addTestButton();
        
        // Add back to homepage link
        addBackToHomeLink();
        
        // Add ListView for test results
        addTestResultsView();
        
        testContainer.add(testForm);
        add(testContainer);
        
        logger.info("NCloud API Test Page initialized successfully");
    }
    
    /**
     * Add the test button to run NCloud API data type analysis
     */
    private void addTestButton() {
        AjaxLink<Void> testButton = new AjaxLink<Void>("testButton") {
            private static final long serialVersionUID = 1L;

            @Override
            public void onClick(AjaxRequestTarget target) {
                logger.info("NCloud API data type test button clicked");
                
                // Show loading overlay
                showLoadingOverlay(target);
                
                try {
                    // Run the data type analysis
                    runDataTypeAnalysis();
                    
                    // Update the results display
                    updateTestResultsDisplay();
                    
                    // Add the form to target for refresh
                    target.add(testForm);
                    
                    info("NCloud API data type analysis completed successfully");
                    target.add(feedbackPanel);
                    
                    logger.info("NCloud API data type analysis completed");
                    
                } catch (Exception e) {
                    logger.error("Error during NCloud API data type analysis: {}", e.getMessage(), e);
                    error("Error during analysis: " + e.getMessage());
                    target.add(feedbackPanel);
                } finally {
                    // Hide loading overlay
                    hideLoadingOverlay(target);
                }
            }
        };
        testForm.add(testButton);
    }
    
    /**
     * Add back to homepage link
     */
    private void addBackToHomeLink() {
        Link<Void> backLink = new Link<Void>("backToHome") {
            private static final long serialVersionUID = 1L;
            
            @Override
            public void onClick() {
                setResponsePage(HomePage.class);
            }
        };
        testForm.add(backLink);
    }
    
    /**
     * Add ListView for displaying test results
     */
    private void addTestResultsView() {
        ListView<DataTypeTestResult> resultsView = new ListView<DataTypeTestResult>("testResultsList", testResults) {
            private static final long serialVersionUID = 1L;
            
            @Override
            protected void populateItem(ListItem<DataTypeTestResult> item) {
                DataTypeTestResult result = item.getModelObject();
                
                item.add(new Label("columnName", result.getColumnName()));
                item.add(new Label("sampleValues", result.getSampleValuesString()));
                item.add(new Label("typeDistribution", result.getTypeDistribution()));
                item.add(new Label("nullCount", result.getNullCount() + " / " + result.getTotalCount()));
                
                // Add primary type with CSS class for styling
                Label primaryTypeLabel = new Label("primaryType", result.getPrimaryType());
                String cssClass = "primary-type";
                if ("String".equals(result.getPrimaryType()) || "Integer".equals(result.getPrimaryType()) || "Number".equals(result.getPrimaryType())) {
                    cssClass += " ncloud-primary";
                } else {
                    cssClass += " additional-type";
                }
                primaryTypeLabel.add(AttributeModifier.replace("class", cssClass));
                item.add(primaryTypeLabel);
            }
        };
        testForm.add(resultsView);
    }
    
    /**
     * Run the data type analysis on NCloud API data
     */
    private void runDataTypeAnalysis() throws Exception {
        logger.info("Starting NCloud API data type analysis");
        
        // Clear previous results
        testResults.clear();
        
        // Get CSV data from the existing DataHandler
        DataHandler handler = new DataHandler();
        List<CsvModel> csvData = handler.getCsvData();
        
        if (csvData == null || csvData.isEmpty()) {
            logger.warn("No CSV data available for analysis");
            testResults.add(createEmptyResult());
            return;
        }
        
        logger.info("Analyzing {} CSV records for data type patterns", csvData.size());
        
        // Analyze each field in the CSV data
        analyzeField("time", csvData, CsvModel::getTime);
        analyzeField("device", csvData, CsvModel::getDevice);
        analyzeField("hit_count", csvData, CsvModel::getHitCount);
        analyzeField("event", csvData, CsvModel::getEvent);
        analyzeField("severity", csvData, CsvModel::getSeverity);
        analyzeField("src_ip", csvData, CsvModel::getSrcIp);
        analyzeField("src_port", csvData, CsvModel::getSrcPort);
        analyzeField("dst_ip", csvData, CsvModel::getDstIp);
        analyzeField("dst_port", csvData, model -> String.valueOf(model.getDstPort()));
        analyzeField("src_user", csvData, CsvModel::getSrc_user);
        analyzeField("dst_user", csvData, CsvModel::getDst_user);
        analyzeField("application", csvData, CsvModel::getApplication);
        analyzeField("log_time", csvData, CsvModel::getLogTime);
        
        logger.info("Data type analysis completed for {} fields", testResults.size());
    }
    
    /**
     * Analyze a specific field for data types
     */
    private void analyzeField(String fieldName, List<CsvModel> csvData, 
                            java.util.function.Function<CsvModel, String> fieldExtractor) {
        
        DataTypeTestResult result = new DataTypeTestResult();
        result.setColumnName(fieldName);
        
        Map<String, Integer> typeCount = new HashMap<>();
        List<String> samples = new ArrayList<>();
        int nullCount = 0;
        
        for (CsvModel model : csvData) {
            String value = fieldExtractor.apply(model);
            
            if (value == null || value.trim().isEmpty()) {
                nullCount++;
                continue;
            }
            
            String dataType = detectDataType(value);
            typeCount.put(dataType, typeCount.getOrDefault(dataType, 0) + 1);
            
            // Collect sample values (first 3 unique)
            if (samples.size() < 3 && !samples.contains(value)) {
                samples.add(value);
            }
        }
        
        result.setDataTypes(typeCount);
        result.setSampleValues(samples);
        result.setNullCount(nullCount);
        result.setTotalCount(csvData.size());
        
        // Determine primary type (NCloud API types take precedence)
        String primaryType = determinePrimaryType(typeCount);
        result.setPrimaryType(primaryType);
        
        testResults.add(result);
        
        logger.debug("Analyzed field '{}': primary type={}, samples={}", 
                    fieldName, primaryType, samples.size());
    }
    
    /**
     * Detect data type of a value according to NCloud API specification
     * NCloud API supports: String, Integer, Number
     * Additional types for analysis: DateTime, IP Address, MAC Address, URL/Path, Empty
     */
    public static String detectDataType(String value) {
        if (value == null || value.trim().isEmpty()) {
            return "Empty";
        }
        
        String trimmed = value.trim();
        
        // Check for integer (whole numbers)
        if (Pattern.matches("^-?\\d+$", trimmed)) {
            try {
                long num = Long.parseLong(trimmed);
                // Check if it's within 32-bit integer range
                if (num >= Integer.MIN_VALUE && num <= Integer.MAX_VALUE) {
                    return "Integer";
                } else {
                    // Very large numbers are treated as strings
                    return "String";
                }
            } catch (NumberFormatException e) {
                return "String";
            }
        }
        
        // Check for number (includes decimals)
        if (Pattern.matches("^-?\\d*\\.\\d+$", trimmed) || Pattern.matches("^-?\\d+\\.\\d*$", trimmed)) {
            return "Number";
        }
        
        // Check for scientific notation numbers
        if (Pattern.matches("^-?\\d+(\\.\\d+)?[eE][+-]?\\d+$", trimmed)) {
            return "Number";
        }
        
        // Check for datetime (useful for log analysis)
        if (Pattern.matches("^\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}$", trimmed)) {
            return "DateTime";
        }
        
        // Check for IP address (common in network logs)
        if (Pattern.matches("^\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}$", trimmed)) {
            String[] parts = trimmed.split("\\.");
            boolean validIp = true;
            for (String part : parts) {
                try {
                    int octet = Integer.parseInt(part);
                    if (octet < 0 || octet > 255) {
                        validIp = false;
                        break;
                    }
                } catch (NumberFormatException e) {
                    validIp = false;
                    break;
                }
            }
            if (validIp) {
                return "IP Address";
            }
        }
        
        // Check for MAC address (common in network logs)
        if (Pattern.matches("^[0-9A-Fa-f]{2}:[0-9A-Fa-f]{2}:[0-9A-Fa-f]{2}:[0-9A-Fa-f]{2}:[0-9A-Fa-f]{2}:[0-9A-Fa-f]{2}$", trimmed)) {
            return "MAC Address";
        }
        
        // Check for URL/Path (common in web logs)
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://") || trimmed.startsWith("/")) {
            return "URL/Path";
        }
        
        // Default to string for everything else
        return "String";
    }
    
    /**
     * Determine the primary data type based on NCloud API specification
     */
    private String determinePrimaryType(Map<String, Integer> typeCount) {
        if (typeCount.isEmpty()) {
            return "String"; // Default
        }
        
        // NCloud API primary types (in order of preference)
        String[] primaryTypes = {"Integer", "Number", "String"};
        
        int maxCount = 0;
        String primaryType = "String"; // Default
        
        // First, check for NCloud API primary types
        for (String type : primaryTypes) {
            int count = typeCount.getOrDefault(type, 0);
            if (count > maxCount) {
                maxCount = count;
                primaryType = type;
            }
        }
        
        // If no primary types found, use the most common type
        if (maxCount == 0) {
            for (Map.Entry<String, Integer> entry : typeCount.entrySet()) {
                if (entry.getValue() > maxCount) {
                    maxCount = entry.getValue();
                    primaryType = entry.getKey();
                }
            }
        }
        
        return primaryType;
    }
    
    /**
     * Create an empty result for when no data is available
     */
    private DataTypeTestResult createEmptyResult() {
        DataTypeTestResult result = new DataTypeTestResult();
        result.setColumnName("No Data Available");
        result.getDataTypes().put("Empty", 1);
        result.setSampleValues(Collections.singletonList("No CSV data found"));
        result.setNullCount(1);
        result.setTotalCount(1);
        result.setPrimaryType("Empty");
        return result;
    }
    
    /**
     * Update the test results display
     */
    private void updateTestResultsDisplay() {
        if (testResults.isEmpty()) {
            testResultsLabel.setDefaultModel(Model.of("<p>No test results available.</p>"));
            return;
        }
        
        StringBuilder html = new StringBuilder();
        html.append("<h3>NCloud API Data Type Analysis Results</h3>");
        html.append("<p><strong>Total Records Analyzed:</strong> ").append(testResults.get(0).getTotalCount()).append("</p>");
        html.append("<p><strong>Fields Analyzed:</strong> ").append(testResults.size()).append("</p>");
        
        // Add summary
        int ncloudPrimaryTypes = 0;
        int additionalTypes = 0;
        for (DataTypeTestResult result : testResults) {
            String primaryType = result.getPrimaryType();
            if ("String".equals(primaryType) || "Integer".equals(primaryType) || "Number".equals(primaryType)) {
                ncloudPrimaryTypes++;
            } else {
                additionalTypes++;
            }
        }
        
        html.append("<div class=\"analysis-summary\">");
        html.append("<h4>Summary:</h4>");
        html.append("<p><strong>NCloud API Primary Types:</strong> ").append(ncloudPrimaryTypes).append(" fields</p>");
        html.append("<p><strong>Additional Analysis Types:</strong> ").append(additionalTypes).append(" fields</p>");
        html.append("<p><em>NCloud API officially supports: String, Integer, and Number data types.</em></p>");
        html.append("</div>");
        
        testResultsLabel.setDefaultModel(Model.of(html.toString()));
    }
    
    /**
     * Shows the loading overlay
     */
    private void showLoadingOverlay(AjaxRequestTarget target) {
        if (loadingOverlay != null) {
            loadingOverlay.setVisible(true);
            target.add(loadingOverlay);
            logger.debug("Loading overlay shown");
        }
    }
    
    /**
     * Hides the loading overlay
     */
    private void hideLoadingOverlay(AjaxRequestTarget target) {
        if (loadingOverlay != null) {
            loadingOverlay.setVisible(false);
            target.add(loadingOverlay);
            logger.debug("Loading overlay hidden");
        }
    }
} 