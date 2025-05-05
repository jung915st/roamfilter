package com.mycom.utils;

import com.mycom.model.NetflowData;
import com.mycom.process.CsvModel;
import com.mycom.process.wlanUserData;
import java.io.Serializable;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Singleton class for caching data to improve performance and reduce API calls.
 * This class caches NetflowData, CsvModel data, and wlanUserData with timestamps
 * to allow for time-based expiration.
 */
public class DataCache implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final Logger logger = LoggerFactory.getLogger(DataCache.class);
    
    // Singleton instance
    private static volatile DataCache instance;
    
    // Cache expiration time in minutes
    private static final int DEFAULT_CACHE_TTL_MINUTES = 15;
    
    // Data caches with timestamps
    private final ConcurrentHashMap<String, CacheEntry<List<NetflowData>>> netflowDataCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, CacheEntry<List<CsvModel>>> csvDataCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, CacheEntry<List<wlanUserData>>> wlanDataCache = new ConcurrentHashMap<>();
    
    // Cache keys
    private static final String DEFAULT_CACHE_KEY = "default";
    
    /**
     * Generic cache entry with data and timestamp
     * @param <T> Type of data to cache
     */
    private static class CacheEntry<T> implements Serializable {
        private final T data;
        private final Instant timestamp;
        
        public CacheEntry(T data) {
            this.data = data;
            this.timestamp = Instant.now();
        }
        
        public T getData() {
            return data;
        }
        
        public Instant getTimestamp() {
            return timestamp;
        }
        
        public boolean isExpired(int ttlMinutes) {
            return Duration.between(timestamp, Instant.now()).toMinutes() > ttlMinutes;
        }
    }
    
    /**
     * Private constructor for singleton pattern
     */
    private DataCache() {
        logger.info("DataCache initialized");
    }
    
    /**
     * Get the singleton instance
     * @return DataCache instance
     */
    public static synchronized DataCache getInstance() {
        if (instance == null) {
            instance = new DataCache();
        }
        return instance;
    }
    
    /**
     * Set Netflow data in the cache
     * @param data List of NetflowData to cache
     */
    public void setNetflowData(List<NetflowData> data) {
        if (data == null) {
            logger.warn("Attempted to cache null Netflow data");
            return;
        }
        netflowDataCache.put(DEFAULT_CACHE_KEY, new CacheEntry<>(data));
        logger.info("Cached {} Netflow data records", data.size());
    }
    
    /**
     * Get Netflow data from the cache if valid
     * @return List of NetflowData or null if expired/not found
     */
    public List<NetflowData> getNetflowData() {
        return getNetflowData(DEFAULT_CACHE_TTL_MINUTES);
    }
    
    /**
     * Get Netflow data from the cache with custom TTL
     * @param ttlMinutes Time-to-live in minutes
     * @return List of NetflowData or null if expired/not found
     */
    public List<NetflowData> getNetflowData(int ttlMinutes) {
        CacheEntry<List<NetflowData>> entry = netflowDataCache.get(DEFAULT_CACHE_KEY);
        if (entry == null) {
            logger.debug("Netflow data cache miss");
            return null;
        }
        
        if (entry.isExpired(ttlMinutes)) {
            logger.debug("Netflow data cache expired (TTL: {} minutes)", ttlMinutes);
            netflowDataCache.remove(DEFAULT_CACHE_KEY);
            return null;
        }
        
        logger.debug("Netflow data cache hit ({} records)", entry.getData().size());
        return entry.getData();
    }
    
    /**
     * Set CSV data in the cache
     * @param data List of CsvModel to cache
     */
    public void setCsvData(List<CsvModel> data) {
        if (data == null) {
            logger.warn("Attempted to cache null CSV data");
            return;
        }
        csvDataCache.put(DEFAULT_CACHE_KEY, new CacheEntry<>(data));
        logger.info("Cached {} CSV data records", data.size());
    }
    
    /**
     * Get CSV data from the cache if valid
     * @return List of CsvModel or null if expired/not found
     */
    public List<CsvModel> getCsvData() {
        return getCsvData(DEFAULT_CACHE_TTL_MINUTES);
    }
    
    /**
     * Get CSV data from the cache with custom TTL
     * @param ttlMinutes Time-to-live in minutes
     * @return List of CsvModel or null if expired/not found
     */
    public List<CsvModel> getCsvData(int ttlMinutes) {
        CacheEntry<List<CsvModel>> entry = csvDataCache.get(DEFAULT_CACHE_KEY);
        if (entry == null) {
            logger.debug("CSV data cache miss");
            return null;
        }
        
        if (entry.isExpired(ttlMinutes)) {
            logger.debug("CSV data cache expired (TTL: {} minutes)", ttlMinutes);
            csvDataCache.remove(DEFAULT_CACHE_KEY);
            return null;
        }
        
        logger.debug("CSV data cache hit ({} records)", entry.getData().size());
        return entry.getData();
    }
    
    /**
     * Set WLAN user data in the cache
     * @param data List of wlanUserData to cache
     */
    public void setWlanData(List<wlanUserData> data) {
        if (data == null) {
            logger.warn("Attempted to cache null WLAN user data");
            return;
        }
        wlanDataCache.put(DEFAULT_CACHE_KEY, new CacheEntry<>(data));
        logger.info("Cached {} WLAN user data records", data.size());
    }
    
    /**
     * Get WLAN user data from the cache if valid
     * @return List of wlanUserData or null if expired/not found
     */
    public List<wlanUserData> getWlanData() {
        return getWlanData(DEFAULT_CACHE_TTL_MINUTES);
    }
    
    /**
     * Get WLAN user data from the cache with custom TTL
     * @param ttlMinutes Time-to-live in minutes
     * @return List of wlanUserData or null if expired/not found
     */
    public List<wlanUserData> getWlanData(int ttlMinutes) {
        CacheEntry<List<wlanUserData>> entry = wlanDataCache.get(DEFAULT_CACHE_KEY);
        if (entry == null) {
            logger.debug("WLAN user data cache miss");
            return null;
        }
        
        if (entry.isExpired(ttlMinutes)) {
            logger.debug("WLAN user data cache expired (TTL: {} minutes)", ttlMinutes);
            wlanDataCache.remove(DEFAULT_CACHE_KEY);
            return null;
        }
        
        logger.debug("WLAN user data cache hit ({} records)", entry.getData().size());
        return entry.getData();
    }
    
    /**
     * Clear all caches
     */
    public void clearAllCaches() {
        netflowDataCache.clear();
        csvDataCache.clear();
        wlanDataCache.clear();
        logger.info("All data caches cleared");
    }
    
    /**
     * Clear the Netflow data cache
     */
    public void clearNetflowCache() {
        netflowDataCache.clear();
        logger.info("Netflow data cache cleared");
    }
    
    /**
     * Clear the CSV data cache
     */
    public void clearCsvCache() {
        csvDataCache.clear();
        logger.info("CSV data cache cleared");
    }
    
    /**
     * Clear the WLAN user data cache
     */
    public void clearWlanCache() {
        wlanDataCache.clear();
        logger.info("WLAN user data cache cleared");
    }
    
    /**
     * Get the age of the cache in minutes
     * @param cacheType Type of cache to check (netflow, csv, wlan)
     * @return Age in minutes or -1 if cache not found
     */
    public long getCacheAge(String cacheType) {
        CacheEntry<?> entry = null;
        
        switch (cacheType.toLowerCase()) {
            case "netflow":
                entry = netflowDataCache.get(DEFAULT_CACHE_KEY);
                break;
            case "csv":
                entry = csvDataCache.get(DEFAULT_CACHE_KEY);
                break;
            case "wlan":
                entry = wlanDataCache.get(DEFAULT_CACHE_KEY);
                break;
            default:
                logger.warn("Unknown cache type: {}", cacheType);
                return -1;
        }
        
        if (entry == null) {
            return -1;
        }
        
        return Duration.between(entry.getTimestamp(), Instant.now()).toMinutes();
    }
} 