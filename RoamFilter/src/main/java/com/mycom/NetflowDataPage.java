package com.mycom;

import org.apache.wicket.markup.html.WebPage;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.markup.html.form.StatelessForm;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.markup.repeater.Item;
import org.apache.wicket.markup.repeater.RepeatingView;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.ajax.markup.html.AjaxLink;
import org.apache.wicket.ajax.markup.html.form.AjaxButton;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.model.Model;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.wicketstuff.annotation.mount.MountPath;

import com.mycom.model.NetflowData;
import com.mycom.process.DataHandler;
import com.mycom.services.DataReloadService;
import com.mycom.utils.DataCache;

import java.io.IOException;
import java.io.Serializable;
import java.util.Collections;
import java.util.List;
import java.io.ObjectInputStream;

/**
 * Page for displaying Netflow data
 */
@MountPath("/netflow-data")
public class NetflowDataPage extends BasePage implements Serializable {
    
    private static final long serialVersionUID = 1L;
    private static final Logger logger = LoggerFactory.getLogger(NetflowDataPage.class);
    
    private WebMarkupContainer container;
    private WebMarkupContainer loadingOverlay;
    private StatelessForm<NetflowData> dataForm;
    private FeedbackPanel feedbackPanel;
    
    /**
     * Constructor
     * 
     * @param parameters Page parameters
     */
    public NetflowDataPage(final PageParameters parameters) {
        super(parameters);
        getApplication().getMarkupSettings().setDefaultMarkupEncoding("UTF-8");
        
        logger.info("Creating new NetflowDataPage instance");
        
        // Create container for the page content
        container = new WebMarkupContainer("container");
        container.setOutputMarkupId(true);
        add(container);
        
        // Add loading overlay, initially hidden
        loadingOverlay = new WebMarkupContainer("loadingOverlay");
        loadingOverlay.setOutputMarkupPlaceholderTag(true);
        loadingOverlay.setVisible(false);
        container.add(loadingOverlay);
        
        // Create the form
        dataForm = new StatelessForm<>("dataForm");
        container.add(dataForm);
        
        // Add feedback panel for success/error messages
        feedbackPanel = new FeedbackPanel("feedbackPanel");
        feedbackPanel.setOutputMarkupId(true);
        dataForm.add(feedbackPanel);
        
        // Load initial data from cache or source
        loadInitialData();
        
        // Register with DataReloadService to receive reload callbacks
        DataReloadService.getInstance().registerNetflowDataReloadCallback(target -> {
            // Guard: avoid cross-page component updates
            if (target == null || target.getPage() != NetflowDataPage.this) {
                logger.debug("Skipping Netflow reload callback UI updates: target page does not match this NetflowDataPage instance");
                return;
            }
            try {
                logger.info("Netflow data reload callback triggered");
                
                // Show loading overlay
                showLoadingOverlay(target);
                
                try {
                    // Reload data
                    List<NetflowData> updatedData = loadNetflowData();
                    
                    // Update the list view
                    updateListView("datalist", updatedData);
                    
                    // Add the form to the target to refresh the list
                    target.add(dataForm);
                    info("Netflow data reloaded from global trigger");
                    target.add(feedbackPanel);
                    
                    logger.info("Netflow data reload from global trigger complete");
                } finally {
                    // Hide loading overlay regardless of success or failure
                    hideLoadingOverlay(target);
                }
            } catch (Exception e) {
                logger.error("Error reloading Netflow data from global trigger: {}", e.getMessage(), e);
                error("Failed to reload Netflow data: " + e.getMessage());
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
        logger.info("Loading initial data for Netflow page");
        
        // Load Netflow data from cache or source
        List<NetflowData> dataModel = loadNetflowData();
        
        // Add the ListView to the form
        dataForm.add(datalistview("datalist", dataModel));
        
        // Add the reload button
        addReloadButton();
        
        logger.info("Initial data loading complete for Netflow page");
    }
    
    /**
     * Load Netflow data, using cache if available
     * @return List of NetflowData objects
     */
    private List<NetflowData> loadNetflowData() {
        // Try to get from cache first
        DataCache cache = DataCache.getInstance();
        List<NetflowData> dataModel = cache.getNetflowData();
        
        if (dataModel == null) {
            logger.info("Cache miss or expired for Netflow data. Loading from source.");
            try {
                dataModel = DataHandler.getDataList();
                cache.setNetflowData(dataModel); // Update cache
                logger.info("Retrieved {} Netflow data records from source", dataModel.size());
            } catch (Exception e) {
                logger.error("Error loading Netflow data from source: {}", e.getMessage(), e);
                dataModel = Collections.emptyList();
            }
        } else {
            logger.info("Using cached Netflow data ({} records)", dataModel.size());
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
                logger.info("Reload button clicked. Refreshing Netflow data...");
                
                // Show loading overlay
                showLoadingOverlay(target);
                
                try {
                    // Clear the cache for Netflow data
                    DataCache.getInstance().clearNetflowCache();
                    
                    // Reload Netflow data
                    List<NetflowData> updatedData = loadNetflowData();
                    
                    // Update the list view
                    updateListView("datalist", updatedData);
                    
                    // Add the form to the target to refresh the list
                    target.add(dataForm);
                    info("Netflow data reloaded successfully");
                    target.add(feedbackPanel);
                    
                    // Trigger data reload for other pages if they're open
                    DataReloadService.getInstance().triggerNetflowDataReload(target);
                    
                    logger.info("Netflow data refresh complete");
                } catch (Exception e) {
                    logger.error("Error refreshing Netflow data: {}", e.getMessage(), e);
                    error("Error refreshing Netflow data: " + e.getMessage());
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
     * Creates a ListView for Netflow data
     */
    private static ListView<NetflowData> datalistview(String markupid, List<NetflowData> data) {
        logger.debug("Creating datalistview with {} records", data.size());
        return new ListView<NetflowData>(markupid, data) {
            @Override
            protected void populateItem(ListItem<NetflowData> listItem) {
                NetflowData model = listItem.getModelObject();
                logger.trace("Populating netflow data item for user: {}", model.getU_id());
                Label uid = new Label("uid", model.getU_id());
                Label unitname = new Label("unitname", "教育局-教網中心無線網路");
                Label ip = new Label("ip", model.getIp_addr());
                Label sdt = new Label("sdt", model.getS_dt());
                Label edt = new Label("edt", model.getE_dt());
                Label reason = new Label("lk_reason", model.getLk_reason());
                Label lk_state = new Label("lk_state", model.getLk_state());
                Label flow = new Label("flow", model.getFlow());
                Label wlan_user = new Label("wlan_user", model.getWlan_user());
                Label ldt = new Label("l_dt", model.getL_dt());
                Label log = new Label("log", model.getLog() != null ? model.getLog().toString() : "");
                listItem.add(uid);
                listItem.add(unitname);
                listItem.add(ip);
                listItem.add(sdt);
                listItem.add(edt);
                listItem.add(reason);
                listItem.add(lk_state);
                listItem.add(flow);
                listItem.add(wlan_user);
                listItem.add(ldt);
                listItem.add(log);
            }
        };
    }
    
    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        logger.info("NetflowDataPage deserialized");
    }
} 