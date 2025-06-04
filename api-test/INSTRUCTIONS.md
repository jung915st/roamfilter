# Quick Start Instructions

## 🚀 Getting Started

### 1. Start the Server
```bash
cd api-test
python3 server.py
```

### 2. Open in Browser
Navigate to: http://localhost:8080/index.html

### 3. Test the API

#### Option A: Use Pre-configured Test Cases
Click one of these buttons to load example data:
- **Test Case 1**: IPS Detection (srcip)
- **Test Case 2**: IPS Attack Detection (devip + srcip)  
- **Test Case 3**: VDOM Traffic (devip + dstip)

#### Option B: Manual Configuration
Fill in the form fields:
- Start Time / End Time (required)
- Type: 1 (default) or 0
- Group ID: 0 (default)
- Source IP, Destination IP, Device IP (optional)
- Event filter (optional)

### 4. Submit Request
Click "Test API Call" to send the request.

### 5. View Results
The tool will show:
- **Success/Error status**
- **Raw CSV response**
- **Parsed data table** with data types
- **Column analysis** with type distribution

### 6. Run Unit Tests
Click "Run Unit Tests" to verify the functionality.

## 📝 API Examples from README.md

### Example 1: Basic IPS Detection
```json
{
  "stime": "2025-01-07 17:03:00",
  "etime": "2025-01-07 17:05:00", 
  "type": 1,
  "srcip": "120.109.250.123",
  "group_id": 0
}
```

### Example 2: IPS with Device Filter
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

### Example 3: VDOM Traffic Analysis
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

## 🛠 Features

✅ **Interactive Web UI**: Easy form-based API testing  
✅ **CSV Response Parsing**: Automatic parsing and table display  
✅ **Data Type Detection**: Integer, Double, DateTime, IP, MAC, URL, String  
✅ **Column Analysis**: Sample values and type distribution  
✅ **Pre-configured Tests**: Based on README.md examples  
✅ **Unit Testing**: Verify parsing and detection functionality  
✅ **CORS Support**: Local server handles cross-origin requests  

## 🔧 Troubleshooting

### CORS Issues
If you get CORS errors:
1. Use the provided server: `python3 server.py`
2. Don't open HTML files directly in browser
3. Use localhost URL: http://localhost:8080

### Port Already in Use
```bash
python3 server.py 8081  # Use different port
```

### API Errors
Check the raw response section for error details from the NCloud API.

## 📊 Data Types Detected

| Type | Example | Pattern |
|------|---------|---------|
| Integer | `123`, `-456` | `^-?\d+$` |
| Double | `123.45` | `^-?\d*\.\d+$` |
| DateTime | `2025-01-07 17:03:10` | `YYYY-MM-DD HH:MM:SS` |
| IP Address | `120.109.250.123` | IPv4 format |
| MAC Address | `00:08:22:86:F6:FB` | MAC format |
| URL/Path | `/detail/getOfferListNew` | Paths and URLs |
| String | `FortiGate3700D-VDOM` | All other text |
| Empty | `""`, `"   "` | Empty or whitespace | 