package com.mycom.utils;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mycom.process.CsvModel;

public class csvParser {
    private static final Logger logger = LoggerFactory.getLogger(csvParser.class);

    public List<CsvModel> parseCsvResponse(String csvResponse) {
        List<CsvModel> csvModels = new ArrayList<>();
        
        if (StringUtils.isEmpty(csvResponse)) {
            logger.warn("Empty CSV response received");
            return csvModels;
        }
        
        // Trim the response and check if it's really empty
        String trimmedResponse = csvResponse.trim();
        if (trimmedResponse.isEmpty()) {
            logger.warn("CSV response contains only whitespace");
            return csvModels;
        }
        
        // Check if we have valid CSV with headers
        if (!trimmedResponse.contains(",")) {
            logger.warn("CSV response doesn't contain comma separators: {}", 
                    trimmedResponse.length() > 50 ? trimmedResponse.substring(0, 50) + "..." : trimmedResponse);
            return csvModels;
        }

        try (CSVParser parser = CSVParser.parse(new StringReader(trimmedResponse),
                CSVFormat.DEFAULT.builder()
                    .setHeader()
                    .setSkipHeaderRecord(true)
                    .setIgnoreSurroundingSpaces(true)
                    .build())) {

            logger.debug("CSV headers found: {}", parser.getHeaderMap().keySet());
            
            for (CSVRecord record : parser) {
                try {
                    CsvModel model = new CsvModel();
                    model.setTime(getValueOrEmpty(record, "time"));
                    model.setDevice(getValueOrEmpty(record, "device"));
                    model.setHitCount(getValueOrEmpty(record, "hit_count"));
                    model.setEvent(getValueOrEmpty(record, "event"));
                    model.setSeverity(getValueOrEmpty(record, "severity"));
                    model.setSrcIp(getValueOrEmpty(record, "src_ip"));
                    model.setSrcPort(getValueOrEmpty(record, "src_port"));
                    model.setDstIp(getValueOrEmpty(record, "dst_ip"));
                    model.setDstPort(parseIntSafely(record, "dst_port"));
                    model.setAction(parseIntSafely(record, "action"));
                    model.setSession(parseIntSafely(record, "session"));
                    model.setPacket(parseIntSafely(record, "packet"));
                    model.setByteCount(parseIntSafely(record, "byte"));
                    model.setSrcNatIp(getValueOrEmpty(record, "src_nat_ip"));
                    model.setSrcNatPort(getValueOrEmpty(record, "src_nat_port"));
                    model.setSrcIntf(getValueOrEmpty(record, "src_intf"));
                    model.setPolicyId(parseIntSafely(record, "policy_id"));
                    model.setSrcMac(getValueOrEmpty(record, "src_mac"));
                    model.setStatus(getValueOrEmpty(record, "status"));
                    model.setSrcHost(getValueOrEmpty(record, "src_host"));
                    model.setSrc_user(getValueOrEmpty(record, "src_user"));
                    model.setDst_user(getValueOrEmpty(record, "dst_user"));
                    model.setApplication(getValueOrEmpty(record, "application"));
                    model.setAgent(getValueOrEmpty(record, "agent"));
                    model.setLogTime(getValueOrEmpty(record, "log_time"));
                    model.setCounter1(getValueOrEmpty(record, "counter1"));
                    model.setDeviceName(getValueOrEmpty(record, "device_name"));
                    
                    // Log the model for debugging if it has IP addresses
                    if (StringUtils.isNotEmpty(model.getSrcIp()) || StringUtils.isNotEmpty(model.getDstIp())) {
                        logger.info("Parsed CSV record: src_ip={}, dst_ip={}, src_user={}, time={}", 
                            model.getSrcIp(), model.getDstIp(), model.getSrc_user(), model.getLogTime());
                    }
                    
                    csvModels.add(model);
                } catch (Exception e) {
                    logger.error("Error parsing CSV record: {}", e.getMessage());
                }
            }
            
            logger.info("Successfully parsed {} CSV records", csvModels.size());
        } catch (Exception e) {
            logger.error("Error parsing CSV response: {}", e.getMessage());
            
            // Try to log part of the response for debugging
            if (trimmedResponse.length() > 200) {
                logger.debug("First 200 chars of CSV response: {}", trimmedResponse.substring(0, 200));
            } else {
                logger.debug("Full CSV response: {}", trimmedResponse);
            }
        }
        
        return csvModels;
    }

    private String getValueOrEmpty(CSVRecord record, String column) {
        try {
            String value = record.get(column);
            return value != null ? value.trim() : "";
        } catch (IllegalArgumentException e) {
            // Column doesn't exist in this record
            return "";
        }
    }

    private int parseIntSafely(CSVRecord record, String column) {
        try {
            String value = getValueOrEmpty(record, column);
            return value.isEmpty() ? 0 : Integer.parseInt(value);
        } catch (NumberFormatException e) {
            // Value couldn't be parsed as int
            logger.debug("Could not parse value for column '{}' as integer", column);
            return 0;
        }
    }
}
