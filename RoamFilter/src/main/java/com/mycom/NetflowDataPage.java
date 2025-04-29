package com.mycom;

import java.util.ArrayList;
import java.util.List;

import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.StatelessForm;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.ajax.markup.html.form.AjaxButton;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.behavior.AttributeAppender;
import org.apache.wicket.model.Model;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.wicketstuff.annotation.mount.MountPath;

import com.mycom.model.NetflowData;
import com.mycom.process.DataHandler;
import com.mycom.services.DataReloadService;

/**
 * Page for displaying Netflow data
 */
@MountPath("/netflow-data")
public class NetflowDataPage extends BasePage {
    
    private static final long serialVersionUID = 1L;
    private static final Logger logger = LoggerFactory.getLogger(NetflowDataPage.class);
    
    private WebMarkupContainer container;
    private StatelessForm<NetflowData> dataForm;
    private FeedbackPanel feedbackPanel;
    
    /**
     * Constructor
     * 
     * @param parameters Page parameters
     */
    public NetflowDataPage(final PageParameters parameters) {
        super(parameters);
        
        container = new WebMarkupContainer("container");
        container.setOutputMarkupId(true);
        add(container);
        
        // Create form for controls
        dataForm = new StatelessForm<>("dataForm");
        container.add(dataForm);
        
        // Add feedback panel for success/error messages
        feedbackPanel = new FeedbackPanel("feedbackPanel");
        feedbackPanel.setOutputMarkupId(true);
        dataForm.add(feedbackPanel);
        
        // Add reload button
        dataForm.add(new AjaxButton("reloadButton") {
            private static final long serialVersionUID = 1L;
            
            @Override
            protected void onSubmit(AjaxRequestTarget target) {
                try {
                    // Load netflow data
                    List<NetflowData> netflowData = loadNetflowData();
                    
                    // Update the list view
                    updateListView("datalist", netflowData, target);
                    
                    // Show success message
                    info("Successfully loaded " + netflowData.size() + " netflow records");
                    target.add(feedbackPanel);
                } catch (Exception e) {
                    logger.error("Error loading netflow data: {}", e.getMessage(), e);
                    error("Failed to load netflow data: " + e.getMessage());
                    target.add(feedbackPanel);
                }
            }
            
            @Override
            protected void onError(AjaxRequestTarget target) {
                target.add(feedbackPanel);
            }
        });
        
        // Register with the DataReloadService to receive reload callbacks
        DataReloadService.getInstance().registerNetflowDataReloadCallback(target -> {
            try {
                // Load netflow data
                List<NetflowData> netflowData = loadNetflowData();
                
                // Update the list view
                updateListView("datalist", netflowData, target);
                
                // Show success message
                info("Netflow data reloaded from global trigger");
                target.add(feedbackPanel);
            } catch (Exception e) {
                logger.error("Error loading netflow data from global trigger: {}", e.getMessage(), e);
                error("Failed to load netflow data: " + e.getMessage());
                target.add(feedbackPanel);
            }
        });
        
        // Initialize the netflow list view with empty data (will be populated on button click)
        List<NetflowData> initialNetflowData = new ArrayList<>();
        dataForm.add(createNetflowListView("datalist", initialNetflowData));
    }
    
    /**
     * Creates a ListView for netflow data
     * 
     * @param id The wicket ID
     * @param data The list of netflow data
     * @return The ListView component
     */
    private ListView<NetflowData> createNetflowListView(String id, List<NetflowData> data) {
        logger.debug("Creating netflow data list view with {} records", data.size());
        return new ListView<NetflowData>(id, data) {
            private static final long serialVersionUID = 1L;
            
            @Override
            protected void populateItem(ListItem<NetflowData> listItem) {
                NetflowData model = listItem.getModelObject();
                logger.trace("Populating netflow data item for user: {}", model.getUnitId());
                
                Label uid = new Label("uid", model.getUnitId());
                Label unitname = new Label("unitname", getUnitNameForId(model.getUnitId()));
                Label ip = new Label("ip", model.getIpAddress());
                Label sdt = new Label("sdt", model.getStartTimeAsString());
                Label reason = new Label("lk_reason", model.getReason());
                Label wlan_user = new Label("wlan_user", model.getWlanUser());
                Label log = new Label("log", formatLogData(model.getLogEntries()));
                
                listItem.add(uid);
                listItem.add(unitname);
                listItem.add(ip);
                listItem.add(sdt);
                listItem.add(reason);
                listItem.add(wlan_user);
                listItem.add(log);
                
                // Add zebra striping for better readability
                if (listItem.getIndex() % 2 == 0) {
                    listItem.add(new AttributeAppender("class", " even-row"));
                } else {
                    listItem.add(new AttributeAppender("class", " odd-row"));
                }
            }
        };
    }
    
    /**
     * Loads netflow data from the data handler
     * 
     * @return List of NetflowData objects
     */
    private List<NetflowData> loadNetflowData() {
        // Get data directly as NetflowData objects
        return DataHandler.getDataList();
    }
    
    /**
     * Updates a list view with new data
     * 
     * @param id The wicket ID of the list view
     * @param newData The new data to display
     * @param target The AJAX target for updating the UI
     */
    private void updateListView(String id, List<NetflowData> newData, AjaxRequestTarget target) {
        ListView<?> oldListView = (ListView<?>) dataForm.get(id);
        ListView<NetflowData> newListView = (ListView<NetflowData>) oldListView.replaceWith(
                createNetflowListView(id, newData));
        newListView.setOutputMarkupId(true);
        target.add(dataForm);
    }
    
    /**
     * Formats log data for display
     * 
     * @param logData The log data list
     * @return Formatted log data string
     */
    private String formatLogData(List<String> logData) {
        if (logData == null || logData.isEmpty()) {
            return "No log data available";
        }
        
        StringBuilder sb = new StringBuilder();
        for (String log : logData) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(log);
        }
        return sb.toString();
    }
    
    /**
     * Gets the unit name for a given unit ID
     * 
     * @param unitId The unit ID
     * @return The unit name
     */
    private String getUnitNameForId(String unitId) {
        // This is a placeholder - in a real application, you would look up the unit name in a database
        if ("895".equals(unitId)) {
            //return "Education Bureau - Education Network Center Wireless Network";
            return "教育局-教網中心無線網路";
        }
        return "Unknown Unit";
    }
} 