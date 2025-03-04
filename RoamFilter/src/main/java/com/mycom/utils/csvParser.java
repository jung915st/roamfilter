package com.mycom.utils;

import com.mycom.process.CsvModel;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class csvParser {
    private static final Logger logger = LoggerFactory.getLogger(csvParser.class);

    public List<CsvModel> parseCsvResponse(String csvResponse) {
        List<CsvModel> csvModels = new ArrayList<>();
        if (csvResponse == null || csvResponse.trim().isEmpty()) {
            logger.warn("Empty CSV response received");
            return csvModels;
        }

        try (CSVParser parser = CSVParser.parse(new StringReader(csvResponse),
                CSVFormat.DEFAULT.withFirstRecordAsHeader().withTrim())) {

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
                    
                    csvModels.add(model);
                } catch (Exception e) {
                    logger.error("Error parsing CSV record: {}", e.getMessage());
                }
            }
        } catch (Exception e) {
            logger.error("Error parsing CSV response: {}", e.getMessage());
        }
        
        return csvModels;
    }

    private String getValueOrEmpty(CSVRecord record, String column) {
        try {
            return record.get(column);
        } catch (IllegalArgumentException e) {
            return "";
        }
    }

    private int parseIntSafely(CSVRecord record, String column) {
        try {
            String value = getValueOrEmpty(record, column);
            return value.isEmpty() ? 0 : Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
