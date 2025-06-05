/**
 * NCloud API Test JavaScript Module
 * Handles API calls, CSV parsing, and data type analysis
 */

// Global variables
let currentResponseData = null;
let currentHeaders = [];

// API Configuration
const NCLOUD_API_CONFIG = {
    endpoint: 'https://ncloud.tc.edu.tw/api/events/search',
    contentType: 'application/json',
    method: 'POST'
};

// Test cases based on README.md examples
const TEST_CASES = {
    case1: {
        name: "IPS Detection (srcip)",
        description: "Test case for IPS detection using source IP",
        data: {
            stime: "2025-01-07 17:03:00",
            etime: "2025-01-07 17:05:00",
            type: 1,
            srcip: "120.109.250.123",
            group_id: 0
        }
    },
    case2: {
        name: "IPS Attack Detection (devip + srcip)",
        description: "Test case for IPS attack detection with device IP and source IP",
        data: {
            stime: "2025-01-14 10:01:00",
            etime: "2025-01-14 10:02:00",
            type: 1,
            devip: "163.17.40.32",
            srcip: "120.109.249.102",
            group_id: 0
        }
    },
    case3: {
        name: "VDOM Traffic (devip + dstip)",
        description: "Test case for VDOM traffic analysis with device IP and destination IP",
        data: {
            stime: "2025-01-14 10:01:00",
            etime: "2025-01-14 10:02:00",
            type: 1,
            devip: "163.17.38.95",
            dstip: "34.227.7.138",
            group_id: 0
        }
    }
};

// Initialize the application when DOM is loaded
document.addEventListener('DOMContentLoaded', function() {
    initializeForm();
    setupEventListeners();
    setDefaultTimes();
});

/**
 * Initialize form with default values
 */
function initializeForm() {
    console.log('Initializing NCloud API Test Tool');
}

/**
 * Set default time values (current time and 2 minutes later)
 */
function setDefaultTimes() {
    const now = new Date();
    const later = new Date(now.getTime() + 2 * 60000); // 2 minutes later
    
    document.getElementById('stime').value = formatDateTimeLocal(now);
    document.getElementById('etime').value = formatDateTimeLocal(later);
}

/**
 * Format date for datetime-local input
 */
function formatDateTimeLocal(date) {
    const year = date.getFullYear();
    const month = String(date.getMonth() + 1).padStart(2, '0');
    const day = String(date.getDate()).padStart(2, '0');
    const hours = String(date.getHours()).padStart(2, '0');
    const minutes = String(date.getMinutes()).padStart(2, '0');
    
    return `${year}-${month}-${day}T${hours}:${minutes}`;
}

/**
 * Convert datetime-local format to API format
 */
function formatDateTimeForAPI(dateTimeLocal) {
    return dateTimeLocal.replace('T', ' ') + ':00';
}

/**
 * Setup event listeners
 */
function setupEventListeners() {
    document.getElementById('apiForm').addEventListener('submit', handleFormSubmit);
}

/**
 * Handle form submission
 */
async function handleFormSubmit(event) {
    event.preventDefault();
    
    const formData = new FormData(event.target);
    const apiData = buildApiRequest(formData);
    
    await callNCloudAPI(apiData);
}

/**
 * Build API request object from form data
 */
function buildApiRequest(formData) {
    const apiRequest = {
        stime: formatDateTimeForAPI(formData.get('stime')),
        etime: formatDateTimeForAPI(formData.get('etime')),
        type: parseInt(formData.get('type')),
        group_id: parseInt(formData.get('group_id'))
    };
    
    // Add optional fields only if they have values
    const optionalFields = ['srcip', 'dstip', 'devip', 'event'];
    optionalFields.forEach(field => {
        const value = formData.get(field);
        if (value && value.trim()) {
            if (field === 'group_id') {
                apiRequest[field] = parseInt(value);
            } else {
                apiRequest[field] = value.trim();
            }
        }
    });
    
    return apiRequest;
}

/**
 * Call NCloud API
 */
async function callNCloudAPI(requestData) {
    const submitBtn = document.getElementById('submitBtn');
    const loadingSpinner = document.getElementById('loadingSpinner');
    const responseContainer = document.getElementById('responseContainer');
    
    try {
        // Show loading state
        submitBtn.disabled = true;
        loadingSpinner.style.display = 'inline-block';
        
        console.log('Calling NCloud API with data:', requestData);
        
        const response = await fetch(NCLOUD_API_CONFIG.endpoint, {
            method: NCLOUD_API_CONFIG.method,
            headers: {
                'Content-Type': NCLOUD_API_CONFIG.contentType,
            },
            body: JSON.stringify(requestData)
        });
        
        const responseText = await response.text();
        
        if (response.ok) {
            handleSuccessResponse(responseText, requestData);
        } else {
            handleErrorResponse(response.status, responseText);
        }
        
        // Show response container
        responseContainer.style.display = 'block';
        responseContainer.scrollIntoView({ behavior: 'smooth' });
        
    } catch (error) {
        console.error('API call failed:', error);
        handleErrorResponse(0, error.message);
        responseContainer.style.display = 'block';
    } finally {
        // Hide loading state
        submitBtn.disabled = false;
        loadingSpinner.style.display = 'none';
    }
}

/**
 * Handle successful API response
 */
function handleSuccessResponse(responseText, requestData) {
    const statusDiv = document.getElementById('responseStatus');
    const rawResponseDiv = document.getElementById('rawResponse');
    const parsedDataDiv = document.getElementById('parsedData');
    const columnInfoDiv = document.getElementById('columnInfo');
    
    // Show success status
    statusDiv.innerHTML = `
        <div class="success">
            <strong>Success!</strong> API call completed successfully.
            <br><strong>Request:</strong> ${JSON.stringify(requestData, null, 2)}
        </div>
    `;
    
    // Show raw response
    rawResponseDiv.textContent = responseText;
    
    // Parse and display CSV data
    try {
        const parsedData = parseCSVResponse(responseText);
        displayParsedData(parsedData, parsedDataDiv);
        displayColumnInfo(parsedData, columnInfoDiv);
        
        // Store for further analysis
        currentResponseData = parsedData;
        
    } catch (error) {
        console.error('Error parsing CSV:', error);
        parsedDataDiv.innerHTML = `
            <div class="error">
                <strong>Error parsing CSV data:</strong> ${error.message}
            </div>
        `;
    }
}

/**
 * Handle API error response
 */
function handleErrorResponse(status, responseText) {
    const statusDiv = document.getElementById('responseStatus');
    const rawResponseDiv = document.getElementById('rawResponse');
    const parsedDataDiv = document.getElementById('parsedData');
    const columnInfoDiv = document.getElementById('columnInfo');
    
    statusDiv.innerHTML = `
        <div class="error">
            <strong>Error ${status}:</strong> API call failed.
        </div>
    `;
    
    rawResponseDiv.textContent = responseText;
    parsedDataDiv.innerHTML = '';
    columnInfoDiv.innerHTML = '';
    
    // Try to parse error response if it's JSON
    try {
        const errorData = JSON.parse(responseText);
        if (errorData.msg) {
            statusDiv.innerHTML += `
                <div class="error">
                    <strong>Server Message:</strong> ${errorData.msg}
                </div>
            `;
        }
    } catch (e) {
        // Not JSON, ignore
    }
}

/**
 * Parse CSV response into structured data
 */
function parseCSVResponse(csvText) {
    const lines = csvText.split('\n').filter(line => line.trim());
    
    if (lines.length === 0) {
        throw new Error('Empty response');
    }
    
    // First line contains headers
    const headers = parseCSVLine(lines[0]);
    const data = [];
    
    // Parse data rows
    for (let i = 1; i < lines.length; i++) {
        const values = parseCSVLine(lines[i]);
        if (values.length === headers.length) {
            const row = {};
            headers.forEach((header, index) => {
                row[header] = values[index];
            });
            data.push(row);
        }
    }
    
    currentHeaders = headers;
    
    return {
        headers: headers,
        data: data,
        rowCount: data.length
    };
}

/**
 * Parse a single CSV line, handling quoted values
 */
function parseCSVLine(line) {
    const result = [];
    let current = '';
    let inQuotes = false;
    
    for (let i = 0; i < line.length; i++) {
        const char = line[i];
        
        if (char === '"') {
            inQuotes = !inQuotes;
        } else if (char === ',' && !inQuotes) {
            result.push(current.trim());
            current = '';
        } else {
            current += char;
        }
    }
    
    result.push(current.trim());
    return result;
}

/**
 * Display parsed CSV data in a table
 */
function displayParsedData(parsedData, container) {
    if (parsedData.data.length === 0) {
        container.innerHTML = '<p>No data rows found in response.</p>';
        return;
    }
    
    let html = `
        <p><strong>Found ${parsedData.rowCount} data row(s) with ${parsedData.headers.length} columns.</strong></p>
        <div class="data-type-legend">
            <h4>NCloud API Data Types:</h4>
            <span class="legend-item">
                <span class="data-type primary-type">String</span> - Text data (Primary type)
            </span>
            <span class="legend-item">
                <span class="data-type primary-type">Integer</span> - Whole numbers (-2,147,483,648 to 2,147,483,647)
            </span>
            <span class="legend-item">
                <span class="data-type primary-type">Number</span> - Decimal numbers and scientific notation
            </span>
            <span class="legend-item">
                <span class="data-type additional-type">Additional</span> - DateTime, IP Address, MAC Address, URL/Path, Empty
            </span>
        </div>
        <div style="overflow-x: auto;">
            <table class="data-table">
                <thead>
                    <tr>
    `;
    
    // Add headers
    parsedData.headers.forEach(header => {
        html += `<th>${escapeHtml(header)}</th>`;
    });
    
    html += `
                    </tr>
                </thead>
                <tbody>
    `;
    
    // Add data rows (limit to first 10 rows for display)
    const displayRows = parsedData.data.slice(0, 10);
    displayRows.forEach(row => {
        html += '<tr>';
        parsedData.headers.forEach(header => {
            const value = row[header] || '';
            const dataType = detectDataType(value);
            const isPrimaryType = ['String', 'Integer', 'Number'].includes(dataType);
            const typeClass = isPrimaryType ? 'primary-type' : 'additional-type';
            
            html += `
                <td>
                    <div class="cell-content">
                        ${escapeHtml(value)}
                    </div>
                    <div class="column-info">
                        Type: <span class="data-type ${typeClass}">${dataType}</span>
                    </div>
                </td>
            `;
        });
        html += '</tr>';
    });
    
    html += `
                </tbody>
            </table>
        </div>
    `;
    
    if (parsedData.data.length > 10) {
        html += `<p><em>Showing first 10 rows of ${parsedData.data.length} total rows.</em></p>`;
    }
    
    container.innerHTML = html;
}

/**
 * Display column information with data type analysis
 */
function displayColumnInfo(parsedData, container) {
    let html = `
        <h3>Column Data Type Analysis</h3>
        <table class="data-table">
            <thead>
                <tr>
                    <th>Column Name</th>
                    <th>Sample Values</th>
                    <th>Data Types Distribution</th>
                    <th>Null/Empty Count</th>
                    <th>Primary Type</th>
                </tr>
            </thead>
            <tbody>
    `;
    
    parsedData.headers.forEach(header => {
        const columnData = parsedData.data.map(row => row[header] || '');
        const analysis = analyzeColumn(columnData);
        
        // Determine primary type (most common among NCloud API types)
        const primaryTypes = ['String', 'Integer', 'Number'];
        let dominantPrimaryType = 'String'; // default
        let maxCount = 0;
        
        Object.entries(analysis.types).forEach(([type, count]) => {
            if (primaryTypes.includes(type) && count > maxCount) {
                dominantPrimaryType = type;
                maxCount = count;
            }
        });
        
        // If no primary types found, use the most common type
        if (maxCount === 0) {
            const mostCommonType = Object.entries(analysis.types)
                .reduce((a, b) => a[1] > b[1] ? a : b)?.[0] || 'String';
            dominantPrimaryType = primaryTypes.includes(mostCommonType) ? mostCommonType : 'String';
        }
        
        html += `
            <tr>
                <td><strong>${escapeHtml(header)}</strong></td>
                <td class="sample-values">
                    ${analysis.samples.map(s => `<code>${escapeHtml(s)}</code>`).join('<br>')}
                </td>
                <td>
                    ${Object.entries(analysis.types)
                        .sort(([,a], [,b]) => b - a)
                        .map(([type, count]) => {
                            const isPrimaryType = primaryTypes.includes(type);
                            const typeClass = isPrimaryType ? 'primary-type' : 'additional-type';
                            const percentage = ((count / columnData.length) * 100).toFixed(1);
                            return `<div class="type-distribution">
                                <span class="data-type ${typeClass}">${type}</span>: 
                                <span class="count">${count} (${percentage}%)</span>
                            </div>`;
                        }).join('')}
                </td>
                <td>
                    <span class="null-count">${analysis.nullCount} / ${columnData.length}</span>
                    <div class="null-percentage">(${((analysis.nullCount / columnData.length) * 100).toFixed(1)}%)</div>
                </td>
                <td>
                    <span class="data-type primary-type dominant">${dominantPrimaryType}</span>
                </td>
            </tr>
        `;
    });
    
    html += `
            </tbody>
        </table>
        <div class="analysis-summary">
            <h4>Analysis Summary:</h4>
            <p>This analysis shows data type distribution according to NCloud API specification.</p>
            <p><strong>Primary Types:</strong> String, Integer, Number are the main data types supported by NCloud API.</p>
            <p><strong>Additional Types:</strong> DateTime, IP Address, MAC Address, URL/Path, and Empty are identified for better data understanding.</p>
        </div>
    `;
    
    container.innerHTML = html;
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
 * Escape HTML characters
 */
function escapeHtml(text) {
    const div = document.createElement('div');
    div.textContent = text;
    return div.innerHTML;
}

/**
 * Load test case 1 data into form
 */
function loadTestCase1() {
    loadTestCase(TEST_CASES.case1);
}

/**
 * Load test case 2 data into form
 */
function loadTestCase2() {
    loadTestCase(TEST_CASES.case2);
}

/**
 * Load test case 3 data into form
 */
function loadTestCase3() {
    loadTestCase(TEST_CASES.case3);
}

/**
 * Load test case data into form
 */
function loadTestCase(testCase) {
    console.log(`Loading test case: ${testCase.name}`);
    
    // Convert API datetime format to datetime-local format
    const stimeLocal = testCase.data.stime.replace(' ', 'T');
    const etimeLocal = testCase.data.etime.replace(' ', 'T');
    
    document.getElementById('stime').value = stimeLocal;
    document.getElementById('etime').value = etimeLocal;
    document.getElementById('type').value = testCase.data.type.toString();
    document.getElementById('group_id').value = testCase.data.group_id.toString();
    
    // Clear optional fields first
    document.getElementById('srcip').value = '';
    document.getElementById('dstip').value = '';
    document.getElementById('devip').value = '';
    document.getElementById('event').value = '';
    
    // Set fields that exist in test case
    if (testCase.data.srcip) {
        document.getElementById('srcip').value = testCase.data.srcip;
    }
    if (testCase.data.dstip) {
        document.getElementById('dstip').value = testCase.data.dstip;
    }
    if (testCase.data.devip) {
        document.getElementById('devip').value = testCase.data.devip;
    }
    if (testCase.data.event) {
        document.getElementById('event').value = testCase.data.event;
    }
    
    // Show success message
    const responseStatus = document.getElementById('responseStatus');
    if (responseStatus) {
        responseStatus.innerHTML = `
            <div class="success">
                <strong>Test Case Loaded:</strong> ${testCase.name}
                <br><strong>Description:</strong> ${testCase.description}
            </div>
        `;
    }
} 