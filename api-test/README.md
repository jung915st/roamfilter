# NCloud API Test Tool

A JavaScript-based unit testing tool for testing the NCloud API endpoints, parsing CSV responses, and analyzing data types.

## Features

- **Interactive Web Interface**: Easy-to-use HTML form for configuring API requests
- **CSV Response Parsing**: Automatically parse and display CSV responses from NCloud API
- **Data Type Detection**: Intelligent detection of data types (String, Integer, Double, DateTime, IP Address, MAC Address, URL/Path)
- **Column Analysis**: Detailed analysis of each CSV column with sample values and type distribution
- **Pre-configured Test Cases**: Three test cases based on the README.md examples
- **Real-time Response Display**: Show both raw and parsed responses

## Project Structure

```
api-test/
├── index.html              # Main HTML interface
├── ncloud-api-test.js      # JavaScript API client and CSV parser
└── README.md              # This file
```

## Usage

### 1. Open the Application

Open `index.html` in a web browser. The application will initialize with default time values (current time to 2 minutes later).

### 2. Configure API Request

Fill in the form fields:

- **Start Time / End Time**: Date and time range for the search
- **Type**: Request type (1 for default, 0 for alternative)
- **Group ID**: Group identifier (usually 0)
- **Source IP**: Source IP address to filter (optional)
- **Destination IP**: Destination IP address to filter (optional)
- **Device IP**: Device IP address to filter (optional)
- **Event**: Event filter keyword (optional)

### 3. Use Pre-configured Test Cases

Click one of the test case buttons to load example configurations:

- **Test Case 1**: IPS Detection using source IP
  - Based on line 20-24 of README.md
  - Tests basic srcip filtering

- **Test Case 2**: IPS Attack Detection
  - Based on line 45-49 of README.md  
  - Tests devip + srcip combination for attack detection

- **Test Case 3**: VDOM Traffic Analysis
  - Based on line 58-62 of README.md
  - Tests devip + dstip combination for traffic analysis

### 4. Submit Request

Click "Test API Call" to send the request to the NCloud API. The application will:

1. Show loading spinner during the request
2. Display the raw CSV response
3. Parse and format the CSV data into a readable table
4. Analyze each column's data types and characteristics

## API Response Analysis

The tool provides detailed analysis of API responses:

### Parsed Data Table
- Shows up to 10 rows of data in a formatted table
- Each cell displays the value and its detected data type
- Handles CSV parsing with quoted values

### Column Information Table
- **Column Name**: Name of each CSV column
- **Sample Values**: First 3 unique non-empty values from the column
- **Data Types**: Count of each data type found in the column
- **Null/Empty Count**: Number of empty or null values

### Data Type Detection

The tool can detect the following data types:

- **Integer**: Whole numbers (e.g., `123`, `-456`)
- **Double**: Decimal numbers (e.g., `123.45`, `-67.89`)
- **DateTime**: ISO datetime format (e.g., `2025-01-07 17:03:10`)
- **IP Address**: IPv4 addresses (e.g., `120.109.250.123`)
- **MAC Address**: MAC addresses (e.g., `00:08:22:86:F6:FB`)
- **URL/Path**: URLs or file paths (e.g., `/detail/getOfferListNew`)
- **String**: All other text values
- **Empty**: Empty or null values

## Example API Requests

Based on the README.md examples, the tool can test these scenarios:

### 1. Basic IPS Detection
```json
{
  "stime": "2025-01-07 17:03:00",
  "etime": "2025-01-07 17:05:00",
  "type": 1,
  "srcip": "120.109.250.123",
  "group_id": 0
}
```

### 2. IPS Attack Detection with Device Filter
```json
{
  "stime": "2025-01-14 10:01:00",
  "etime": "2025-01-14 10:02:00",
  "type": 1,
  "devip": "163.17.40.32",
  "srcip": "120.109.249.102",
  "group_id": 0
}
```

### 3. VDOM Traffic Analysis
```json
{
  "stime": "2025-01-14 10:01:00",
  "etime": "2025-01-14 10:02:00",
  "type": 1,
  "devip": "163.17.38.95",
  "dstip": "34.227.7.138",
  "group_id": 0
}
```

## Error Handling

The tool handles various error scenarios:

- **Network errors**: Connection issues with the API
- **API errors**: Server-side errors with status codes
- **Parsing errors**: Issues with CSV format parsing
- **Empty responses**: No data returned from API

Error messages are displayed in red boxes with details about the issue.

## Browser Compatibility

The tool uses modern JavaScript features:
- Fetch API for HTTP requests
- Arrow functions
- Template literals
- Async/await

Supported browsers:
- Chrome 60+
- Firefox 55+
- Safari 12+
- Edge 79+

## CORS Considerations

When testing locally, you may encounter CORS (Cross-Origin Resource Sharing) issues when calling the NCloud API. To resolve this:

1. **Use a local server**: Serve the files through a local HTTP server instead of opening directly in browser
2. **Browser extensions**: Use CORS-disabling browser extensions for testing
3. **Proxy server**: Set up a proxy server to handle CORS headers

## Security Note

This is a testing tool and should not be used in production environments. API credentials and sensitive data should be handled securely in production applications. 