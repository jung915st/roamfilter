package com.mycom;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for NCloud API data type detection functionality
 */
public class NCloudApiTestPageTest {
    
    @BeforeEach
    public void setUp() {
        // Setup test data if needed
    }
    
    @Test
    public void testDetectDataType_Integer() {
        // Test positive integers
        assertEquals("Integer", NCloudApiTestPage.detectDataType("123"));
        assertEquals("Integer", NCloudApiTestPage.detectDataType("0"));
        assertEquals("Integer", NCloudApiTestPage.detectDataType("-456"));
        assertEquals("Integer", NCloudApiTestPage.detectDataType("2147483647")); // Max 32-bit int
        assertEquals("Integer", NCloudApiTestPage.detectDataType("-2147483648")); // Min 32-bit int
    }
    
    @Test
    public void testDetectDataType_Number() {
        // Test decimal numbers
        assertEquals("Number", NCloudApiTestPage.detectDataType("123.45"));
        assertEquals("Number", NCloudApiTestPage.detectDataType("-67.89"));
        assertEquals("Number", NCloudApiTestPage.detectDataType("0.0"));
        assertEquals("Number", NCloudApiTestPage.detectDataType("3.14159"));
        
        // Test scientific notation
        assertEquals("Number", NCloudApiTestPage.detectDataType("1.23e10"));
        assertEquals("Number", NCloudApiTestPage.detectDataType("-2.5E-3"));
    }
    
    @Test
    public void testDetectDataType_String() {
        // Test regular strings
        assertEquals("String", NCloudApiTestPage.detectDataType("FortiGate3700D-VDOM"));
        assertEquals("String", NCloudApiTestPage.detectDataType("TCP"));
        assertEquals("String", NCloudApiTestPage.detectDataType("app-ctrl"));
        assertEquals("String", NCloudApiTestPage.detectDataType("Information"));
        assertEquals("String", NCloudApiTestPage.detectDataType("US"));
        assertEquals("String", NCloudApiTestPage.detectDataType("  TW  "));
        
        // Test very large numbers (should be treated as strings)
        assertEquals("String", NCloudApiTestPage.detectDataType("9223372036854775808"));
        assertEquals("String", NCloudApiTestPage.detectDataType("1736820105748331328")); // Large timestamp
    }
    
    @Test
    public void testDetectDataType_DateTime() {
        // Test datetime format
        assertEquals("DateTime", NCloudApiTestPage.detectDataType("2025-01-07 17:03:10"));
        assertEquals("DateTime", NCloudApiTestPage.detectDataType("2025-01-14 10:01:45"));
        assertEquals("DateTime", NCloudApiTestPage.detectDataType("2025-04-08 09:11:07"));
    }
    
    @Test
    public void testDetectDataType_IPAddress() {
        // Test valid IP addresses
        assertEquals("IP Address", NCloudApiTestPage.detectDataType("120.109.250.123"));
        assertEquals("IP Address", NCloudApiTestPage.detectDataType("10.255.145.230"));
        assertEquals("IP Address", NCloudApiTestPage.detectDataType("163.17.40.1"));
        assertEquals("IP Address", NCloudApiTestPage.detectDataType("34.227.7.138"));
        assertEquals("IP Address", NCloudApiTestPage.detectDataType("192.168.1.1"));
        
        // Test invalid IP addresses (should be strings)
        assertEquals("String", NCloudApiTestPage.detectDataType("999.999.999.999"));
        assertEquals("String", NCloudApiTestPage.detectDataType("192.168.1"));
        assertEquals("String", NCloudApiTestPage.detectDataType("192.168.1.256"));
    }
    
    @Test
    public void testDetectDataType_MACAddress() {
        // Test valid MAC addresses
        assertEquals("MAC Address", NCloudApiTestPage.detectDataType("00:08:22:86:F6:FB"));
        assertEquals("MAC Address", NCloudApiTestPage.detectDataType("3A:CE:5A:8A:67:82"));
        assertEquals("MAC Address", NCloudApiTestPage.detectDataType("C8:21:58:EC:5B:CB"));
        assertEquals("MAC Address", NCloudApiTestPage.detectDataType("34:23:87:24:1B:51"));
    }
    
    @Test
    public void testDetectDataType_URLPath() {
        // Test URL/Path detection
        assertEquals("URL/Path", NCloudApiTestPage.detectDataType("/detail/getOfferListNew"));
        assertEquals("URL/Path", NCloudApiTestPage.detectDataType("/nocache/LiveInfo.txt"));
        assertEquals("URL/Path", NCloudApiTestPage.detectDataType("https://example.com"));
        assertEquals("URL/Path", NCloudApiTestPage.detectDataType("http://imgcdn.ptvcdn.net"));
    }
    
    @Test
    public void testDetectDataType_Empty() {
        // Test empty values
        assertEquals("Empty", NCloudApiTestPage.detectDataType(""));
        assertEquals("Empty", NCloudApiTestPage.detectDataType("   "));
        assertEquals("Empty", NCloudApiTestPage.detectDataType("  "));
        assertEquals("Empty", NCloudApiTestPage.detectDataType(null));
    }
    
    @Test
    public void testDetectDataType_NCloudSpecificCases() {
        // Test cases from actual NCloud CSV data
        assertEquals("Integer", NCloudApiTestPage.detectDataType("1"));
        assertEquals("Integer", NCloudApiTestPage.detectDataType("15"));
        assertEquals("Integer", NCloudApiTestPage.detectDataType("2923"));
        assertEquals("Integer", NCloudApiTestPage.detectDataType("15893"));
        assertEquals("Integer", NCloudApiTestPage.detectDataType("47390"));
        assertEquals("Integer", NCloudApiTestPage.detectDataType("80"));
        
        assertEquals("String", NCloudApiTestPage.detectDataType("Notice"));
        assertEquals("String", NCloudApiTestPage.detectDataType("traffic"));
        assertEquals("String", NCloudApiTestPage.detectDataType("close;snat"));
        assertEquals("String", NCloudApiTestPage.detectDataType("lan"));
        assertEquals("String", NCloudApiTestPage.detectDataType("wan"));
        assertEquals("String", NCloudApiTestPage.detectDataType("vd=WiFi-VDOM"));
    }
} 