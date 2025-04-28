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

import com.mycom.process.CsvModel;
import com.mycom.process.DataHandler;
import com.mycom.process.RoamDataModel;
import com.mycom.services.DataReloadService;

/**
 * Page for displaying NCloud CSV data
 */
public class NCloudCsvDataPage extends BasePage {
    
    private static final long serialVersionUID = 1L;
    private static final Logger logger = LoggerFactory.getLogger(NCloudCsvDataPage.class);
    
    private WebMarkupContainer container;
    private StatelessForm<RoamDataModel> dataForm;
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
        return new ListView<CsvModel>(id, data) {
            private static final long serialVersionUID = 1L;
            
            @Override
            protected void populateItem(ListItem<CsvModel> item) {
                CsvModel model = item.getModelObject();
                
                item.add(new Label("src_user", Model.of(model.getSrc_user())));
                item.add(new Label("src_ip", Model.of(model.getSrcIp())));
                item.add(new Label("dst_ip", Model.of(model.getDstIp())));
                item.add(new Label("log_time", Model.of(model.getLogTime())));
                item.add(new Label("event", Model.of(model.getEvent())));
                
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
    private <T> void updateListView(String id, List<T> newData, AjaxRequestTarget target) {
        ListView<?> oldListView = (ListView<?>) dataForm.get(id);
        @SuppressWarnings("unchecked")
        ListView<T> newListView = (ListView<T>) oldListView.replaceWith(
                createCsvListView(id, (List<CsvModel>) newData));
        newListView.setOutputMarkupId(true);
        target.add(dataForm);
    }
} 