package com.mycom;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;

/**
 * Standalone unit tests for data type detection logic
 * Tests the same logic used in NCloudApiTestPage without Wicket dependencies
 */
public class DataTypeDetectionTest {
    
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

    @Test
    @DisplayName("Test data type detection for String values")
    public void testStringDataTypeDetection() {
        // Test various string values that should be detected as String type
        assertEquals(TYPE_STRING, detectDataType("hello world"));
        assertEquals(TYPE_STRING, detectDataType("test_user_123"));
        assertEquals(TYPE_STRING, detectDataType("some random text"));
        assertEquals(TYPE_STRING, detectDataType("999999999999999999999")); // Very large number should be String
    }

    @Test
    @DisplayName("Test data type detection for Integer values")
    public void testIntegerDataTypeDetection() {
        // Test valid integers within 32-bit range
        assertEquals(TYPE_INTEGER, detectDataType("123"));
        assertEquals(TYPE_INTEGER, detectDataType("-456"));
        assertEquals(TYPE_INTEGER, detectDataType("0"));
        assertEquals(TYPE_INTEGER, detectDataType("2147483647")); // Max int
        assertEquals(TYPE_INTEGER, detectDataType("-2147483648")); // Min int
        
        // Test numbers outside 32-bit range should be String
        assertEquals(TYPE_STRING, detectDataType("2147483648")); // Max int + 1
        assertEquals(TYPE_STRING, detectDataType("-2147483649")); // Min int - 1
    }

    @Test
    @DisplayName("Test data type detection for Number values")
    public void testNumberDataTypeDetection() {
        // Test decimal numbers
        assertEquals(TYPE_NUMBER, detectDataType("123.45"));
        assertEquals(TYPE_NUMBER, detectDataType("-67.89"));
        assertEquals(TYPE_NUMBER, detectDataType("0.123"));
        assertEquals(TYPE_NUMBER, detectDataType("3.14159"));
        
        // Test scientific notation
        assertEquals(TYPE_NUMBER, detectDataType("1.23e10"));
        assertEquals(TYPE_NUMBER, detectDataType("4.56E-7"));
    }

    @Test
    @DisplayName("Test data type detection for IP addresses")
    public void testIPAddressDataTypeDetection() {
        // Test valid IP addresses
        assertEquals(TYPE_IP_ADDRESS, detectDataType("192.168.1.1"));
        assertEquals(TYPE_IP_ADDRESS, detectDataType("10.0.0.1"));
        assertEquals(TYPE_IP_ADDRESS, detectDataType("255.255.255.255"));
        assertEquals(TYPE_IP_ADDRESS, detectDataType("0.0.0.0"));
        
        // Test invalid IP addresses (should be String)
        assertEquals(TYPE_STRING, detectDataType("256.1.1.1")); // Invalid octet
        assertEquals(TYPE_STRING, detectDataType("192.168.1")); // Missing octet
        assertEquals(TYPE_STRING, detectDataType("192.168.1.1.1")); // Too many octets
    }

    @Test
    @DisplayName("Test data type detection for MAC addresses")
    public void testMACAddressDataTypeDetection() {
        // Test valid MAC addresses
        assertEquals(TYPE_MAC_ADDRESS, detectDataType("00:11:22:33:44:55"));
        assertEquals(TYPE_MAC_ADDRESS, detectDataType("AA:BB:CC:DD:EE:FF"));
        assertEquals(TYPE_MAC_ADDRESS, detectDataType("00-11-22-33-44-55"));
        assertEquals(TYPE_MAC_ADDRESS, detectDataType("aa:bb:cc:dd:ee:ff"));
        
        // Test invalid MAC addresses (should be String)
        assertEquals(TYPE_STRING, detectDataType("00:11:22:33:44")); // Too short
        assertEquals(TYPE_STRING, detectDataType("GG:11:22:33:44:55")); // Invalid hex
    }

    @Test
    @DisplayName("Test data type detection for DateTime values")
    public void testDateTimeDataTypeDetection() {
        // Test valid DateTime format (YYYY-MM-DD HH:MM:SS)
        assertEquals(TYPE_DATETIME, detectDataType("2023-12-25 14:30:45"));
        assertEquals(TYPE_DATETIME, detectDataType("2024-01-01 00:00:00"));
        assertEquals(TYPE_DATETIME, detectDataType("2024-06-15 23:59:59"));
        
        // Test invalid DateTime formats (should be String)
        assertEquals(TYPE_STRING, detectDataType("2023/12/25 14:30:45")); // Wrong date separator
        assertEquals(TYPE_STRING, detectDataType("2023-12-25T14:30:45")); // ISO format
        assertEquals(TYPE_STRING, detectDataType("12/25/2023 14:30:45")); // US format
    }

    @Test
    @DisplayName("Test data type detection for URL/Path values")
    public void testURLPathDataTypeDetection() {
        // Test valid URLs and paths
        assertEquals(TYPE_URL_PATH, detectDataType("https://example.com"));
        assertEquals(TYPE_URL_PATH, detectDataType("http://test.org/path"));
        assertEquals(TYPE_URL_PATH, detectDataType("/usr/local/bin"));
        assertEquals(TYPE_URL_PATH, detectDataType("ftp://files.example.com"));
        
        // Test values that don't match URL/Path pattern (should be String)
        assertEquals(TYPE_STRING, detectDataType("not a url"));
        assertEquals(TYPE_STRING, detectDataType("example.com")); // Missing protocol
    }

    @Test
    @DisplayName("Test data type detection for Empty values")
    public void testEmptyDataTypeDetection() {
        // Test empty and null values
        assertEquals(TYPE_EMPTY, detectDataType(""));
        assertEquals(TYPE_EMPTY, detectDataType(null));
        assertEquals(TYPE_EMPTY, detectDataType("null"));
        assertEquals(TYPE_EMPTY, detectDataType("NULL"));
        assertEquals(TYPE_EMPTY, detectDataType("   ")); // Whitespace only
    }

    @Test
    @DisplayName("Test data type priority and edge cases")
    public void testDataTypePriorityAndEdgeCases() {
        // Test that IP address detection takes precedence over other patterns
        assertEquals(TYPE_IP_ADDRESS, detectDataType("127.0.0.1"));
        
        // Test that integer detection works for edge values
        assertEquals(TYPE_INTEGER, detectDataType("2147483647"));
        assertEquals(TYPE_STRING, detectDataType("2147483648"));
        
        // Test whitespace trimming
        assertEquals(TYPE_INTEGER, detectDataType("  123  "));
        assertEquals(TYPE_NUMBER, detectDataType("  45.67  "));
    }

    /**
     * Detects the data type of a given value according to NCloud API specification
     * This is a copy of the logic from NCloudApiTestPage for standalone testing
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
} 