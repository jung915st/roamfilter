/**
 * Unit Tests for NCloud API Test Tool
 * Tests CSV parsing and data type detection functions
 */

// Import functions for Node.js environment
if (typeof window === 'undefined') {
    // Include the required functions from ncloud-api-test.js
    eval(`
        ${require('fs').readFileSync('./ncloud-api-test.js', 'utf8')}
    `);
}

// Mock test data based on README.md examples
const MOCK_CSV_RESPONSE = `time,device,hit_count,event_type,event,severity,protocol,src_ip,src_loc,src_port,dst_ip,dst_loc,dst_port,action,session,packet,byte,src_nat_ip,dst_nat_ip,src_nat_port,dst_nat_port,src_intf,dst_intf,policy_id,session_id,auth_user,src_mac,dst_mac,status,src_host,dst_host,path,argument,src_user,dst_user,application,ap_ssid,ap_station,mail_from,mail_to,agent,category,vlan,response_time,src_as,dst_as,mpls_label,log_time,counter1,counter2,counter3,url,device_name,http_method,rule_id,src_zone,dst_zone,response_code,rssi,risk,ext1,ext2,ext3,ext4,ext5,ext6,ext7,ext8,ext9,ext10,ext11,ext12,ext13,ext14,ext15,ext16,ext17,ext18,ext19,ext20,src_segment_id,dst_segment_id,reputation_category,reputation_score
"2025-01-07 17:03:10","FortiGate3700D-VDOM","1","traffic","","Notice","TCP","10.255.145.230","  ","47390","163.17.40.1","TW","53","1","1","6/5","367/1009","120.109.250.123","","47390","0","Eduroam","WAN-WiFi","15","2919869832","","00:08:22:86:F6:FB","","close;snat","android-fd5a646e86ef4964","","","","","","DNS:DNS","","","","","Android","forward ; Network.Service","0","0","0","0","0","2025-01-07 17:03:10","2","0","0","","VDOM-FGT3700D","","","lan","wan","","","elevated","vd=WiFi-VDOM","level=notice","","","applist=default","eventtime=1736240589651456089","policyname=Eduroam-Private-NAT2","","","","","policytype=policy","","","","","appid=16195","appact=detected","","srchwvendor=InPro Comm srcswversion=7.0 ","2923","1","","0"`;

// Test Suite Object
const TestSuite = {
    results: [],
    passed: 0,
    failed: 0,

    // Test assertion function
    assert: function(condition, message) {
        if (condition) {
            this.passed++;
            this.results.push({ status: 'PASS', message: message });
            console.log(`✅ PASS: ${message}`);
        } else {
            this.failed++;
            this.results.push({ status: 'FAIL', message: message });
            console.log(`❌ FAIL: ${message}`);
        }
    },

    // Test assertEquals function
    assertEquals: function(actual, expected, message) {
        const condition = actual === expected;
        this.assert(condition, `${message} (Expected: ${expected}, Actual: ${actual})`);
    },

    // Test assertTrue function
    assertTrue: function(condition, message) {
        this.assert(condition, message);
    },

    // Test assertArrayEquals function
    assertArrayEquals: function(actual, expected, message) {
        const condition = JSON.stringify(actual) === JSON.stringify(expected);
        this.assert(condition, `${message} (Expected: ${JSON.stringify(expected)}, Actual: ${JSON.stringify(actual)})`);
    },

    // Run all tests
    runTests: function() {
        console.log('🚀 Starting NCloud API Test Suite...\n');
        
        this.testDataTypeDetection();
        this.testCSVParsing();
        this.testFormDataBuilding();
        this.testColumnAnalysis();
        
        console.log('\n📊 Test Results:');
        console.log(`Total Tests: ${this.passed + this.failed}`);
        console.log(`Passed: ${this.passed}`);
        console.log(`Failed: ${this.failed}`);
        console.log(`Success Rate: ${((this.passed / (this.passed + this.failed)) * 100).toFixed(1)}%`);
        
        return this.results;
    },

    // Test data type detection
    testDataTypeDetection: function() {
        console.log('\n🔍 Testing Data Type Detection...');
        
        // Test Integer detection
        this.assertEquals(detectDataType('123'), 'Integer', 'Should detect positive integer');
        this.assertEquals(detectDataType('-456'), 'Integer', 'Should detect negative integer');
        this.assertEquals(detectDataType('0'), 'Integer', 'Should detect zero');
        this.assertEquals(detectDataType('2147483647'), 'Integer', 'Should detect max 32-bit integer');
        this.assertEquals(detectDataType('-2147483648'), 'Integer', 'Should detect min 32-bit integer');
        
        // Test Number detection (NCloud API spec: includes decimals)
        this.assertEquals(detectDataType('123.45'), 'Number', 'Should detect positive number');
        this.assertEquals(detectDataType('-67.89'), 'Number', 'Should detect negative number');
        this.assertEquals(detectDataType('0.0'), 'Number', 'Should detect zero number');
        this.assertEquals(detectDataType('3.14159'), 'Number', 'Should detect decimal number');
        this.assertEquals(detectDataType('1.23e10'), 'Number', 'Should detect scientific notation');
        this.assertEquals(detectDataType('-2.5E-3'), 'Number', 'Should detect negative scientific notation');
        
        // Test large numbers (should be treated as strings)
        this.assertEquals(detectDataType('9223372036854775808'), 'String', 'Should treat very large numbers as strings');
        this.assertEquals(detectDataType('-9223372036854775809'), 'String', 'Should treat very large negative numbers as strings');
        
        // Test DateTime detection
        this.assertEquals(detectDataType('2025-01-07 17:03:10'), 'DateTime', 'Should detect datetime format');
        this.assertEquals(detectDataType('2025-01-14 10:01:45'), 'DateTime', 'Should detect another datetime format');
        
        // Test IP Address detection
        this.assertEquals(detectDataType('120.109.250.123'), 'IP Address', 'Should detect IP address');
        this.assertEquals(detectDataType('10.255.145.230'), 'IP Address', 'Should detect private IP');
        this.assertEquals(detectDataType('163.17.40.1'), 'IP Address', 'Should detect another IP address');
        this.assertEquals(detectDataType('34.227.7.138'), 'IP Address', 'Should detect public IP address');
        
        // Test invalid IP (should be string)
        this.assertEquals(detectDataType('999.999.999.999'), 'String', 'Should treat invalid IP as string');
        this.assertEquals(detectDataType('192.168.1'), 'String', 'Should treat incomplete IP as string');
        
        // Test MAC Address detection
        this.assertEquals(detectDataType('00:08:22:86:F6:FB'), 'MAC Address', 'Should detect MAC address');
        this.assertEquals(detectDataType('3A:CE:5A:8A:67:82'), 'MAC Address', 'Should detect another MAC address');
        this.assertEquals(detectDataType('C8:21:58:EC:5B:CB'), 'MAC Address', 'Should detect mixed case MAC address');
        
        // Test URL/Path detection
        this.assertEquals(detectDataType('/detail/getOfferListNew'), 'URL/Path', 'Should detect path');
        this.assertEquals(detectDataType('/nocache/LiveInfo.txt'), 'URL/Path', 'Should detect another path');
        this.assertEquals(detectDataType('https://example.com'), 'URL/Path', 'Should detect URL');
        this.assertEquals(detectDataType('http://imgcdn.ptvcdn.net'), 'URL/Path', 'Should detect HTTP URL');
        
        // Test String detection (NCloud API primary type)
        this.assertEquals(detectDataType('FortiGate3700D-VDOM'), 'String', 'Should detect string');
        this.assertEquals(detectDataType('TCP'), 'String', 'Should detect protocol string');
        this.assertEquals(detectDataType('app-ctrl'), 'String', 'Should detect event type string');
        this.assertEquals(detectDataType('Information'), 'String', 'Should detect severity string');
        this.assertEquals(detectDataType('US'), 'String', 'Should detect country code string');
        this.assertEquals(detectDataType('  TW  '), 'String', 'Should detect location string with spaces');
        
        // Test Empty detection
        this.assertEquals(detectDataType(''), 'Empty', 'Should detect empty string');
        this.assertEquals(detectDataType('   '), 'Empty', 'Should detect whitespace as empty');
        this.assertEquals(detectDataType('  '), 'Empty', 'Should detect spaces as empty');
        
        // Test edge cases
        this.assertEquals(detectDataType('1736820105748331328'), 'String', 'Should detect eventtime as string (too large for integer)');
        this.assertEquals(detectDataType('2923'), 'Integer', 'Should detect port numbers as integer');
        this.assertEquals(detectDataType('15893'), 'Integer', 'Should detect app ID as integer');
    },

    // Test CSV parsing
    testCSVParsing: function() {
        console.log('\n📋 Testing CSV Parsing...');
        
        try {
            const parsed = parseCSVResponse(MOCK_CSV_RESPONSE);
            
            this.assertTrue(parsed.headers.length > 0, 'Should parse headers');
            this.assertTrue(parsed.data.length > 0, 'Should parse data rows');
            this.assertEquals(parsed.rowCount, 1, 'Should count rows correctly');
            
            // Test specific header parsing
            const expectedHeaders = ['time', 'device', 'hit_count', 'event_type', 'event'];
            for (let i = 0; i < expectedHeaders.length; i++) {
                this.assertEquals(parsed.headers[i], expectedHeaders[i], `Header ${i} should match`);
            }
            
            // Test data row parsing
            const firstRow = parsed.data[0];
            this.assertEquals(firstRow.time, '2025-01-07 17:03:10', 'Should parse time field');
            this.assertEquals(firstRow.device, 'FortiGate3700D-VDOM', 'Should parse device field');
            this.assertEquals(firstRow.hit_count, '1', 'Should parse hit_count field');
            
        } catch (error) {
            this.assert(false, `CSV parsing failed: ${error.message}`);
        }
    },

    // Test form data building
    testFormDataBuilding: function() {
        console.log('\n📝 Testing Form Data Building...');
        
        // Mock FormData
        const mockFormData = new Map();
        mockFormData.set('stime', '2025-01-07T17:03');
        mockFormData.set('etime', '2025-01-07T17:05');
        mockFormData.set('type', '1');
        mockFormData.set('group_id', '0');
        mockFormData.set('srcip', '120.109.250.123');
        mockFormData.set('dstip', '');
        mockFormData.set('devip', '');
        mockFormData.set('event', '');
        
        // Mock FormData.get method
        mockFormData.get = function(key) {
            return this.has(key) ? Map.prototype.get.call(this, key) : null;
        };
        
        try {
            const apiRequest = buildApiRequest(mockFormData);
            
            this.assertEquals(apiRequest.stime, '2025-01-07 17:03:00', 'Should format start time');
            this.assertEquals(apiRequest.etime, '2025-01-07 17:05:00', 'Should format end time');
            this.assertEquals(apiRequest.type, 1, 'Should convert type to integer');
            this.assertEquals(apiRequest.group_id, 0, 'Should convert group_id to integer');
            this.assertEquals(apiRequest.srcip, '120.109.250.123', 'Should include srcip');
            this.assertTrue(!apiRequest.hasOwnProperty('dstip'), 'Should not include empty dstip');
            this.assertTrue(!apiRequest.hasOwnProperty('devip'), 'Should not include empty devip');
            this.assertTrue(!apiRequest.hasOwnProperty('event'), 'Should not include empty event');
            
        } catch (error) {
            this.assert(false, `Form data building failed: ${error.message}`);
        }
    },

    // Test column analysis
    testColumnAnalysis: function() {
        console.log('\n📊 Testing Column Analysis...');
        
        const testData = ['123', '456', '', '789', '123'];
        const analysis = analyzeColumn(testData);
        
        this.assertEquals(analysis.nullCount, 1, 'Should count null values');
        this.assertEquals(analysis.types.Integer, 4, 'Should count integer types');
        this.assertTrue(analysis.samples.includes('123'), 'Should include sample values');
        this.assertTrue(analysis.samples.length <= 3, 'Should limit sample count');
    }
};

// Test runner function
function runUnitTests() {
    return TestSuite.runTests();
}

// Auto-run tests if not in browser environment
if (typeof window === 'undefined') {
    runUnitTests();
}

// Export for browser use
if (typeof window !== 'undefined') {
    window.runUnitTests = runUnitTests;
    window.TestSuite = TestSuite;
} 