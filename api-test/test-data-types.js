/**
 * Node.js Unit Tests for NCloud API Data Type Detection
 * Tests data type detection functions according to NCloud API specification
 */

/**
 * Detect data type of a value according to NCloud API specification
 * NCloud API supports: String, Integer, Number
 * Additional types for better analysis: DateTime, IP Address, MAC Address, URL/Path, Empty
 */
function detectDataType(value) {
    if (!value || value.trim() === '') {
        return 'Empty';
    }
    
    const trimmed = value.trim();
    
    // Check for integer (whole numbers)
    if (/^-?\d+$/.test(trimmed)) {
        // Additional validation to ensure it's within reasonable integer range
        const num = parseInt(trimmed, 10);
        if (num >= -2147483648 && num <= 2147483647) {
            return 'Integer';
        } else {
            // Very large numbers are treated as strings
            return 'String';
        }
    }
    
    // Check for number (includes decimals) - this covers float/double
    if (/^-?\d*\.\d+$/.test(trimmed) || /^-?\d+\.\d*$/.test(trimmed)) {
        return 'Number';
    }
    
    // Check for scientific notation numbers
    if (/^-?\d+(\.\d+)?[eE][+-]?\d+$/.test(trimmed)) {
        return 'Number';
    }
    
    // Check for datetime (useful for log analysis)
    if (/^\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}$/.test(trimmed)) {
        return 'DateTime';
    }
    
    // Check for IP address (common in network logs)
    if (/^\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3}$/.test(trimmed)) {
        const parts = trimmed.split('.');
        if (parts.every(part => parseInt(part, 10) >= 0 && parseInt(part, 10) <= 255)) {
            return 'IP Address';
        }
    }
    
    // Check for MAC address (common in network logs)
    if (/^[0-9A-Fa-f]{2}:[0-9A-Fa-f]{2}:[0-9A-Fa-f]{2}:[0-9A-Fa-f]{2}:[0-9A-Fa-f]{2}:[0-9A-Fa-f]{2}$/.test(trimmed)) {
        return 'MAC Address';
    }
    
    // Check for URL/Path (common in web logs)
    if (/^https?:\/\//.test(trimmed) || /^\/[^\/]/.test(trimmed)) {
        return 'URL/Path';
    }
    
    // Default to string for everything else
    return 'String';
}

/**
 * Analyze a column's data types and characteristics
 */
function analyzeColumn(values) {
    const types = {};
    const samples = [];
    let nullCount = 0;
    
    values.forEach(value => {
        if (!value || value.trim() === '') {
            nullCount++;
            return;
        }
        
        const type = detectDataType(value);
        types[type] = (types[type] || 0) + 1;
        
        // Collect sample values (first 3 unique non-empty values)
        if (samples.length < 3 && !samples.includes(value)) {
            samples.push(value);
        }
    });
    
    return {
        types: types,
        samples: samples,
        nullCount: nullCount
    };
}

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

    // Run all tests
    runTests: function() {
        console.log('🚀 Starting NCloud API Data Type Detection Tests...\n');
        
        this.testDataTypeDetection();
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
        console.log('\n🔍 Testing NCloud API Data Type Detection...');
        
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
        
        // Test edge cases from real NCloud CSV data
        this.assertEquals(detectDataType('1736820105748331328'), 'String', 'Should detect eventtime as string (too large for integer)');
        this.assertEquals(detectDataType('2923'), 'Integer', 'Should detect port numbers as integer');
        this.assertEquals(detectDataType('15893'), 'Integer', 'Should detect app ID as integer');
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
        
        // Test mixed data types
        const mixedData = ['100', '25.5', 'FortiGate', '2025-01-01 12:00:00', '192.168.1.1', ''];
        const mixedAnalysis = analyzeColumn(mixedData);
        
        this.assertEquals(mixedAnalysis.types.Integer, 1, 'Should detect 1 integer');
        this.assertEquals(mixedAnalysis.types.Number, 1, 'Should detect 1 number');
        this.assertEquals(mixedAnalysis.types.String, 1, 'Should detect 1 string');
        this.assertEquals(mixedAnalysis.types.DateTime, 1, 'Should detect 1 datetime');
        this.assertEquals(mixedAnalysis.types['IP Address'], 1, 'Should detect 1 IP address');
        this.assertEquals(mixedAnalysis.nullCount, 1, 'Should count 1 empty value');
    }
};

// Run tests
function runDataTypeTests() {
    return TestSuite.runTests();
}

// Auto-run tests
runDataTypeTests();

// Export for potential module use
if (typeof module !== 'undefined' && module.exports) {
    module.exports = { detectDataType, analyzeColumn, runDataTypeTests };
} 