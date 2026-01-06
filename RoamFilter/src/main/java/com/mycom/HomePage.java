package com.mycom;

import static com.mycom.DataPage.createListView;
import com.mycom.process.CsvModel;
import com.mycom.process.RoamDataModel;
import com.mycom.process.DataHandler;
import com.mycom.process.NoDataInfo;
import com.mycom.process.CsvDataResult;
import com.mycom.utils.eduoid;
import com.mycom.utils.utils;

import com.mycom.process.wlanUserData;
import com.mycom.services.wlanUserDataHandler;
import com.mycom.controllers.WlanController;
import com.mycom.dao.WlanUserDataDao;
import com.mycom.jobs.AutoUpdateJob;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import org.apache.wicket.Component;
import org.apache.wicket.markup.html.form.StatelessForm;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.slf4j.Logger;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.WebMarkupContainer;
import com.mycom.DataPage;
import org.wicketstuff.annotation.mount.MountPath;
import org.json.JSONObject;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.ajax.markup.html.AjaxLink;
import org.apache.wicket.ajax.markup.html.form.AjaxButton;
import org.apache.wicket.model.Model;
import org.apache.wicket.feedback.FeedbackMessage;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.markup.html.form.TextField;
import org.apache.wicket.AttributeModifier;
import com.mycom.services.EmailService;
import com.mycom.services.EmailResult;
import java.io.IOException;
import java.io.ObjectInputStream;
import org.apache.commons.lang3.StringUtils;

@MountPath("/home")
public class HomePage extends BasePage {
	private static final long serialVersionUID = 1L;
	private static final Logger logger = org.slf4j.LoggerFactory.getLogger(HomePage.class);
	private Label htmLabel;
	private WebMarkupContainer webMarkupContainer;
	private StatelessForm<RoamDataModel> dataForm;
    private transient WlanController wlanController;
    private FeedbackPanel feedbackPanel;
    private TextField<String> cleanMacInput;
    private AjaxButton removeMacButton;

    // Tab management - server-side state
    private String activeTab = "wlan"; // Default active tab
    private WebMarkupContainer wlanTabContent;
    private WebMarkupContainer csvTabContent;
    private WebMarkupContainer nodataTabContent;
    private WebMarkupContainer netflowTabContent;
    private Label wlanCountBadge;
    private Label csvCountBadge;
    private Label nodataCountBadge;
    private Label netflowCountBadge;

	public HomePage(final PageParameters parameters) {
    super(parameters);
	getApplication().getMarkupSettings().setDefaultMarkupEncoding("UTF-8");

    // Initialize WlanController is now deferred to getWlanController() method

    webMarkupContainer = new WebMarkupContainer("container");
    webMarkupContainer.setOutputMarkupId(true);

    // TODO Add your page's components here
    //add(new Label("version", getApplication().getFrameworkSettings().getVersion()));
    htmLabel = new Label("htmLabel");
    webMarkupContainer.add(htmLabel.setEscapeModelStrings(false));

    // Fetch roam data from database
    List<RoamDataModel> dataModel = DataHandler.getDataList();
    logger.info("Retrieved {} roam data records", dataModel.size());
    
    // Log IP addresses in roam data for debugging
    for (RoamDataModel model : dataModel) {
      logger.info("Roam data record: IP={}, time={}, reason={}", 
          model.getIp_addr(), model.getS_dt(), model.getLk_reason());
    }
    
    dataForm = new StatelessForm<RoamDataModel>("dataForm");
    dataForm.setOutputMarkupId(true);
    dataForm.add(datalistview("datalist", dataModel));

    // Add FeedbackPanel for showing operation results
    feedbackPanel = new FeedbackPanel("feedbackPanel");
    feedbackPanel.setOutputMarkupId(true);
    // Optional: Add CSS classes to feedback messages
    feedbackPanel.setOutputMarkupId(true);
    dataForm.add(feedbackPanel);

    // Get CSV data from the API
    DataHandler handler = new DataHandler();
    List<CsvModel> csvModel;
    List<NoDataInfo> noDataList;
    try {
      logger.info("Starting CSV data retrieval process");
      CsvDataResult csvResult = handler.getCsvDataWithNoDataInfo();
      csvModel = csvResult.getCsvData();
      noDataList = csvResult.getNoDataList();
      
      if (csvModel == null || csvModel.isEmpty()) {
        logger.error("CSV data is empty");
        csvModel = Collections.emptyList();
      } else {
        logger.debug("Retrieved {} CSV records", csvModel.size());
        
        // Log the first few CSV records for debugging
        int recordsToLog = Math.min(csvModel.size(), 5);
        for (int i = 0; i < recordsToLog; i++) {
          CsvModel csvRecord = csvModel.get(i);
          logger.info("CSV record {}: src_user={}, src_ip={}, dst_ip={}, time={}, event={}", 
              i+1, csvRecord.getSrc_user(), csvRecord.getSrcIp(), csvRecord.getDstIp(), 
              csvRecord.getLogTime(), csvRecord.getEvent());
        }
      }
      
      if (noDataList != null && !noDataList.isEmpty()) {
        logger.warn("Found {} cases with no NCloud data", noDataList.size());
      }
    } catch (Exception e) {
      logger.error("Error getting CSV data", e);
      csvModel = Collections.emptyList();
      noDataList = Collections.emptyList();
    }
    // Store references to list views (will be added to tab containers later)
    ListView<CsvModel> csvListView = csvlistview("csvlist", csvModel);
    ListView<NoDataInfo> nodataListView = nodatalistview("nodatalist", noDataList);

    // Process WLAN user data - MERGE newly generated + existing database records
    wlanUserDataHandler wlanHandler = new wlanUserDataHandler();
    List<wlanUserData> wlanUserDataList = new ArrayList<>();
    try {
      logger.info("Starting wlan user data processing with database merge");
      
      // 1. Generate new wlan data from current netflow + API responses
      List<wlanUserData> newlyGeneratedData = wlanHandler.handleWlanUserData(dataModel, csvModel);
      logger.info("Generated {} new wlan user records from netflow/API", newlyGeneratedData.size());
      
      // 2. Retrieve existing records from wlan_user_data database (last 8 months)
      WlanUserDataDao wlanDao = new WlanUserDataDao("db.properties");
      List<wlanUserData> existingDbRecords = wlanDao.getAllWlanUserData();
      logger.info("Retrieved {} existing wlan user records from database", existingDbRecords.size());
      
      // 3. Merge the two lists - use a Map to avoid duplicates by user_identifier
      Map<String, wlanUserData> mergedMap = new HashMap<>();
      
      // Add newly generated data first (these are most current)
      for (wlanUserData user : newlyGeneratedData) {
        String key = user.getSrcUser() != null ? user.getSrcUser() : "";
        if (!key.isEmpty()) {
          mergedMap.put(key, user);
          logger.debug("Added new wlan data for user: {}", key);
        }
      }
      
      // Add existing database records (only if not already present)
      int addedFromDb = 0;
      for (wlanUserData user : existingDbRecords) {
        String key = user.getSrcUser() != null ? user.getSrcUser() : "";
        if (!key.isEmpty() && !mergedMap.containsKey(key)) {
          mergedMap.put(key, user);
          addedFromDb++;
          logger.debug("Added existing database record for user: {}", key);
        } else if (!key.isEmpty()) {
          wlanUserData mergedUser = mergedMap.get(key);
          if (mergedUser != null) {
            if (mergedUser.getBlacklistStatus() == null && user.getBlacklistStatus() != null) {
              mergedUser.setBlacklistStatus(user.getBlacklistStatus());
            }
            if (mergedUser.getBlacklistRemovalStatus() == null && user.getBlacklistRemovalStatus() != null) {
              mergedUser.setBlacklistRemovalStatus(user.getBlacklistRemovalStatus());
            }
            if (!mergedUser.isRemovalRequested() && user.isRemovalRequested()) {
              mergedUser.setRemovalRequested(true);
              mergedUser.setRemovalRequestedAt(user.getRemovalRequestedAt());
            }
            if (mergedUser.getEmailNotificationStatus() == null && user.getEmailNotificationStatus() != null) {
              mergedUser.setEmailNotificationStatus(user.getEmailNotificationStatus());
            }
            if (mergedUser.getEmailNotificationRecipient() == null && user.getEmailNotificationRecipient() != null) {
              mergedUser.setEmailNotificationRecipient(user.getEmailNotificationRecipient());
            }
          }
          logger.debug("Merged database status fields for user: {}", key);
        }
      }
      
      // Convert map to list
      wlanUserDataList = new ArrayList<>(mergedMap.values());
      logger.info("Merged wlan data: {} new + {} from DB = {} total unique records",
          newlyGeneratedData.size(), addedFromDb, wlanUserDataList.size());
      
      // Sort the merged list by timestamp (latest first)
      if (!wlanUserDataList.isEmpty()) {
        logger.debug("Sorting {} wlan user records by timestamp (latest first)", wlanUserDataList.size());
        Collections.sort(wlanUserDataList, wlanUserData.getTimestampComparator());
        
        // Log the first few WLAN user records for debugging
        int recordsToLog = Math.min(wlanUserDataList.size(), 5);
        for (int i = 0; i < recordsToLog; i++) {
          wlanUserData user = wlanUserDataList.get(i);
          logger.info("WLAN user {}: srcUser={}, latest timestamp={}, event count={}", 
              i+1, user.getSrcUser(), user.getEarliestTimestamp(), user.getEventTimeMap().size());
        }
      }
      
      logger.info("Successfully processed merged wlan user data: {} records", wlanUserDataList.size());
      
      // Log some basic statistics for debugging purposes
      logWlanData(wlanUserDataList);
    } catch (Exception e) {
      logger.error("Error processing WLAN User data: {}", e.getMessage(), e);
      wlanUserDataList = Collections.emptyList();
    }
    // Store reference to wlan list view (will be added to tab container later)
    ListView<wlanUserData> wlanListView = wlanlistview("wlanlist", wlanUserDataList);

    // Add email notification button
    // DISABLED: Email functionality temporarily disabled
    // addNotificationButtons(dataForm, wlanUserDataList, wlanHandler);

    // Initialize tab containers
    wlanTabContent = new WebMarkupContainer("wlanTabContent");
    wlanTabContent.setOutputMarkupId(true);
    wlanTabContent.setOutputMarkupPlaceholderTag(true);

    csvTabContent = new WebMarkupContainer("csvTabContent");
    csvTabContent.setOutputMarkupId(true);
    csvTabContent.setOutputMarkupPlaceholderTag(true);

    nodataTabContent = new WebMarkupContainer("nodataTabContent");
    nodataTabContent.setOutputMarkupId(true);
    nodataTabContent.setOutputMarkupPlaceholderTag(true);

    netflowTabContent = new WebMarkupContainer("netflowTabContent");
    netflowTabContent.setOutputMarkupId(true);
    netflowTabContent.setOutputMarkupPlaceholderTag(true);

    // Initialize badge counts with current sizes
    wlanCountBadge = new Label("wlanCountBadge", Model.of(String.valueOf(wlanUserDataList.size())));
    wlanCountBadge.setOutputMarkupId(true);

    csvCountBadge = new Label("csvCountBadge", Model.of(String.valueOf(csvModel.size())));
    csvCountBadge.setOutputMarkupId(true);

    nodataCountBadge = new Label("nodataCountBadge", Model.of(String.valueOf(noDataList.size())));
    nodataCountBadge.setOutputMarkupId(true);

    netflowCountBadge = new Label("netflowCountBadge", Model.of(String.valueOf(dataModel.size())));
    netflowCountBadge.setOutputMarkupId(true);

    // Add badge counts to their respective tab containers
    wlanTabContent.add(wlanCountBadge);
    csvTabContent.add(csvCountBadge);
    nodataTabContent.add(nodataCountBadge);
    netflowTabContent.add(netflowCountBadge);

    // Add list views to their respective tab containers
    wlanTabContent.add(wlanListView);
    csvTabContent.add(csvListView);
    nodataTabContent.add(nodataListView);
    netflowTabContent.add(datalistview("datalist", dataModel));

    // Update tab visibility based on activeTab
    updateTabVisibility();

    // Add tab containers to form
    dataForm.add(wlanTabContent);
    dataForm.add(csvTabContent);
    dataForm.add(nodataTabContent);
    dataForm.add(netflowTabContent);

    // Add AJAX tab links
    addTabLinks(dataForm);

    webMarkupContainer.add(dataForm);

    // Add the reload button
    AjaxLink<Void> reloadButton = new AjaxLink<Void>("reloadButton") {
        private static final long serialVersionUID = 1L;

        @Override
        public void onClick(AjaxRequestTarget target) {
            logger.info("Reload button clicked. Refreshing data...");
            try {
                // Re-fetch RoamData
                List<RoamDataModel> updatedRoamData = DataHandler.getDataList();
                logger.debug("Refreshed RoamData: {} records", updatedRoamData.size());

                // Re-fetch CSV data
                DataHandler handler = new DataHandler();
                List<CsvModel> updatedCsvData = null;
                List<NoDataInfo> updatedNoDataList = Collections.emptyList();
                try {
                    CsvDataResult csvResult = handler.getCsvDataWithNoDataInfo();
                    updatedCsvData = csvResult.getCsvData();
                    updatedNoDataList = csvResult.getNoDataList();
                    
                    if (updatedCsvData == null || updatedCsvData.isEmpty()) {
                        logger.warn("Refreshed CSV data is empty");
                        updatedCsvData = Collections.emptyList();
                    } else {
                        logger.debug("Refreshed CSV Data: {} records", updatedCsvData.size());
                    }
                    
                    if (updatedNoDataList != null && !updatedNoDataList.isEmpty()) {
                        logger.warn("Found {} cases with no NCloud data on refresh", updatedNoDataList.size());
                    }
                } catch (Exception e) {
                    logger.error("Error refreshing CSV data", e);
                    updatedCsvData = Collections.emptyList();
                    updatedNoDataList = Collections.emptyList();
                }
                // Update CSV list
                @SuppressWarnings("unchecked")
                ListView<CsvModel> csvList = (ListView<CsvModel>) csvTabContent.get("csvlist");
                if (csvList != null) {
                    csvList.setDefaultModelObject(updatedCsvData);
                }

                // Update nodata list
                @SuppressWarnings("unchecked")
                ListView<NoDataInfo> nodataList = (ListView<NoDataInfo>) nodataTabContent.get("nodatalist");
                if (nodataList != null) {
                    nodataList.setDefaultModelObject(updatedNoDataList);
                }

                // Re-process WLAN User Data
                wlanUserDataHandler wlanHandler = new wlanUserDataHandler();
                List<wlanUserData> updatedWlanData = wlanHandler.handleWlanUserData(updatedRoamData, updatedCsvData);
                if (!updatedWlanData.isEmpty()) {
                    WlanUserDataDao wlanDao = new WlanUserDataDao("db.properties");
                    List<wlanUserData> existingDbRecords = wlanDao.getAllWlanUserData();
                    Map<String, wlanUserData> mergedMap = new HashMap<>();
                    for (wlanUserData user : updatedWlanData) {
                        String key = user.getSrcUser() != null ? user.getSrcUser() : "";
                        if (!key.isEmpty()) {
                            mergedMap.put(key, user);
                        }
                    }
                    for (wlanUserData user : existingDbRecords) {
                        String key = user.getSrcUser() != null ? user.getSrcUser() : "";
                        if (key.isEmpty()) {
                            continue;
                        }
                        if (!mergedMap.containsKey(key)) {
                            mergedMap.put(key, user);
                        } else {
                            wlanUserData mergedUser = mergedMap.get(key);
                            if (mergedUser.getBlacklistStatus() == null && user.getBlacklistStatus() != null) {
                                mergedUser.setBlacklistStatus(user.getBlacklistStatus());
                            }
                            if (mergedUser.getBlacklistRemovalStatus() == null && user.getBlacklistRemovalStatus() != null) {
                                mergedUser.setBlacklistRemovalStatus(user.getBlacklistRemovalStatus());
                            }
                            if (!mergedUser.isRemovalRequested() && user.isRemovalRequested()) {
                                mergedUser.setRemovalRequested(true);
                                mergedUser.setRemovalRequestedAt(user.getRemovalRequestedAt());
                            }
                            if (mergedUser.getEmailNotificationStatus() == null && user.getEmailNotificationStatus() != null) {
                                mergedUser.setEmailNotificationStatus(user.getEmailNotificationStatus());
                            }
                            if (mergedUser.getEmailNotificationRecipient() == null && user.getEmailNotificationRecipient() != null) {
                                mergedUser.setEmailNotificationRecipient(user.getEmailNotificationRecipient());
                            }
                        }
                    }
                    updatedWlanData = new ArrayList<>(mergedMap.values());
                    Collections.sort(updatedWlanData, wlanUserData.getTimestampComparator());
                    logger.debug("Refreshed and sorted WLAN User Data: {} records", updatedWlanData.size());
                    logWlanData(updatedWlanData); // Log summary of new data
                }

                // Update WLAN list
                @SuppressWarnings("unchecked")
                ListView<wlanUserData> wlanList = (ListView<wlanUserData>) wlanTabContent.get("wlanlist");
                if (wlanList != null) {
                    wlanList.setDefaultModelObject(updatedWlanData);
                }

                // Update Netflow list
                @SuppressWarnings("unchecked")
                ListView<RoamDataModel> datalist = (ListView<RoamDataModel>) netflowTabContent.get("datalist");
                if (datalist != null) {
                    datalist.setDefaultModelObject(updatedRoamData);
                }

                // Update badge counts
                wlanCountBadge.setDefaultModelObject(String.valueOf(updatedWlanData.size()));
                csvCountBadge.setDefaultModelObject(String.valueOf(updatedCsvData != null ? updatedCsvData.size() : 0));
                nodataCountBadge.setDefaultModelObject(String.valueOf(updatedNoDataList.size()));
                netflowCountBadge.setDefaultModelObject(String.valueOf(updatedRoamData.size()));

                // Add the tab containers to the target to refresh the lists
                target.add(wlanTabContent);
                target.add(csvTabContent);
                target.add(nodataTabContent);
                target.add(netflowTabContent);
                logger.info("Data refresh complete.");

            } catch (Exception e) {
                logger.error("Error during data refresh: {}", e.getMessage(), e);
                // Optionally show an error message to the user
                target.appendJavaScript("alert('Error refreshing data. Please check logs.');");
            }
        }
    };
    dataForm.add(reloadButton);

    // Add "Add MACs to Blacklist" button
    AjaxLink<Void> addToBlacklistButton = new AjaxLink<Void>("addToBlacklistButton") {
        private static final long serialVersionUID = 1L;

        @Override
        public void onClick(AjaxRequestTarget target) {
            logger.info("Add to blacklist button clicked");
            
            try {
                // Get status for each MAC address
                Map<String, String> macStatusMap = getWlanController().updateArubaBlacklistsWithStatus();
                
                if (macStatusMap.isEmpty()) {
                    warn("No MAC addresses found to add to blacklist");
                    target.add(feedbackPanel);
                    return;
                }
                
                // Get the current wlanUserData list from the list view (now in wlanTabContent)
                @SuppressWarnings("unchecked")
                ListView<wlanUserData> wlanListView = (ListView<wlanUserData>) wlanTabContent.get("wlanlist");
                if (wlanListView != null) {
                    @SuppressWarnings("unchecked")
                    List<wlanUserData> wlanUsers = (List<wlanUserData>) wlanListView.getDefaultModelObject();
                    
                    if (wlanUsers != null && !wlanUsers.isEmpty()) {
                        // If we have an existing wlanUserDataDao, use it to update blacklist status
                        WlanUserDataDao wlanUserDataDao = null;
                        try {
                            wlanUserDataDao = getWlanController().getWlanUserDataDao();
                        } catch (Exception e) {
                            logger.error("Failed to get WlanUserDataDao: {}", e.getMessage(), e);
                        }
                        
                        // If we couldn't get the DAO from the controller, create a new one
                        if (wlanUserDataDao == null) {
                            try {
                                wlanUserDataDao = new WlanUserDataDao("db.properties");
                            } catch (Exception e) {
                                logger.error("Failed to create WlanUserDataDao: {}", e.getMessage(), e);
                            }
                        }
                        
                        // Update the blacklist status for each wlanUserData
                        if (wlanUserDataDao != null) {
                            wlanUsers = wlanUserDataDao.updateBlacklistStatus(wlanUsers, macStatusMap);
                            logger.debug("Updated blacklist status for {} wlanUserData objects", wlanUsers.size());
                            
                            // Update the list view with the updated users
                            wlanListView.setDefaultModelObject(wlanUsers);
                            target.add(wlanTabContent); // Refresh the wlan tab content to show updated statuses
                        }
                    }
                }
                
                // Count success and failure
                long successCount = macStatusMap.values().stream().filter(s -> "success".equals(s)).count();
                long failureCount = macStatusMap.values().stream().filter(s -> "failure".equals(s)).count();
                
                if (failureCount == 0) {
                    info("Successfully added all " + successCount + " MAC addresses to blacklist");
                    logger.info("All MAC addresses added to blacklist successfully");
                } else if (successCount == 0) {
                    error("Failed to add any MAC addresses to blacklist. Check logs for details.");
                    logger.warn("Failed to add any MAC addresses to blacklist");
                } else {
                    warn("Added " + successCount + " MAC addresses to blacklist, " + failureCount + " failed. Check logs for details.");
                    logger.warn("Some MAC addresses failed to be added to blacklist");
                }
            } catch (Exception e) {
                error("Failed to update blacklist: " + e.getMessage());
                logger.error("Error updating blacklist: {}", e.getMessage(), e);
            }
            
            target.add(feedbackPanel);
        }
    };
    dataForm.add(addToBlacklistButton);
    
    // Add "Purge Blacklist" button
    AjaxLink<Void> purgeBlacklistButton = new AjaxLink<Void>("purgeBlacklistButton") {
        private static final long serialVersionUID = 1L;

        @Override
        public void onClick(AjaxRequestTarget target) {
            logger.info("Purge blacklist button clicked");
            
            try {
                // Use the new purgeAllControllerBlacklists method
                boolean purgeSuccess = getWlanController().purgeAllControllerBlacklists();
                
                if (purgeSuccess) {
                    info("Successfully purged blacklists on all controllers");
                    logger.info("Successfully purged all blacklists");
                } else {
                    error("Some errors occurred while purging blacklists. Check logs for details.");
                    logger.warn("Some controllers failed during blacklist purging");
                }
            } catch (Exception e) {
                error("Failed to purge blacklist: " + e.getMessage());
                logger.error("Error purging blacklist: {}", e.getMessage(), e);
            }
            
            target.add(feedbackPanel);
        }
    };
    dataForm.add(purgeBlacklistButton);

    // Add Clean MAC input field
    cleanMacInput = new TextField<String>("cleanMacInput", Model.of(""));
    cleanMacInput.setOutputMarkupId(true);
    dataForm.add(cleanMacInput);

    // Add "Remove MAC" button
    removeMacButton = new AjaxButton("removeMacButton") {
        private static final long serialVersionUID = 1L;

        @Override
        protected void onSubmit(AjaxRequestTarget target) {
            long startTime = System.currentTimeMillis();
            String macAddress = cleanMacInput.getModelObject();
            String sessionId = getSession().getId();
            
            logger.info("=== MAC REMOVAL REQUEST START === Session: {} | Input: '{}'", sessionId, macAddress);
            
            // Validate input
            if (StringUtils.isBlank(macAddress)) {
                logger.warn("MAC removal validation failed - empty input | Session: {}", sessionId);
                error("Please enter a MAC address to remove");
                target.add(feedbackPanel);
                return;
            }
            
            // Validate MAC address format
            if (!isValidMacAddress(macAddress)) {
                logger.warn("MAC removal validation failed - invalid format | Session: {} | Input: '{}'", sessionId, macAddress);
                error("Invalid MAC address format. Please use format: XX:XX:XX:XX:XX:XX");
                target.add(feedbackPanel);
                return;
            }
            
            String normalizedMac = macAddress.toUpperCase();
            logger.info("MAC removal validation passed | Session: {} | Normalized MAC: '{}'", sessionId, normalizedMac);
            
            try {
                logger.info("Initiating MAC removal process | Session: {} | Target MAC: '{}'", sessionId, normalizedMac);
                
                // Process MAC removal request
                Map<String, String> result = getWlanController().removeSpecificMacFromBlacklist(normalizedMac);
                
                long processingTime = System.currentTimeMillis() - startTime;
                
                if (result.containsKey("success")) {
                    logger.info("MAC removal SUCCESS | Session: {} | MAC: '{}' | Processing time: {}ms", 
                        sessionId, normalizedMac, processingTime);
                    info("Successfully processed removal request for MAC: " + macAddress);
                    cleanMacInput.setModelObject(""); // Clear input
                } else if (result.containsKey("not_found")) {
                    logger.warn("MAC removal FAILED - not found in database | Session: {} | MAC: '{}' | Processing time: {}ms", 
                        sessionId, normalizedMac, processingTime);
                    warn("MAC address " + macAddress + " not found in database");
                } else if (result.containsKey("error")) {
                    logger.error("MAC removal FAILED - error occurred | Session: {} | MAC: '{}' | Error: '{}' | Processing time: {}ms", 
                        sessionId, normalizedMac, result.get("error"), processingTime);
                    error("Failed to process removal request: " + result.get("error"));
                } else {
                    logger.error("MAC removal FAILED - unexpected result | Session: {} | MAC: '{}' | Result: {} | Processing time: {}ms", 
                        sessionId, normalizedMac, result, processingTime);
                    error("Unexpected result from removal request");
                }
                
                logger.info("=== MAC REMOVAL REQUEST END === Session: {} | MAC: '{}' | Total time: {}ms", 
                    sessionId, normalizedMac, processingTime);
                
            } catch (Exception e) {
                long processingTime = System.currentTimeMillis() - startTime;
                logger.error("MAC removal EXCEPTION | Session: {} | MAC: '{}' | Exception: '{}' | Processing time: {}ms", 
                    sessionId, normalizedMac, e.getMessage(), processingTime, e);
                error("Error processing MAC removal: " + e.getMessage());
            }
            
            target.add(feedbackPanel);
            target.add(cleanMacInput);
        }
    };
    dataForm.add(removeMacButton);

    // Add AutoUpdateJob status and controls
    addAutoUpdateJobControls(dataForm);

    add(webMarkupContainer.setEscapeModelStrings(false));



    // Initialize WlanController for blacklist operations
    try {
        wlanController = new WlanController();
        logger.info("WlanController initialized successfully");
    } catch (Exception e) {
        logger.error("Failed to initialize WlanController: {}", e.getMessage(), e);
    }
  }

	private static ListView<RoamDataModel> datalistview(String markupid, List<RoamDataModel> data) {
		logger.debug("Creating datalistview with {} records", data.size());
		return new ListView<RoamDataModel>(markupid, data) {
			@Override
			protected void populateItem(ListItem<RoamDataModel> listItem) {
				RoamDataModel model = listItem.getModelObject();
				logger.trace("Populating roam data item for user: {}", model.getU_id());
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
				//listItem.add(edt);
				listItem.add(reason);
				//listItem.add(lk_state);
				//listItem.add(flow);
				listItem.add(wlan_user);
				listItem.add(ldt);
				listItem.add(log);
			}
		};


	}
	//ncloud-csvdata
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
				String logTime = model.getLogTime() != null ? model.getLogTime() : "";
				String event = model.getEvent() != null ? model.getEvent() : "";
				
				// Use netflow lk_reason as fallback when event is empty
				if (StringUtils.isEmpty(event) && StringUtils.isNotEmpty(model.getNetflowReason())) {
					event = "[Netflow] " + model.getNetflowReason();
					logger.debug("Using netflow reason as event fallback: {}", event);
				}
				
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
			}
		};
	}
	
	//no-data-list (when NCloud API returns no data)
	private static ListView<NoDataInfo> nodatalistview(String markupid, List<NoDataInfo> data) {
		logger.debug("Creating nodatalistview with {} records", data.size());
		return new ListView<NoDataInfo>(markupid, data) {
			@Override
			protected void populateItem(ListItem<NoDataInfo> listItem) {
				NoDataInfo noData = listItem.getModelObject();
				
				// Create message
				String message = String.format("No NCloud data found for srcip: %s (reason: %s, time: %s - %s)", 
						noData.getSrcIp(), 
						noData.getLkReason() != null ? noData.getLkReason() : "N/A",
						noData.getStartTime() != null ? noData.getStartTime() : "N/A",
						noData.getEndTime() != null ? noData.getEndTime() : "N/A");
				
				Label messageLabel = new Label("noDataMessage", message);
				listItem.add(messageLabel);
				
				// Add existing IPS records list
				ListView<NoDataInfo.IpsRecord> existingRecordsList = new ListView<NoDataInfo.IpsRecord>(
						"existingRecords", noData.getExistingRecords()) {
					@Override
					protected void populateItem(ListItem<NoDataInfo.IpsRecord> recordItem) {
						NoDataInfo.IpsRecord record = recordItem.getModelObject();
						
						recordItem.add(new Label("existingSrcIp", record.getSrcIp() != null ? record.getSrcIp() : ""));
						recordItem.add(new Label("existingDstIp", record.getDstIp() != null ? record.getDstIp() : ""));
						recordItem.add(new Label("existingEvent", record.getEvent() != null ? record.getEvent() : ""));
						recordItem.add(new Label("existingLogTime", record.getLogTime() != null ? record.getLogTime() : ""));
						recordItem.add(new Label("existingSrcUser", record.getSrcUser() != null ? record.getSrcUser() : ""));
						
						// Add blacklist-specific fields (only visible for blacklist records)
						WebMarkupContainer macAddressField = new WebMarkupContainer("macAddressField");
						macAddressField.setVisible(record.isBlacklistRecord() && record.getMacAddress() != null);
						macAddressField.add(new Label("existingMacAddress", record.getMacAddress() != null ? record.getMacAddress() : ""));
						recordItem.add(macAddressField);
						
						WebMarkupContainer blacklistStatusField = new WebMarkupContainer("blacklistStatusField");
						blacklistStatusField.setVisible(record.isBlacklistRecord() && record.getBlacklistStatus() != null);
						blacklistStatusField.add(new Label("existingBlacklistStatus", record.getBlacklistStatus() != null ? record.getBlacklistStatus() : ""));
						recordItem.add(blacklistStatusField);
					}
				};
				
				listItem.add(existingRecordsList);
				
				// Add a label to show when there are no existing records
				Label noExistingLabel = new Label("noExistingRecords", 
						noData.hasExistingRecords() ? "" : "No related NCloud data and existing IPS records found.");
				noExistingLabel.setVisible(!noData.hasExistingRecords());
				listItem.add(noExistingLabel);
			}
		};
	}
	//wlan-user-data
	private ListView<wlanUserData> wlanlistview(String markupid, List<wlanUserData> data) {
		logger.debug("Creating wlanlistview with {} records", data.size());
		return new ListView<wlanUserData>(markupid, data) {
			@Override
			protected void populateItem(ListItem<wlanUserData> listItem) {
				wlanUserData model = listItem.getModelObject();
				logger.trace("Populating wlan user data item");
				
				// Create labels with proper encoding
				Label srcUser = new Label("srcUser", model.getSrcUser() != null ? model.getSrcUser() : "");
				//Label dstUser = new Label("dstUser", model.getDstUser() != null ? model.getDstUser() : "");
				
				Label macAddress = new Label("macAddress", model.getMacAddress() != null ? model.getMacAddress() : "");

				// Enhanced MAC status display including removal status
				String addStatus = model.getBlacklistStatus();
				String removalStatus = model.getBlacklistRemovalStatus();
				boolean isRemovalRequested = model.isRemovalRequested();

				String displayStatus = "";
				String cssClass = "value mac-status";

				if (isRemovalRequested) {
					if ("success".equals(removalStatus)) {
						displayStatus = "Removed";
						cssClass += " removed";
					} else if ("success".equals(addStatus)) {
						displayStatus = "Still in blacklist";
						cssClass += " success";
					} else {
						displayStatus = "Not in blacklist";
						cssClass += " failure";
					}
				} else if (addStatus != null) {
					displayStatus = addStatus;
					if ("success".equals(addStatus)) {
						cssClass += " success";
					} else if ("failure".equals(addStatus)) {
						cssClass += " failure";
					} else if ("pending".equals(addStatus)) {
						cssClass += " pending";
					}
				} else {
					displayStatus = "Status Unknown";
					cssClass += " pending";
				}

				Label macStatus = new Label("macStatus", displayStatus);
				macStatus.add(AttributeModifier.replace("class", cssClass));

				String emailStatus = model.getEmailNotificationStatus();
				String emailRecipient = model.getEmailNotificationRecipient();
				String emailStatusText;
				if ("sent".equals(emailStatus)) {
					emailStatusText = "Email: Sent";
					if (StringUtils.isNotBlank(emailRecipient)) {
						emailStatusText += " (" + emailRecipient + ")";
					}
				} else if ("failed".equals(emailStatus)) {
					emailStatusText = "Email: Failed";
				} else if (StringUtils.isNotBlank(emailStatus)) {
					emailStatusText = "Email: " + emailStatus;
				} else {
					emailStatusText = "Email: Not sent";
				}
				Label emailStatusLabel = new Label("emailStatus", emailStatusText);



				// Create event list HTML
				StringBuilder eventsHtml = new StringBuilder("<ul class=\"event-list\">");
				List<String> formattedEvents = model.getFormattedEventTimeList();
				
				if (formattedEvents.isEmpty()) {
					eventsHtml.append("<li>No events recorded</li>");
				} else {
					for (String eventWithTime : formattedEvents) {
						eventsHtml.append("<li>").append(eventWithTime).append("</li>");
					}
				}
				eventsHtml.append("</ul>");
				
				Label event = new Label("event", eventsHtml.toString());
				event.setEscapeModelStrings(false);
				
				// Parse JSON responses and extract truename and edu_no
				try {
					String srcUserInfoText = "";
					String dstUserInfoText = "";
					
					// Handle source user info with improved error handling
					if (model.getSrcUser() != null && !model.getSrcUser().isEmpty()) {
						if (model.getSrcUserInfo() != null && !model.getSrcUserInfo().isEmpty()) {
							try {
								JSONObject srcInfo = new JSONObject(model.getSrcUserInfo());
								String srcTruename = srcInfo.optString("truename", "");
								String srcEduNo = srcInfo.optString("edu_no", "");
								
								if (srcTruename.isEmpty()) {
									// If truename is empty, show error message
									srcUserInfoText = String.format("Error processing user info for: %s", model.getSrcUser());
									logger.warn("Empty truename received for user {}", model.getSrcUser());
								} else {
								// Get school info for source user
								if (!srcEduNo.isEmpty()) {
									List<eduoid> srcSchools = utils.initSchoolInfo(srcEduNo);
									if (!srcSchools.isEmpty()) {
										eduoid school = srcSchools.get(0);
										String srcSchoolInfo = String.format("%s (%s)", 
											school.getSchoolname(), 
											school.getCounty());
										srcUserInfoText = String.format("%s - %s", srcTruename, srcSchoolInfo);
									} else {
										srcUserInfoText = String.format("%s - (No school information available)", srcTruename);
									}
								} else {
									srcUserInfoText = srcTruename;
									}
								}
								
								logger.info("Processed source user info for: {}: {}", model.getSrcUser(), srcUserInfoText);
							} catch (Exception e) {
								logger.error("Error processing source user info for: {}// {}", model.getSrcUser(), e.getMessage());
								srcUserInfoText = String.format("Error processing user info for: %s", model.getSrcUser());
							}
						} else {
							srcUserInfoText = String.format("No user info found for %s", model.getSrcUser());
							logger.info("No user info available for source user: {}", model.getSrcUser());
						}
					} else {
						srcUserInfoText = "No source user specified";
						logger.info("No source user specified in the model");
					}
					
					// Handle destination user info
					if (model.getDstUser() != null && !model.getDstUser().isEmpty()) {
						if (model.getDstUserInfo() != null && !model.getDstUserInfo().isEmpty()) {
							try {
								JSONObject dstInfo = new JSONObject(model.getDstUserInfo());
								String dstTruename = dstInfo.optString("truename", "");
								String dstEduNo = dstInfo.optString("edu_no", "");
								
								// Get school info for destination user
								if (!dstEduNo.isEmpty()) {
									List<eduoid> dstSchools = utils.initSchoolInfo(dstEduNo);
									if (!dstSchools.isEmpty()) {
										eduoid school = dstSchools.get(0);
										String dstSchoolInfo = String.format("%s (%s)", 
											school.getSchoolname(), 
											school.getCounty());
										dstUserInfoText = String.format("%s - %s", dstTruename, dstSchoolInfo);
									} else {
										dstUserInfoText = String.format("%s - (No school information available)", dstTruename);
									}
								} else {
									dstUserInfoText = dstTruename;
								}
								
								logger.info("Processed destination user info for {}: {}", model.getDstUser(), dstUserInfoText);
							} catch (Exception e) {
								logger.error("Error processing destination user info for {}: {}", model.getDstUser(), e.getMessage());
								dstUserInfoText = String.format("Error processing user info for %s", model.getDstUser());
							}
						} else {
							dstUserInfoText = String.format("No user info found for %s", model.getDstUser());
							logger.info("No user info available for destination user: {}", model.getDstUser());
						}
					}
					
					// Create and configure labels
					Label srcUserInfo = new Label("srcUserInfo", srcUserInfoText);
					//Label dstUserInfo = new Label("dstUserInfo", dstUserInfoText);
					
					// Set encoding for the labels
					srcUserInfo.setEscapeModelStrings(false);
					//dstUserInfo.setEscapeModelStrings(false);
					
					listItem.add(srcUserInfo);
					//listItem.add(dstUserInfo);
					
					logger.info("Rendered user info - src: {}", srcUserInfoText);
				} catch (Exception e) {
					logger.error("Error in wlanlistview: {}", e.getMessage(), e);
					listItem.add(new Label("srcUserInfo", "Error processing user information"));
					//listItem.add(new Label("dstUserInfo", "Error processing user information"));
				}
				
				listItem.add(srcUser);
				//listItem.add(dstUser);
				listItem.add(macAddress); // Add the MAC address label
				listItem.add(macStatus);  // Add the MAC status label
				listItem.add(emailStatusLabel);
				listItem.add(event);

                AjaxLink<Void> sendEmailButton = new AjaxLink<Void>("sendEmailButton") {
                    private static final long serialVersionUID = 1L;
                    @Override
                    public void onClick(AjaxRequestTarget target) {
                        String username = model.getSrcUser();
                        logger.info("Send email button clicked for user: {}", username);
                        
                        try {
                            EmailService emailService = new EmailService("email.properties");
                            if (emailService.isReady()) {
                                EmailResult result = emailService.sendEmail(model);
                                
                                if (result.isSuccess()) {
                                    if (result.isSentToUser()) {
                                        // Email sent to user's account
                                        info("✅ Email sent successfully to user account: " + result.getRecipientAddress());
                                        logger.info("Email sent to user account {} for user {}", 
                                            result.getRecipientAddress(), username);
                                    } else {
                                        // Email sent to admin because user has no registered email
                                        warn("⚠️ Email sent to system administrator (nc.net@tc.edu.tw) - User " + username + " has no registered email");
                                        logger.warn("Email sent to admin nc.net@tc.edu.tw for user {} (no user email found)", username);
                                    }
                                } else {
                                    // Email failed to send
                                    error("❌ Failed to send email for user " + username + ": " + 
                                        (result.getErrorMessage() != null ? result.getErrorMessage() : "Unknown error"));
                                    logger.error("Failed to send email for user {}: {}", 
                                        username, result.getErrorMessage());
                                }
                            } else {
                                error("Email service is not configured. Please check email.properties.");
                                logger.error("Email service not ready when attempting to send email for user {}", username);
                            }
                        } catch (Exception e) {
                            logger.error("Error sending email for user {}: {}", username, e.getMessage(), e);
                            error("❌ An unexpected error occurred while sending the email: " + e.getMessage());
                        }
                        target.add(feedbackPanel);
                    }
                };
                listItem.add(sendEmailButton);
                sendEmailButton.setVisible(StringUtils.isNotBlank(model.getSrcUser()));
			}
		};
	}

	/**
     * Simple logging method to capture basic wlan user statistics
     */
    private void logWlanData(List<wlanUserData> users) {
        if (users == null || users.isEmpty()) {
            logger.warn("WLAN Data Summary: No users found");
            return;
        }
        
        logger.info("WLAN Data Summary: {} users found", users.size());
        
        int eventCount = 0;
        StringBuilder userSummary = new StringBuilder("WLAN Users: ");
        for (int i = 0; i < Math.min(users.size(), 5); i++) {
            wlanUserData user = users.get(i);
            eventCount += user.getEventTimeMap().size();
            userSummary.append(user.getSrcUser() != null ? user.getSrcUser() : "[null]")
                      .append("(").append(user.getEventTimeMap().size()).append(" events)");
            if (i < Math.min(users.size(), 5) - 1) {
                userSummary.append(", ");
            }
        }
        
        if (users.size() > 5) {
            userSummary.append(", and ").append(users.size() - 5).append(" more");
        }
        
        logger.info("WLAN Data Summary: {} total events found", eventCount);
        logger.info(userSummary.toString());
    }

    /*
     * DISABLED: Email functionality temporarily disabled
     *
    private void addNotificationButtons(StatelessForm<RoamDataModel> dataForm, List<wlanUserData> wlanUserDataList, wlanUserDataHandler wlanHandler) {
        // Implementation of addNotificationButtons method
    }
    */
    
    // Placeholder for the disabled addNotificationButtons method
    private void addNotificationButtons(StatelessForm<RoamDataModel> dataForm, List<wlanUserData> wlanUserDataList, wlanUserDataHandler wlanHandler) {
        // Method temporarily disabled - email functionality removed
        logger.info("Email notification buttons disabled");
    }

    /**
     * Gets the WlanController instance, initializing it if necessary.
     * This lazy initialization approach helps with serialization issues.
     * 
     * @return The WlanController instance
     */
    private WlanController getWlanController() {
        if (wlanController == null) {
            try {
                wlanController = new WlanController();
                logger.info("WlanController initialized successfully");
            } catch (Exception e) {
                logger.error("Failed to initialize WlanController: {}", e.getMessage(), e);
            }
        }
        return wlanController;
    }

    /**
     * Custom deserialization logic to ensure transient fields are properly reinitialized.
     * 
     * @param in The ObjectInputStream to read from
     * @throws IOException If an I/O error occurs
     * @throws ClassNotFoundException If the class of a serialized object cannot be found
     */
    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        // The wlanController field is transient, so it will be null after deserialization
        // No need to initialize it here as it's lazily initialized in getWlanController()
        logger.info("HomePage deserialized - wlanController will be initialized when needed");
    }

    /**
     * Validates MAC address format (XX:XX:XX:XX:XX:XX)
     */
    private boolean isValidMacAddress(String macAddress) {
        if (macAddress == null) return false;
        String pattern = "^([0-9A-Fa-f]{2}[:-]){5}([0-9A-Fa-f]{2})$";
        return macAddress.matches(pattern);
    }

    /**
     * Updates the visibility and CSS classes of tab contents based on the active tab
     */
    private void updateTabVisibility() {
        // Set visibility based on active tab
        wlanTabContent.setVisible("wlan".equals(activeTab));
        csvTabContent.setVisible("csv".equals(activeTab));
        nodataTabContent.setVisible("nodata".equals(activeTab));
        netflowTabContent.setVisible("netflow".equals(activeTab));

        // Add or remove 'active' CSS class
        wlanTabContent.add(AttributeModifier.replace("class",
            "wlan".equals(activeTab) ? "tab-content active" : "tab-content"));
        csvTabContent.add(AttributeModifier.replace("class",
            "csv".equals(activeTab) ? "tab-content active" : "tab-content"));
        nodataTabContent.add(AttributeModifier.replace("class",
            "nodata".equals(activeTab) ? "tab-content active" : "tab-content"));
        netflowTabContent.add(AttributeModifier.replace("class",
            "netflow".equals(activeTab) ? "tab-content active" : "tab-content"));

        logger.debug("Updated tab visibility - active tab: {}", activeTab);
    }

    /**
     * Adds AJAX links for tab switching
     */
    private void addTabLinks(StatelessForm<RoamDataModel> dataForm) {
        // WLAN Tab Link
        AjaxLink<Void> wlanTabLink = new AjaxLink<Void>("wlanTabLink") {
            private static final long serialVersionUID = 1L;

            @Override
            public void onClick(AjaxRequestTarget target) {
                activeTab = "wlan";
                updateTabVisibility();
                target.add(wlanTabContent);
                target.add(csvTabContent);
                target.add(nodataTabContent);
                target.add(netflowTabContent);
                logger.info("Switched to WLAN tab");
            }

            @Override
            protected void onComponentTag(org.apache.wicket.markup.ComponentTag tag) {
                super.onComponentTag(tag);
                if ("wlan".equals(activeTab)) {
                    tag.put("class", "tab-button active");
                } else {
                    tag.put("class", "tab-button");
                }
            }
        };
        wlanTabLink.setOutputMarkupId(true);
        dataForm.add(wlanTabLink);

        // CSV Tab Link
        AjaxLink<Void> csvTabLink = new AjaxLink<Void>("csvTabLink") {
            private static final long serialVersionUID = 1L;

            @Override
            public void onClick(AjaxRequestTarget target) {
                activeTab = "csv";
                updateTabVisibility();
                target.add(wlanTabContent);
                target.add(csvTabContent);
                target.add(nodataTabContent);
                target.add(netflowTabContent);
                logger.info("Switched to CSV tab");
            }

            @Override
            protected void onComponentTag(org.apache.wicket.markup.ComponentTag tag) {
                super.onComponentTag(tag);
                if ("csv".equals(activeTab)) {
                    tag.put("class", "tab-button active");
                } else {
                    tag.put("class", "tab-button");
                }
            }
        };
        csvTabLink.setOutputMarkupId(true);
        dataForm.add(csvTabLink);

        // No-Data Tab Link
        AjaxLink<Void> nodataTabLink = new AjaxLink<Void>("nodataTabLink") {
            private static final long serialVersionUID = 1L;

            @Override
            public void onClick(AjaxRequestTarget target) {
                activeTab = "nodata";
                updateTabVisibility();
                target.add(wlanTabContent);
                target.add(csvTabContent);
                target.add(nodataTabContent);
                target.add(netflowTabContent);
                logger.info("Switched to No-Data tab");
            }

            @Override
            protected void onComponentTag(org.apache.wicket.markup.ComponentTag tag) {
                super.onComponentTag(tag);
                if ("nodata".equals(activeTab)) {
                    tag.put("class", "tab-button active");
                } else {
                    tag.put("class", "tab-button");
                }
            }
        };
        nodataTabLink.setOutputMarkupId(true);
        dataForm.add(nodataTabLink);

        // Netflow Tab Link
        AjaxLink<Void> netflowTabLink = new AjaxLink<Void>("netflowTabLink") {
            private static final long serialVersionUID = 1L;

            @Override
            public void onClick(AjaxRequestTarget target) {
                activeTab = "netflow";
                updateTabVisibility();
                target.add(wlanTabContent);
                target.add(csvTabContent);
                target.add(nodataTabContent);
                target.add(netflowTabContent);
                logger.info("Switched to Netflow tab");
            }

            @Override
            protected void onComponentTag(org.apache.wicket.markup.ComponentTag tag) {
                super.onComponentTag(tag);
                if ("netflow".equals(activeTab)) {
                    tag.put("class", "tab-button active");
                } else {
                    tag.put("class", "tab-button");
                }
            }
        };
        netflowTabLink.setOutputMarkupId(true);
        dataForm.add(netflowTabLink);

        logger.info("Added tab navigation links");
    }

    /**
     * Adds AutoUpdateJob status display and control buttons to the form
     */
    private void addAutoUpdateJobControls(StatelessForm<RoamDataModel> dataForm) {
        try {
            // Get the AutoUpdateJob instance from the WicketApplication
            WicketApplication app = (WicketApplication) getApplication();
            AutoUpdateJob autoUpdateJob = app.getAutoUpdateJob();
            
            // Add status label
            Label autoUpdateStatus = new Label("autoUpdateStatus", () -> {
                if (autoUpdateJob == null) {
                    return "AutoUpdate Service: Status unavailable";
                }

                String status;
                if (autoUpdateJob.isExecuting()) {
                    status = "EXECUTING NOW";
                } else if (autoUpdateJob.isRunning()) {
                    status = "RUNNING (Scheduled)";
                } else {
                    status = "STOPPED";
                }
                return "AutoUpdate Service: " + status + " (every " + autoUpdateJob.getUpdateIntervalHours() + " hour(s))";
            });
            autoUpdateStatus.setOutputMarkupId(true);
            dataForm.add(autoUpdateStatus);
            
            // Add manual execution button
            AjaxLink<Void> executeNowButton = new AjaxLink<Void>("executeNowButton") {
                private static final long serialVersionUID = 1L;

                @Override
                public void onClick(AjaxRequestTarget target) {
                    logger.info("Manual AutoUpdate execution requested via web interface");
                    
                    try {
                        if (autoUpdateJob != null) {
                            autoUpdateJob.executeNow();
                            info("Manual AutoUpdate job executed successfully. Check logs for details.");
                        } else {
                            warn("AutoUpdate service is not available");
                        }
                    } catch (Exception e) {
                        error("Failed to execute manual AutoUpdate: " + e.getMessage());
                        logger.error("Error in manual AutoUpdate execution: {}", e.getMessage(), e);
                    }
                    
                    target.add(feedbackPanel);
                    target.add(autoUpdateStatus); // Refresh status
                }
            };
            dataForm.add(executeNowButton);
            
            // Add service restart button (stop and start)
            AjaxLink<Void> restartServiceButton = new AjaxLink<Void>("restartServiceButton") {
                private static final long serialVersionUID = 1L;

                @Override
                public void onClick(AjaxRequestTarget target) {
                    logger.info("AutoUpdate service restart requested via web interface");
                    
                    try {
                        if (autoUpdateJob != null) {
                            // Stop the service
                            autoUpdateJob.stopService();
                            
                            // Wait a moment
                            Thread.sleep(1000);
                            
                            // Start the service again
                            autoUpdateJob.startService();
                            
                            info("AutoUpdate service restarted successfully");
                            logger.info("AutoUpdate service restarted successfully via web interface");
                        } else {
                            warn("AutoUpdate service is not available");
                        }
                    } catch (Exception e) {
                        error("Failed to restart AutoUpdate service: " + e.getMessage());
                        logger.error("Error restarting AutoUpdate service: {}", e.getMessage(), e);
                    }
                    
                    target.add(feedbackPanel);
                    target.add(autoUpdateStatus); // Refresh status
                }
            };
            dataForm.add(restartServiceButton);
            
            logger.info("AutoUpdateJob controls added to HomePage");
            
        } catch (Exception e) {
            logger.error("Failed to add AutoUpdateJob controls: {}", e.getMessage(), e);
            
            // Add fallback labels if there's an error
            dataForm.add(new Label("autoUpdateStatus", "AutoUpdate Service: Status unavailable"));
            dataForm.add(new AjaxLink<Void>("executeNowButton") {
                private static final long serialVersionUID = 1L;
                @Override
                public void onClick(AjaxRequestTarget target) {
                    error("AutoUpdate controls are not available");
                    target.add(feedbackPanel);
                }
            });
            dataForm.add(new AjaxLink<Void>("restartServiceButton") {
                private static final long serialVersionUID = 1L;
                @Override
                public void onClick(AjaxRequestTarget target) {
                    error("AutoUpdate controls are not available");
                    target.add(feedbackPanel);
                }
            });
        }
    }

}
