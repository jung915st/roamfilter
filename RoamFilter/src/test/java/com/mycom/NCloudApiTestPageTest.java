package com.mycom;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

/**
 * Unit tests for NCloudApiTestPage
 * Tests data type detection logic without full Wicket environment
 */
public class NCloudApiTestPageTest {
    
    private NCloudApiTestPage testPage;

    @BeforeEach
    public void setUp() {
        // Create instance without full Wicket initialization for testing detectDataType method
        testPage = new NCloudApiTestPage(null) {
            // Override constructor to skip Wicket initialization for testing
            @Override
            protected void onInitialize() {
                // Skip super.onInitialize() to avoid Wicket dependencies in tests
            }
        };
    }

    @Test
    @DisplayName("Test data type detection for String values")
    public void testStringDataTypeDetection() {
        // Test various string values that should be detected as String type
        assertEquals("String", detectDataTypePublic("hello world"));
        assertEquals("String", detectDataTypePublic("test_user_123"));
        assertEquals("String", detectDataTypePublic("some random text"));
        assertEquals("String", detectDataTypePublic("999999999999999999999")); // Very large number should be String
    }

    @Test
    @DisplayName("Test data type detection for Integer values")
    public void testIntegerDataTypeDetection() {
        // Test valid integers within 32-bit range
        assertEquals("Integer", detectDataTypePublic("123"));
        assertEquals("Integer", detectDataTypePublic("-456"));
        assertEquals("Integer", detectDataTypePublic("0"));
        assertEquals("Integer", detectDataTypePublic("2147483647")); // Max int
        assertEquals("Integer", detectDataTypePublic("-2147483648")); // Min int
        
        // Test numbers outside 32-bit range should be String
        assertEquals("String", detectDataTypePublic("2147483648")); // Max int + 1
        assertEquals("String", detectDataTypePublic("-2147483649")); // Min int - 1
    }

    @Test
    @DisplayName("Test data type detection for Number values")
    public void testNumberDataTypeDetection() {
        // Test decimal numbers
        assertEquals("Number", detectDataTypePublic("123.45"));
        assertEquals("Number", detectDataTypePublic("-67.89"));
        assertEquals("Number", detectDataTypePublic("0.123"));
        assertEquals("Number", detectDataTypePublic("3.14159"));
        
        // Test scientific notation
        assertEquals("Number", detectDataTypePublic("1.23e10"));
        assertEquals("Number", detectDataTypePublic("4.56E-7"));
    }

    @Test
    @DisplayName("Test data type detection for IP addresses")
    public void testIPAddressDataTypeDetection() {
        // Test valid IP addresses
        assertEquals("IP Address", detectDataTypePublic("192.168.1.1"));
        assertEquals("IP Address", detectDataTypePublic("10.0.0.1"));
        assertEquals("IP Address", detectDataTypePublic("255.255.255.255"));
        assertEquals("IP Address", detectDataTypePublic("0.0.0.0"));
        
        // Test invalid IP addresses (should be String)
        assertEquals("String", detectDataTypePublic("256.1.1.1")); // Invalid octet
        assertEquals("String", detectDataTypePublic("192.168.1")); // Missing octet
        assertEquals("String", detectDataTypePublic("192.168.1.1.1")); // Too many octets
    }

    @Test
    @DisplayName("Test data type detection for MAC addresses")
    public void testMACAddressDataTypeDetection() {
        // Test valid MAC addresses
        assertEquals("MAC Address", detectDataTypePublic("00:11:22:33:44:55"));
        assertEquals("MAC Address", detectDataTypePublic("AA:BB:CC:DD:EE:FF"));
        assertEquals("MAC Address", detectDataTypePublic("00-11-22-33-44-55"));
        assertEquals("MAC Address", detectDataTypePublic("aa:bb:cc:dd:ee:ff"));
        
        // Test invalid MAC addresses (should be String)
        assertEquals("String", detectDataTypePublic("00:11:22:33:44")); // Too short
        assertEquals("String", detectDataTypePublic("GG:11:22:33:44:55")); // Invalid hex
    }

    @Test
    @DisplayName("Test data type detection for DateTime values")
    public void testDateTimeDataTypeDetection() {
        // Test valid DateTime format (YYYY-MM-DD HH:MM:SS)
        assertEquals("DateTime", detectDataTypePublic("2023-12-25 14:30:45"));
        assertEquals("DateTime", detectDataTypePublic("2024-01-01 00:00:00"));
        assertEquals("DateTime", detectDataTypePublic("2024-06-15 23:59:59"));
        
        // Test invalid DateTime formats (should be String)
        assertEquals("String", detectDataTypePublic("2023/12/25 14:30:45")); // Wrong date separator
        assertEquals("String", detectDataTypePublic("2023-12-25T14:30:45")); // ISO format
        assertEquals("String", detectDataTypePublic("12/25/2023 14:30:45")); // US format
    }

    @Test
    @DisplayName("Test data type detection for URL/Path values")
    public void testURLPathDataTypeDetection() {
        // Test valid URLs and paths
        assertEquals("URL/Path", detectDataTypePublic("https://example.com"));
        assertEquals("URL/Path", detectDataTypePublic("http://test.org/path"));
        assertEquals("URL/Path", detectDataTypePublic("/usr/local/bin"));
        assertEquals("URL/Path", detectDataTypePublic("ftp://files.example.com"));
        
        // Test values that don't match URL/Path pattern (should be String)
        assertEquals("String", detectDataTypePublic("not a url"));
        assertEquals("String", detectDataTypePublic("example.com")); // Missing protocol
    }

    @Test
    @DisplayName("Test data type detection for Empty values")
    public void testEmptyDataTypeDetection() {
        // Test empty and null values
        assertEquals("Empty", detectDataTypePublic(""));
        assertEquals("Empty", detectDataTypePublic(null));
        assertEquals("Empty", detectDataTypePublic("null"));
        assertEquals("Empty", detectDataTypePublic("NULL"));
        assertEquals("Empty", detectDataTypePublic("   ")); // Whitespace only
    }

    @Test
    @DisplayName("Test data type priority and edge cases")
    public void testDataTypePriorityAndEdgeCases() {
        // Test that IP address detection takes precedence over other patterns
        assertEquals("IP Address", detectDataTypePublic("127.0.0.1"));
        
        // Test that integer detection works for edge values
        assertEquals("Integer", detectDataTypePublic("2147483647"));
        assertEquals("String", detectDataTypePublic("2147483648"));
        
        // Test whitespace trimming
        assertEquals("Integer", detectDataTypePublic("  123  "));
        assertEquals("Number", detectDataTypePublic("  45.67  "));
    }

    /**
     * Helper method to access the private detectDataType method via reflection
     * This is for testing purposes only
     */
    private String detectDataTypePublic(String value) {
        try {
            java.lang.reflect.Method method = NCloudApiTestPage.class.getDeclaredMethod("detectDataType", String.class);
            method.setAccessible(true);
            return (String) method.invoke(testPage, value);
        } catch (Exception e) {
            fail("Failed to invoke detectDataType method: " + e.getMessage());
            return null;
        }
    }
} 