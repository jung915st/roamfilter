package com.mycom;

import static com.mycom.DataPage.createListView;
import com.mycom.process.CsvModel;
import com.mycom.process.RoamDataModel;
import com.mycom.process.DataHandler;
import com.mycom.services.ApiRequestHandler;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.stream.Collectors;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.regex.Pattern;

import org.apache.wicket.Component;
import org.apache.wicket.markup.html.form.StatelessForm;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.slf4j.Logger;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.wicketstuff.annotation.mount.MountPath;
import org.apache.commons.lang3.StringUtils;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.ajax.markup.html.AjaxLink;
import org.apache.wicket.feedback.FeedbackMessage;
import org.apache.wicket.markup.html.panel.FeedbackPanel;

@MountPath("/ncloud-api-test")
public class NCloudApiTestPage extends BasePage {
    private static final long serialVersionUID = 1L;
    private static final Logger logger = org.slf4j.LoggerFactory.getLogger(NCloudApiTestPage.class);
    
    // NCloud API specification: primary data types
    private static final String TYPE_STRING = "String";
    private static final String TYPE_INTEGER = "Integer";
    private static final String TYPE_NUMBER = "Number";
    
    // Additional types for enhanced analysis
    private static final String TYPE_DATETIME = "DateTime";
    private static final String TYPE_IP_ADDRESS = "IP Address";
    private static final String TYPE_MAC_ADDRESS = "MAC Address";
    private static final String TYPE_URL_PATH = "URL/Path";
    private static final String TYPE_EMPTY = "Empty";
    
    // Regular expression patterns for data type detection
    private static final Pattern IP_PATTERN = Pattern.compile("^(?:[0-9]{1,3}\\.){3}[0-9]{1,3}$");
    private static final Pattern MAC_PATTERN = Pattern.compile("^([0-9A-Fa-f]{2}[:-]){5}([0-9A-Fa-f]{2})$");
    private static final Pattern URL_PATH_PATTERN = Pattern.compile("^(https?://|/[\\w/.-]*|\\w+://[\\w/.-]*)");
    private static final Pattern DATETIME_PATTERN = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}\\s+\\d{2}:\\d{2}:\\d{2}$");
    
    private WebMarkupContainer webMarkupContainer;
    private StatelessForm<Void> testForm;
    private FeedbackPanel feedbackPanel;
    private Label summaryLabel;
    private Label columnAnalysisLabel;

    public NCloudApiTestPage(final PageParameters parameters) {
        super(parameters);
        getApplication().getMarkupSettings().setDefaultMarkupEncoding("UTF-8");

        webMarkupContainer = new WebMarkupContainer("container");
        webMarkupContainer.setOutputMarkupId(true);

        testForm = new StatelessForm<Void>("testForm");
        testForm.setOutputMarkupId(true);

        // Add FeedbackPanel for showing operation results
        feedbackPanel = new FeedbackPanel("feedbackPanel");
        feedbackPanel.setOutputMarkupId(true);
        testForm.add(feedbackPanel);

        // Summary label for displaying overall results
        summaryLabel = new Label("summaryLabel", "");
        summaryLabel.setEscapeModelStrings(false);
        summaryLabel.setOutputMarkupId(true);
        testForm.add(summaryLabel);

        // Column analysis label for detailed column information
        columnAnalysisLabel = new Label("columnAnalysisLabel", "");
        columnAnalysisLabel.setEscapeModelStrings(false);
        columnAnalysisLabel.setOutputMarkupId(true);
        testForm.add(columnAnalysisLabel);

        // Add test button to analyze data types
        AjaxLink<Void> analyzeButton = new AjaxLink<Void>("analyzeButton") {
            private static final long serialVersionUID = 1L;

            @Override
            public void onClick(AjaxRequestTarget target) {
                logger.info("Data type analysis button clicked");
                try {
                    performDataTypeAnalysis(target);
                } catch (Exception e) {
                    error("Failed to analyze data types: " + e.getMessage());
                    logger.error("Error during data type analysis: {}", e.getMessage(), e);
                    target.add(feedbackPanel);
                }
            }
        };
        testForm.add(analyzeButton);

        // Initialize with empty CSV data list view
        testForm.add(createCsvDataListView("csvDataList", Collections.emptyList()));

        webMarkupContainer.add(testForm);
        add(webMarkupContainer.setEscapeModelStrings(false));
    }

    /**
     * Performs comprehensive data type analysis on NCloud API CSV data
     */
    private void performDataTypeAnalysis(AjaxRequestTarget target) throws Exception {
        logger.info("Starting NCloud API data type analysis");
        
        // Fetch CSV data from NCloud API
        DataHandler handler = new DataHandler();
        List<CsvModel> csvData = handler.getCsvData();
        
        if (csvData == null || csvData.isEmpty()) {
            warn("No CSV data available for analysis. Please ensure NCloud API data is available.");
            logger.warn("No CSV data found for analysis");
            target.add(feedbackPanel);
            return;
        }

        logger.info("Analyzing {} CSV records", csvData.size());

        // Analyze data types for each column
        Map<String, Map<String, Integer>> columnAnalysis = analyzeColumnDataTypes(csvData);
        
        // Generate analysis summary
        String summary = generateAnalysisSummary(csvData.size(), columnAnalysis);
        summaryLabel.setDefaultModelObject(summary);
        
        // Generate detailed column analysis
        String columnDetails = generateColumnAnalysisDetails(columnAnalysis);
        columnAnalysisLabel.setDefaultModelObject(columnDetails);
        
        // Update CSV data list view with analyzed data
        ListView<CsvModel> updatedListView = createCsvDataListView("csvDataList", csvData);
        testForm.replace(updatedListView);
        
        info("Data type analysis completed successfully. Analyzed " + csvData.size() + " records across " + columnAnalysis.size() + " columns.");
        
        target.add(testForm);
        target.add(feedbackPanel);
        
        logger.info("Data type analysis completed successfully");
    }

    /**
     * Analyzes data types for each column in the CSV data
     */
    private Map<String, Map<String, Integer>> analyzeColumnDataTypes(List<CsvModel> csvData) {
        Map<String, Map<String, Integer>> columnAnalysis = new LinkedHashMap<>();
        
        for (CsvModel record : csvData) {
            analyzeFieldDataType(columnAnalysis, "time", record.getTime());
            analyzeFieldDataType(columnAnalysis, "device", record.getDevice());
            analyzeFieldDataType(columnAnalysis, "hitCount", record.getHitCount());
            analyzeFieldDataType(columnAnalysis, "event", record.getEvent());
            analyzeFieldDataType(columnAnalysis, "severity", record.getSeverity());
            analyzeFieldDataType(columnAnalysis, "srcIp", record.getSrcIp());
            analyzeFieldDataType(columnAnalysis, "srcPort", record.getSrcPort());
            analyzeFieldDataType(columnAnalysis, "dstIp", record.getDstIp());
            analyzeFieldDataType(columnAnalysis, "dstPort", String.valueOf(record.getDstPort()));
            analyzeFieldDataType(columnAnalysis, "action", String.valueOf(record.getAction()));
            analyzeFieldDataType(columnAnalysis, "session", String.valueOf(record.getSession()));
            analyzeFieldDataType(columnAnalysis, "packet", String.valueOf(record.getPacket()));
            analyzeFieldDataType(columnAnalysis, "byteCount", String.valueOf(record.getByteCount()));
            analyzeFieldDataType(columnAnalysis, "srcNatIp", record.getSrcNatIp());
            analyzeFieldDataType(columnAnalysis, "srcNatPort", record.getSrcNatPort());
            analyzeFieldDataType(columnAnalysis, "srcIntf", record.getSrcIntf());
            analyzeFieldDataType(columnAnalysis, "policyId", String.valueOf(record.getPolicyId()));
            analyzeFieldDataType(columnAnalysis, "srcMac", record.getSrcMac());
            analyzeFieldDataType(columnAnalysis, "status", record.getStatus());
            analyzeFieldDataType(columnAnalysis, "srcHost", record.getSrcHost());
            analyzeFieldDataType(columnAnalysis, "src_user", record.getSrc_user());
            analyzeFieldDataType(columnAnalysis, "dst_user", record.getDst_user());
            analyzeFieldDataType(columnAnalysis, "application", record.getApplication());
            analyzeFieldDataType(columnAnalysis, "agent", record.getAgent());
            analyzeFieldDataType(columnAnalysis, "logTime", record.getLogTime());
            analyzeFieldDataType(columnAnalysis, "counter1", record.getCounter1());
            analyzeFieldDataType(columnAnalysis, "deviceName", record.getDeviceName());
            analyzeFieldDataType(columnAnalysis, "netflowReason", record.getNetflowReason());
        }
        
        return columnAnalysis;
    }

    /**
     * Analyzes the data type of a single field value
     */
    private void analyzeFieldDataType(Map<String, Map<String, Integer>> columnAnalysis, String columnName, String value) {
        columnAnalysis.computeIfAbsent(columnName, k -> new HashMap<>());
        Map<String, Integer> typeCount = columnAnalysis.get(columnName);
        
        String detectedType = detectDataType(value);
        typeCount.put(detectedType, typeCount.getOrDefault(detectedType, 0) + 1);
    }

    /**
     * Detects the data type of a given value according to NCloud API specification
     */
    private String detectDataType(String value) {
        // Check for empty/null values first
        if (value == null || value.trim().isEmpty() || "null".equalsIgnoreCase(value.trim())) {
            return TYPE_EMPTY;
        }
        
        value = value.trim();
        
        // Check for DateTime pattern (YYYY-MM-DD HH:MM:SS)
        if (DATETIME_PATTERN.matcher(value).matches()) {
            return TYPE_DATETIME;
        }
        
        // Check for Integer (32-bit signed range: -2,147,483,648 to 2,147,483,647)
        try {
            long longValue = Long.parseLong(value);
            if (longValue >= Integer.MIN_VALUE && longValue <= Integer.MAX_VALUE) {
                return TYPE_INTEGER;
            } else {
                // Numbers outside 32-bit integer range are treated as strings per NCloud API spec
                return TYPE_STRING;
            }
        } catch (NumberFormatException e) {
            // Not an integer, continue checking
        }
        
        // Check for Number (decimal numbers, scientific notation)
        // Only accept numbers with decimal points or scientific notation
        if (value.contains(".") || value.toLowerCase().contains("e")) {
            try {
                Double.parseDouble(value);
                return TYPE_NUMBER;
            } catch (NumberFormatException e) {
                // Not a valid number, continue checking
            }
        }
        
        // Check for IP Address
        if (IP_PATTERN.matcher(value).matches()) {
            String[] octets = value.split("\\.");
            boolean validIP = true;
            for (String octet : octets) {
                try {
                    int octetValue = Integer.parseInt(octet);
                    if (octetValue < 0 || octetValue > 255) {
                        validIP = false;
                        break;
                    }
                } catch (NumberFormatException e) {
                    validIP = false;
                    break;
                }
            }
            if (validIP) {
                return TYPE_IP_ADDRESS;
            }
        }
        
        // Check for MAC Address
        if (MAC_PATTERN.matcher(value).matches()) {
            return TYPE_MAC_ADDRESS;
        }
        
        // Check for URL/Path
        if (URL_PATH_PATTERN.matcher(value).matches()) {
            return TYPE_URL_PATH;
        }
        
        // Default to String for all other values
        return TYPE_STRING;
    }

    /**
     * Generates a summary of the data type analysis
     */
    private String generateAnalysisSummary(int totalRecords, Map<String, Map<String, Integer>> columnAnalysis) {
        StringBuilder summary = new StringBuilder();
        summary.append("<div class='analysis-summary'>");
        summary.append("<h3>NCloud API Data Type Analysis Summary</h3>");
        summary.append("<p><strong>Total Records Analyzed:</strong> ").append(totalRecords).append("</p>");
        summary.append("<p><strong>Total Columns:</strong> ").append(columnAnalysis.size()).append("</p>");
        
        // Data type legend
        summary.append("<div class='data-type-legend'>");
        summary.append("<h4>Data Type Legend</h4>");
        summary.append("<div class='legend-section'>");
        summary.append("<h5>NCloud API Primary Types:</h5>");
        summary.append("<span class='type-badge primary'>").append(TYPE_STRING).append("</span> ");
        summary.append("<span class='type-badge primary'>").append(TYPE_INTEGER).append("</span> ");
        summary.append("<span class='type-badge primary'>").append(TYPE_NUMBER).append("</span>");
        summary.append("</div>");
        summary.append("<div class='legend-section'>");
        summary.append("<h5>Additional Analysis Types:</h5>");
        summary.append("<span class='type-badge additional'>").append(TYPE_DATETIME).append("</span> ");
        summary.append("<span class='type-badge additional'>").append(TYPE_IP_ADDRESS).append("</span> ");
        summary.append("<span class='type-badge additional'>").append(TYPE_MAC_ADDRESS).append("</span> ");
        summary.append("<span class='type-badge additional'>").append(TYPE_URL_PATH).append("</span> ");
        summary.append("<span class='type-badge additional'>").append(TYPE_EMPTY).append("</span>");
        summary.append("</div>");
        summary.append("</div>");
        
        summary.append("</div>");
        return summary.toString();
    }

    /**
     * Generates detailed column analysis information
     */
    private String generateColumnAnalysisDetails(Map<String, Map<String, Integer>> columnAnalysis) {
        StringBuilder details = new StringBuilder();
        details.append("<div class='column-analysis'>");
        details.append("<h3>Column-by-Column Analysis</h3>");
        
        for (Map.Entry<String, Map<String, Integer>> column : columnAnalysis.entrySet()) {
            String columnName = column.getKey();
            Map<String, Integer> typeCounts = column.getValue();
            
            details.append("<div class='column-detail'>");
            details.append("<h4>").append(columnName).append("</h4>");
            
            // Calculate total values and determine primary type
            int totalValues = typeCounts.values().stream().mapToInt(Integer::intValue).sum();
            String primaryType = getPrimaryDataType(typeCounts);
            
            details.append("<p><strong>Primary Type:</strong> ");
            String cssClass = isPrimaryNCloudType(primaryType) ? "primary" : "additional";
            details.append("<span class='type-badge ").append(cssClass).append("'>").append(primaryType).append("</span></p>");
            
            details.append("<div class='type-distribution'>");
            details.append("<h5>Type Distribution:</h5>");
            for (Map.Entry<String, Integer> typeEntry : typeCounts.entrySet().stream()
                    .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                    .collect(Collectors.toList())) {
                String type = typeEntry.getKey();
                int count = typeEntry.getValue();
                double percentage = (double) count / totalValues * 100;
                
                cssClass = isPrimaryNCloudType(type) ? "primary" : "additional";
                details.append("<div class='type-stat'>");
                details.append("<span class='type-badge ").append(cssClass).append("'>").append(type).append("</span>: ");
                details.append(count).append(" (").append(String.format("%.1f", percentage)).append("%)</div>");
            }
            details.append("</div>");
            details.append("</div>");
        }
        
        details.append("</div>");
        return details.toString();
    }

    /**
     * Determines the primary data type for a column based on frequency
     */
    private String getPrimaryDataType(Map<String, Integer> typeCounts) {
        return typeCounts.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(TYPE_STRING);
    }

    /**
     * Checks if a data type is one of the primary NCloud API types
     */
    private boolean isPrimaryNCloudType(String type) {
        return TYPE_STRING.equals(type) || TYPE_INTEGER.equals(type) || TYPE_NUMBER.equals(type);
    }

    /**
     * Creates a ListView for displaying CSV data with data type information
     */
    private ListView<CsvModel> createCsvDataListView(String id, List<CsvModel> csvData) {
        return new ListView<CsvModel>(id, csvData) {
            private static final long serialVersionUID = 1L;

            @Override
            protected void populateItem(ListItem<CsvModel> listItem) {
                CsvModel model = listItem.getModelObject();
                
                // Display key fields with their detected data types
                addFieldWithType(listItem, "time", model.getTime());
                addFieldWithType(listItem, "srcIp", model.getSrcIp());
                addFieldWithType(listItem, "dstIp", model.getDstIp());
                addFieldWithType(listItem, "srcPort", model.getSrcPort());
                addFieldWithType(listItem, "dstPort", String.valueOf(model.getDstPort()));
                addFieldWithType(listItem, "event", model.getEvent());
                addFieldWithType(listItem, "src_user", model.getSrc_user());
                addFieldWithType(listItem, "srcMac", model.getSrcMac());
            }
            
            private void addFieldWithType(ListItem<CsvModel> listItem, String fieldName, String value) {
                String detectedType = detectDataType(value);
                String cssClass = isPrimaryNCloudType(detectedType) ? "primary" : "additional";
                
                Label fieldLabel = new Label(fieldName, 
                    (value != null ? value : "") + 
                    " <span class='type-badge " + cssClass + "'>" + detectedType + "</span>");
                fieldLabel.setEscapeModelStrings(false);
                listItem.add(fieldLabel);
            }
        };
    }
} 