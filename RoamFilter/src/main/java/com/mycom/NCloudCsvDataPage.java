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

/**
 * Page for displaying NCloud CSV data
 */
@MountPath("/ncloud-csvdata")
public class NCloudCsvDataPage extends BasePage {
    
    private static final long serialVersionUID = 1L;
    private static final Logger logger = LoggerFactory.getLogger(NCloudCsvDataPage.class);
    
    private WebMarkupContainer container;
    private StatelessForm<NetflowData> dataForm;
    private FeedbackPanel feedbackPanel;
    
    /**
     * Constructor
     * 
     * @param parameters Page parameters
     */
    public NCloudCsvDataPage(final PageParameters parameters) {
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
                    // Load CSV data
                    List<CsvModel> csvData = loadCsvData();
                    
                    // Update the list view
                    updateListView("csvlist", csvData, target);
                    
                    // Show success message
                    info("Successfully loaded " + csvData.size() + " CSV records");
                    target.add(feedbackPanel);
                } catch (Exception e) {
                    logger.error("Error loading CSV data: {}", e.getMessage(), e);
                    error("Failed to load CSV data: " + e.getMessage());
                    target.add(feedbackPanel);
                }
            }
            
            @Override
            protected void onError(AjaxRequestTarget target) {
                target.add(feedbackPanel);
            }
        });
        
        // Register with the DataReloadService to receive reload callbacks
        DataReloadService.getInstance().registerCsvDataReloadCallback(target -> {
            try {
                // Load CSV data
                List<CsvModel> csvData = loadCsvData();
                
                // Update the list view
                updateListView("csvlist", csvData, target);
                
                // Show success message
                info("CSV data reloaded from global trigger");
                target.add(feedbackPanel);
            } catch (Exception e) {
                logger.error("Error loading CSV data from global trigger: {}", e.getMessage(), e);
                error("Failed to load CSV data: " + e.getMessage());
                target.add(feedbackPanel);
            }
        });
        
        // Initialize the CSV list view with empty data (will be populated on button click)
        List<CsvModel> initialCsvData = new ArrayList<>();
        dataForm.add(createCsvListView("csvlist", initialCsvData));
    }
    
    /**
     * Creates a ListView for CSV data
     * 
     * @param id The wicket ID
     * @param data The list of CSV data
     * @return The ListView component
     */
    private ListView<CsvModel> createCsvListView(String id, List<CsvModel> data) {
        logger.debug("Creating CSV list view with {} records", data.size());
        return new ListView<CsvModel>(id, data) {
            private static final long serialVersionUID = 1L;
            
            @Override
            protected void populateItem(ListItem<CsvModel> listItem) {
                CsvModel model = listItem.getModelObject();
                
                // Create safe display values, using empty string for nulls
                String srcUser = model.getSrc_user() != null ? model.getSrc_user() : "";
                String srcIp = model.getSrcIp() != null ? model.getSrcIp() : "";
                String dstIp = model.getDstIp() != null ? model.getDstIp() : "";
                String logTime = model.getLogTime() != null ? model.getLogTime() : "";
                String event = model.getEvent() != null ? model.getEvent() : "";
                
                logger.trace("Populating CSV data item: src_user={}, src_ip={}, dst_ip={}, time={}", 
                    srcUser, srcIp, dstIp, logTime);
                
                // Create and add labels
                Label src_user = new Label("src_user", srcUser);
                Label src_ip = new Label("src_ip", srcIp);
                Label dst_ip = new Label("dst_ip", dstIp);
                Label time = new Label("log_time", logTime);
                Label eventLabel = new Label("event", event);

                listItem.add(src_user);
                listItem.add(src_ip);
                listItem.add(dst_ip);
                listItem.add(time);
                listItem.add(eventLabel);
                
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
     * Loads CSV data from the data handler
     * 
     * @return List of CSV models
     * @throws Exception If data loading fails
     */
    private List<CsvModel> loadCsvData() throws Exception {
        DataHandler dataHandler = new DataHandler();
        return dataHandler.getCsvData();
    }
    
    /**
     * Updates a list view with new data
     * 
     * @param id The wicket ID of the list view
     * @param newData The new data to display
     * @param target The AJAX target for updating the UI
     */
    private void updateListView(String id, List<CsvModel> newData, AjaxRequestTarget target) {
        ListView<?> oldListView = (ListView<?>) dataForm.get(id);
        ListView<CsvModel> newListView = (ListView<CsvModel>) oldListView.replaceWith(
                createCsvListView(id, newData));
        newListView.setOutputMarkupId(true);
        target.add(dataForm);
    }
} 