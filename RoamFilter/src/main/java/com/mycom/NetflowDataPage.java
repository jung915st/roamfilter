package com.mycom;

import java.util.ArrayList;
import java.util.List;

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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mycom.process.DataHandler;
import com.mycom.process.RoamDataModel;
import com.mycom.services.DataReloadService;

/**
 * Page for displaying Netflow data
 */
public class NetflowDataPage extends BasePage {
    
    private static final long serialVersionUID = 1L;
    private static final Logger logger = LoggerFactory.getLogger(NetflowDataPage.class);
    
    private WebMarkupContainer container;
    private StatelessForm<RoamDataModel> dataForm;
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
                    List<RoamDataModel> netflowData = loadNetflowData();
                    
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
                List<RoamDataModel> netflowData = loadNetflowData();
                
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
        List<RoamDataModel> initialNetflowData = new ArrayList<>();
        dataForm.add(createNetflowListView("datalist", initialNetflowData));
    }
    
    /**
     * Creates a ListView for netflow data
     * 
     * @param id The wicket ID
     * @param data The list of netflow data
     * @return The ListView component
     */
    private ListView<RoamDataModel> createNetflowListView(String id, List<RoamDataModel> data) {
        return new ListView<RoamDataModel>(id, data) {
            private static final long serialVersionUID = 1L;
            
            @Override
            protected void populateItem(ListItem<RoamDataModel> item) {
                RoamDataModel model = item.getModelObject();
                
                item.add(new Label("uid", Model.of(model.getU_id())));
                item.add(new Label("unitname", Model.of(getUnitNameForId(model.getU_id()))));
                item.add(new Label("ip", Model.of(model.getIp_addr())));
                item.add(new Label("sdt", Model.of(model.getS_dt())));
                item.add(new Label("lk_reason", Model.of(model.getLk_reason())));
                item.add(new Label("wlan_user", Model.of(model.getWlan_user())));
                item.add(new Label("log", Model.of(formatLogData(model.getLog()))));
                
                // Add zebra striping for better readability
                if (item.getIndex() % 2 == 0) {
                    item.add(new AttributeAppender("class", " even-row"));
                } else {
                    item.add(new AttributeAppender("class", " odd-row"));
                }
            }
        };
    }
    
    /**
     * Loads netflow data from the data handler
     * 
     * @return List of RoamDataModel objects
     */
    private List<RoamDataModel> loadNetflowData() {
        return DataHandler.getDataList();
    }
    
    /**
     * Updates a list view with new data
     * 
     * @param id The wicket ID of the list view
     * @param newData The new data to display
     * @param target The AJAX target for updating the UI
     */
    private <T> void updateListView(String id, List<T> newData, AjaxRequestTarget target) {
        ListView<?> oldListView = (ListView<?>) dataForm.get(id);
        @SuppressWarnings("unchecked")
        ListView<T> newListView = (ListView<T>) oldListView.replaceWith(
                createNetflowListView(id, (List<RoamDataModel>) newData));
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
            return "Education Bureau - Education Network Center Wireless Network";
        }
        return "Unknown Unit";
    }
} 