package com.mycom;

import java.util.ArrayList;
import java.util.List;
import java.util.Collections;

import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.StatelessForm;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.model.Model;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.ajax.markup.html.form.AjaxButton;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.behavior.AttributeAppender;
import org.apache.wicket.markup.head.CssHeaderItem;
import org.apache.wicket.markup.head.IHeaderResponse;
import org.apache.wicket.markup.html.link.Link;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.wicketstuff.annotation.mount.MountPath;

import com.mycom.process.CsvModel;
import com.mycom.process.DataHandler;
import com.mycom.model.NetflowData;
import com.mycom.services.DataReloadService;
import com.mycom.utils.DataCache;

import java.io.IOException;
import java.io.Serializable;
import java.io.ObjectInputStream;

/**
 * Page for displaying NCloud CSV data
 */
@MountPath("/ncloud-csvdata")
public class NCloudCsvDataPage extends BasePage implements Serializable {
    
    private static final long serialVersionUID = 1L;
    private static final Logger logger = LoggerFactory.getLogger(NCloudCsvDataPage.class);
    
    private WebMarkupContainer container;
    private WebMarkupContainer loadingOverlay;
    private StatelessForm<NetflowData> dataForm;
    private FeedbackPanel feedbackPanel;
    
    /**
     * Constructor
     * 
     * @param parameters Page parameters
     */
    public NCloudCsvDataPage(final PageParameters parameters) {
        super(parameters);
        getApplication().getMarkupSettings().setDefaultMarkupEncoding("UTF-8");
        
        logger.info("Creating new NCloudCsvDataPage instance");
        
        container = new WebMarkupContainer("container");
        container.setOutputMarkupId(true);
        add(container);
        
        // Add loading overlay, initially hidden
        loadingOverlay = new WebMarkupContainer("loadingOverlay");
        loadingOverlay.setOutputMarkupPlaceholderTag(true);
        loadingOverlay.setVisible(false);
        container.add(loadingOverlay);
        
        // Create form for controls
        dataForm = new StatelessForm<>("dataForm");
        container.add(dataForm);
        
        // Add feedback panel for success/error messages
        feedbackPanel = new FeedbackPanel("feedbackPanel");
        feedbackPanel.setOutputMarkupId(true);
        dataForm.add(feedbackPanel);
        
        // Load initial data from cache or source
        loadInitialData();
        
        // Register with DataReloadService to receive reload callbacks
        DataReloadService.getInstance().registerCsvDataReloadCallback(target -> {
            // Guard to prevent cross-page updates
            if (target == null || target.getPage() != NCloudCsvDataPage.this) {
                logger.debug("Skipping CSV reload callback UI updates: target page does not match this NCloudCsvDataPage instance");
                return;
            }
            try {
                logger.info("CSV data reload callback triggered");
                
                // Show loading overlay
                showLoadingOverlay(target);
                
                try {
                    // Reload data
                    List<CsvModel> updatedData = loadCsvData();
                    
                    // Update the list view
                    updateListView("csvlist", updatedData);
                    
                    // Add the form to the target to refresh the list
                    target.add(dataForm);
                    info("CSV data reloaded from global trigger");
                    target.add(feedbackPanel);
                    
                    logger.info("CSV data reload from global trigger complete");
                } finally {
                    // Hide loading overlay regardless of success or failure
                    hideLoadingOverlay(target);
                }
            } catch (Exception e) {
                logger.error("Error reloading CSV data from global trigger: {}", e.getMessage(), e);
                error("Failed to reload CSV data: " + e.getMessage());
                target.add(feedbackPanel);
            }
        });
    }
    
    /**
     * Shows the loading overlay
     * @param target AjaxRequestTarget to add the overlay to
     */
    private void showLoadingOverlay(AjaxRequestTarget target) {
        if (loadingOverlay != null) {
            loadingOverlay.setVisible(true);
            target.add(loadingOverlay);
            logger.debug("Loading overlay shown");
        }
    }
    
    /**
     * Hides the loading overlay
     * @param target AjaxRequestTarget to add the overlay to
     */
    private void hideLoadingOverlay(AjaxRequestTarget target) {
        if (loadingOverlay != null) {
            loadingOverlay.setVisible(false);
            target.add(loadingOverlay);
            logger.debug("Loading overlay hidden");
        }
    }
    
    /**
     * Loads all initial data for the page, using cache if available.
     */
    private void loadInitialData() {
        logger.info("Loading initial data for CSV data page");
        
        // Load CSV data from cache or source
        List<CsvModel> dataModel = loadCsvData();
        
        // Add the ListView to the form
        dataForm.add(csvlistview("csvlist", dataModel));
        
        // Add the reload button
        addReloadButton();
        
        logger.info("Initial data loading complete for CSV data page");
    }
    
    /**
     * Load CSV data, using cache if available
     * @return List of CsvModel objects
     */
    private List<CsvModel> loadCsvData() {
        // Try to get from cache first
        DataCache cache = DataCache.getInstance();
        List<CsvModel> dataModel = cache.getCsvData();
        
        if (dataModel == null) {
            logger.info("Cache miss or expired for CSV data. Loading from source.");
            try {
                DataHandler handler = new DataHandler();
                dataModel = handler.getCsvData();
                if (dataModel == null || dataModel.isEmpty()) {
                    logger.error("CSV data from source is empty");
                    dataModel = Collections.emptyList();
                } else {
                    logger.debug("Retrieved {} CSV records from source", dataModel.size());
                    // Update cache
                    cache.setCsvData(dataModel);
                }
            } catch (Exception e) {
                logger.error("Error loading CSV data from source: {}", e.getMessage(), e);
                dataModel = Collections.emptyList();
            }
        } else {
            logger.info("Using cached CSV data ({} records)", dataModel.size());
        }
        
        return dataModel;
    }
    
    /**
     * Adds the reload button to the form
     */
    private void addReloadButton() {
        // Add reload button
        AjaxButton reloadButton = new AjaxButton("reloadButton") {
            private static final long serialVersionUID = 1L;
            
            @Override
            protected void onSubmit(AjaxRequestTarget target) {
                logger.info("Reload button clicked. Refreshing CSV data...");
                
                // Show loading overlay
                showLoadingOverlay(target);
                
                try {
                    // Clear the cache for CSV data
                    DataCache.getInstance().clearCsvCache();
                    
                    // Reload CSV data
                    List<CsvModel> updatedData = loadCsvData();
                    
                    // Update the list view
                    updateListView("csvlist", updatedData);
                    
                    // Add the form to the target to refresh the list
                    target.add(dataForm);
                    info("CSV data reloaded successfully");
                    target.add(feedbackPanel);
                    
                    // Trigger data reload for other pages if they're open
                    DataReloadService.getInstance().triggerCsvDataReload(target);
                    
                    logger.info("CSV data refresh complete");
                } catch (Exception e) {
                    logger.error("Error refreshing CSV data: {}", e.getMessage(), e);
                    error("Error refreshing CSV data: " + e.getMessage());
                    target.add(feedbackPanel);
                } finally {
                    // Hide loading overlay
                    hideLoadingOverlay(target);
                }
            }
            
            @Override
            protected void onError(AjaxRequestTarget target) {
                target.add(feedbackPanel);
            }
        };
        dataForm.add(reloadButton);
    }
    
    /**
     * Updates a ListView with new data
     * 
     * @param id The ID of the ListView to update
     * @param newData The new data to set
     */
    private <T> void updateListView(String id, List<T> newData) {
        try {
            if (dataForm == null) {
                logger.warn("Cannot update ListView '{}' - dataForm is null", id);
                return;
            }
            
            @SuppressWarnings("unchecked")
            ListView<T> listView = (ListView<T>) dataForm.get(id);
            if (listView != null) {
                // Update the model's underlying list
                listView.setDefaultModelObject(newData);
                logger.debug("Updated model for ListView: {}", id);
            } else {
                logger.error("Could not find ListView with id: {}", id);
            }
        } catch (Exception e) {
            logger.error("Error updating ListView '{}': {}", id, e.getMessage(), e);
        }
    }
    
    /**
     * Creates a ListView for CSV data
     */
    private static ListView<CsvModel> csvlistview(String markupid, List<CsvModel> data) {
        logger.debug("Creating csvlistview with {} records", data.size());
        return new ListView<CsvModel>(markupid, data) {
            @Override
            protected void populateItem(ListItem<CsvModel> listItem) {
                CsvModel model = listItem.getModelObject();
                
                // Create safe display values, using empty string for nulls
                String srcUser = model.getSrc_user() != null ? model.getSrc_user() : "";
                String srcIp = model.getSrcIp() != null ? model.getSrcIp() : "";
                String dstIp = model.getDstIp() != null ? model.getDstIp() : "";
                String dstUser = model.getDst_user() != null ? model.getDst_user() : "";
                String logTime = model.getLogTime() != null ? model.getLogTime() : "";
                String event = model.getEvent() != null ? model.getEvent() : "";
                
                logger.trace("Populating CSV data item: src_user={}, src_ip={}, dst_ip={}, time={}", 
                    srcUser, srcIp, dstIp, logTime);
                
                // Create and add labels
                Label src_user = new Label("src_user", srcUser);
                Label src_ip = new Label("src_ip", srcIp);
                Label dst_user = new Label("dst_user", dstUser);
                Label dst_ip = new Label("dst_ip", dstIp);
                Label time = new Label("log_time", logTime);
                Label eventLabel = new Label("event", event);

                listItem.add(src_user);
                listItem.add(src_ip);
                listItem.add(dst_user);
                listItem.add(dst_ip);
                listItem.add(time);
                listItem.add(eventLabel);
            }
        };
    }
    
    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        logger.info("NCloudCsvDataPage deserialized");
    }
} 