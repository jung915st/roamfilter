package com.mycom.services;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.apache.wicket.ajax.AjaxRequestTarget;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Service class for coordinating data reloads across different pages.
 * This service allows pages to register reload callbacks that can be triggered from other pages.
 */
public class DataReloadService implements Serializable {
    
    private static final long serialVersionUID = 1L;
    private static final Logger logger = LoggerFactory.getLogger(DataReloadService.class);
    
    // Singleton instance
    private static DataReloadService instance;
    
    // Callbacks for WLAN data reload
    private List<Consumer<AjaxRequestTarget>> wlanDataReloadCallbacks = new ArrayList<>();
    
    // Callbacks for NCloud CSV data reload
    private List<Consumer<AjaxRequestTarget>> csvDataReloadCallbacks = new ArrayList<>();
    
    // Callbacks for Netflow data reload
    private List<Consumer<AjaxRequestTarget>> netflowDataReloadCallbacks = new ArrayList<>();
    
    /**
     * Private constructor for singleton pattern
     */
    private DataReloadService() {
        logger.info("DataReloadService initialized");
    }
    
    /**
     * Get the singleton instance
     * 
     * @return The DataReloadService instance
     */
    public static synchronized DataReloadService getInstance() {
        if (instance == null) {
            instance = new DataReloadService();
        }
        return instance;
    }
    
    /**
     * Register a callback for WLAN data reload
     * 
     * @param callback The callback to invoke when WLAN data should be reloaded
     */
    public void registerWlanDataReloadCallback(Consumer<AjaxRequestTarget> callback) {
        wlanDataReloadCallbacks.add(callback);
        logger.debug("Registered WLAN data reload callback, total callbacks: {}", wlanDataReloadCallbacks.size());
    }
    
    /**
     * Register a callback for NCloud CSV data reload
     * 
     * @param callback The callback to invoke when CSV data should be reloaded
     */
    public void registerCsvDataReloadCallback(Consumer<AjaxRequestTarget> callback) {
        csvDataReloadCallbacks.add(callback);
        logger.debug("Registered CSV data reload callback, total callbacks: {}", csvDataReloadCallbacks.size());
    }
    
    /**
     * Register a callback for Netflow data reload
     * 
     * @param callback The callback to invoke when Netflow data should be reloaded
     */
    public void registerNetflowDataReloadCallback(Consumer<AjaxRequestTarget> callback) {
        netflowDataReloadCallbacks.add(callback);
        logger.debug("Registered Netflow data reload callback, total callbacks: {}", netflowDataReloadCallbacks.size());
    }
    
    /**
     * Unregister a callback for WLAN data reload
     * 
     * @param callback The callback to unregister
     */
    public void unregisterWlanDataReloadCallback(Consumer<AjaxRequestTarget> callback) {
        wlanDataReloadCallbacks.remove(callback);
        logger.debug("Unregistered WLAN data reload callback, remaining callbacks: {}", wlanDataReloadCallbacks.size());
    }
    
    /**
     * Unregister a callback for NCloud CSV data reload
     * 
     * @param callback The callback to unregister
     */
    public void unregisterCsvDataReloadCallback(Consumer<AjaxRequestTarget> callback) {
        csvDataReloadCallbacks.remove(callback);
        logger.debug("Unregistered CSV data reload callback, remaining callbacks: {}", csvDataReloadCallbacks.size());
    }
    
    /**
     * Unregister a callback for Netflow data reload
     * 
     * @param callback The callback to unregister
     */
    public void unregisterNetflowDataReloadCallback(Consumer<AjaxRequestTarget> callback) {
        netflowDataReloadCallbacks.remove(callback);
        logger.debug("Unregistered Netflow data reload callback, remaining callbacks: {}", netflowDataReloadCallbacks.size());
    }
    
    /**
     * Trigger reload of WLAN data
     * 
     * @param target The AjaxRequestTarget to use for the reload
     */
    public void triggerWlanDataReload(AjaxRequestTarget target) {
        logger.info("Triggering WLAN data reload for {} callbacks", wlanDataReloadCallbacks.size());
        for (Consumer<AjaxRequestTarget> callback : wlanDataReloadCallbacks) {
            try {
                callback.accept(target);
            } catch (Exception e) {
                logger.error("Error invoking WLAN data reload callback: {}", e.getMessage(), e);
            }
        }
    }
    
    /**
     * Trigger reload of NCloud CSV data
     * 
     * @param target The AjaxRequestTarget to use for the reload
     */
    public void triggerCsvDataReload(AjaxRequestTarget target) {
        logger.info("Triggering CSV data reload for {} callbacks", csvDataReloadCallbacks.size());
        for (Consumer<AjaxRequestTarget> callback : csvDataReloadCallbacks) {
            try {
                callback.accept(target);
            } catch (Exception e) {
                logger.error("Error invoking CSV data reload callback: {}", e.getMessage(), e);
            }
        }
    }
    
    /**
     * Trigger reload of Netflow data
     * 
     * @param target The AjaxRequestTarget to use for the reload
     */
    public void triggerNetflowDataReload(AjaxRequestTarget target) {
        logger.info("Triggering Netflow data reload for {} callbacks", netflowDataReloadCallbacks.size());
        for (Consumer<AjaxRequestTarget> callback : netflowDataReloadCallbacks) {
            try {
                callback.accept(target);
            } catch (Exception e) {
                logger.error("Error invoking Netflow data reload callback: {}", e.getMessage(), e);
            }
        }
    }
    
    /**
     * Trigger reload of all data types
     * 
     * @param target The AjaxRequestTarget to use for the reload
     */
    public void triggerAllDataReload(AjaxRequestTarget target) {
        logger.info("Triggering reload of all data types");
        triggerWlanDataReload(target);
        triggerCsvDataReload(target);
        triggerNetflowDataReload(target);
    }
} 