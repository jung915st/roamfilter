package com.mycom;

import static com.mycom.DataPage.createListView;
import com.mycom.process.CsvModel;
import com.mycom.model.NetflowData;
import com.mycom.process.DataHandler;
import com.mycom.utils.eduoid;
import com.mycom.utils.utils;

import com.mycom.process.wlanUserData;
import com.mycom.services.wlanUserDataHandler;
import com.mycom.controllers.WlanController;
import com.mycom.dao.WlanUserDataDao;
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
import org.apache.wicket.model.Model;
import org.apache.wicket.feedback.FeedbackMessage;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.AttributeModifier;
// import com.mycom.services.EmailService; // Disabled: Email functionality temporarily removed
import java.io.IOException;
import java.io.ObjectInputStream;
import com.mycom.services.DataReloadService;
import com.mycom.utils.DataCache;

@MountPath("/home")
public class HomePage extends BasePage {
	private static final long serialVersionUID = 1L;
	private static final Logger logger = org.slf4j.LoggerFactory.getLogger(HomePage.class);
	// HomePage implements a tabbed interface with URL hash-based navigation
	private Label htmLabel;
	private WebMarkupContainer webMarkupContainer;
	private WebMarkupContainer loadingOverlay;
	private StatelessForm<NetflowData> dataForm;
    private transient WlanController wlanController;
    private FeedbackPanel feedbackPanel;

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

    // Add loading overlay, initially hidden
    loadingOverlay = new WebMarkupContainer("loadingOverlay");
    loadingOverlay.setOutputMarkupPlaceholderTag(true);
    loadingOverlay.setVisible(false);
    webMarkupContainer.add(loadingOverlay);

    // Load all data needed for all tabs, using cache when available
    // This happens ONCE during initial page load
    // Later tab switching will use this already-loaded data
    logger.info("Initial page load - loading data for all tabs (will use cache if available)");
    
    // === DATA LOADING STRATEGY ===
    // 1. Try to get from DataCache first
    // 2. If cache miss, load from data source
    // 3. Store new data in cache for future use
    // 4. All three data sets (WLAN, Netflow, CSV) are loaded at once
    //    regardless of which tab is initially active

    // 1. Fetch Netflow data (for Netflow tab)
    List<NetflowData> dataModel = loadRoamData();
    logger.info("Retrieved {} roam data records for Netflow tab", dataModel.size());
    
    // 2. Get CSV data (for CSV tab)
    DataHandler handler = new DataHandler();
    List<CsvModel> csvModel = loadCsvData(handler);
    logger.info("Retrieved {} CSV records for CSV tab", csvModel != null ? csvModel.size() : 0);
    
    // 3. Process WLAN user data (for WLAN tab)
    List<wlanUserData> wlanUserDataList = loadWlanUserData(dataModel, csvModel);
    logger.info("Retrieved {} WLAN user records for WLAN tab", wlanUserDataList.size());
    
    // Create form and add components
    dataForm = new StatelessForm<NetflowData>("dataForm");
    dataForm.setOutputMarkupId(true);
    
    // Add feedback panel
    feedbackPanel = new FeedbackPanel("feedbackPanel");
    feedbackPanel.setOutputMarkupId(true);
    dataForm.add(feedbackPanel);

    // Get CSV data from the API
    List<CsvModel> csvModelFromApi = null;
    try {
      logger.info("Starting CSV data retrieval process");
      csvModelFromApi = handler.getCsvData();
      if (csvModelFromApi == null || csvModelFromApi.isEmpty()) {
        logger.error("CSV data is empty");
        csvModelFromApi = Collections.emptyList();
      } else {
        logger.debug("Retrieved {} CSV records", csvModelFromApi.size());
        
        // Log the first few CSV records for debugging
        int recordsToLog = Math.min(csvModelFromApi.size(), 5);
        for (int i = 0; i < recordsToLog; i++) {
          CsvModel record = csvModelFromApi.get(i);
          logger.info("CSV record {}: src_user={}, src_ip={}, dst_ip={}, time={}, event={}", 
              i+1, record.getSrc_user(), record.getSrcIp(), record.getDstIp(), 
              record.getLogTime(), record.getEvent());
        }
      }
    } catch (Exception e) {
      logger.error("Error getting CSV data", e);
      csvModelFromApi = Collections.emptyList();
    }

    // Process WLAN user data
    wlanUserDataHandler wlanHandler = new wlanUserDataHandler();
    List<wlanUserData> wlanUserDataListFromApi = Collections.emptyList();
    try {
      logger.info("Starting wlan user data processing");
      wlanUserDataListFromApi = wlanHandler.handleWlanUserData(dataModel, csvModelFromApi);
      
      // Sort the wlanUserData list by timestamp (latest first)
      if (!wlanUserDataListFromApi.isEmpty()) {
        logger.debug("Sorting {} wlan user records by timestamp (latest first)", wlanUserDataListFromApi.size());
        Collections.sort(wlanUserDataListFromApi, wlanUserData.getTimestampComparator());
        
        // Log the first few WLAN user records for debugging
        int recordsToLog = Math.min(wlanUserDataListFromApi.size(), 5);
        for (int i = 0; i < recordsToLog; i++) {
          wlanUserData user = wlanUserDataListFromApi.get(i);
          logger.info("WLAN user {}: srcUser={}, latest timestamp={}, event count={}", 
              i+1, user.getSrcUser(), user.getEarliestTimestamp(), user.getEventTimeMap().size());
        }
      }
      
      logger.info("Successfully processed wlan user data: {} records", wlanUserDataListFromApi.size());
      
      // Log some basic statistics for debugging purposes
      logWlanData(wlanUserDataListFromApi);
    } catch (Exception e) {
      logger.error("Error processing WLAN User data: {}", e.getMessage(), e);
    }
    
    // Add ListView components for all three tabs to handle tab content switching
    // wlanlist goes in dataForm (inside the form in WLAN tab)
    dataForm.add(wlanlistview("wlanlist", wlanUserDataListFromApi));
    // datalist and csvlist go in webMarkupContainer (outside the form in their respective tabs)
    webMarkupContainer.add(datalistview("datalist", dataModel));
    webMarkupContainer.add(csvlistview("csvlist", csvModelFromApi));

    // Add email notification button
    // DISABLED: Email functionality temporarily disabled
    // addNotificationButtons(dataForm, wlanUserDataListFromApi, wlanHandler);

    // Add the reload button
    AjaxLink<Void> reloadButton = new AjaxLink<Void>("reloadButton") {
        private static final long serialVersionUID = 1L;

        @Override
        public void onClick(AjaxRequestTarget target) {
            logger.info("Manual reload button clicked - this is the ONLY time data is freshly loaded after initial page load");
            
            // Show loading overlay
            showLoadingOverlay(target);
            
            try {
                // Clear all caches to ensure fresh data
                DataCache.getInstance().clearAllCaches();
                logger.debug("Cleared all data caches to ensure fresh data is loaded");
                
                // Re-fetch RoamData for netflow tab (forced fresh load)
                List<NetflowData> updatedRoamData = DataHandler.getDataList();
                logger.debug("Refreshed RoamData: {} records", updatedRoamData.size());
                updateListView("datalist", updatedRoamData);

                // Re-fetch CSV data for csv tab (forced fresh load)
                DataHandler handler = new DataHandler();
                List<CsvModel> updatedCsvData = handler.getCsvData();
                 if (updatedCsvData == null || updatedCsvData.isEmpty()) {
                    logger.warn("Refreshed CSV data is empty");
                    updatedCsvData = Collections.emptyList();
                 } else {
                    logger.debug("Refreshed CSV Data: {} records", updatedCsvData.size());
                 }
                updateListView("csvlist", updatedCsvData);

                // Re-process WLAN User Data for wlan tab (forced fresh load)
                wlanUserDataHandler wlanHandler = new wlanUserDataHandler();
                List<wlanUserData> updatedWlanData = wlanHandler.handleWlanUserData(updatedRoamData, updatedCsvData);
                if (!updatedWlanData.isEmpty()) {
                    Collections.sort(updatedWlanData, wlanUserData.getTimestampComparator());
                    logger.debug("Refreshed and sorted WLAN User Data: {} records", updatedWlanData.size());
                    logWlanData(updatedWlanData); // Log summary of new data
                }
                updateListView("wlanlist", updatedWlanData);
                
                // Update cache with new data
                DataCache cache = DataCache.getInstance();
                cache.setNetflowData(updatedRoamData);
                cache.setCsvData(updatedCsvData);
                cache.setWlanData(updatedWlanData);
                logger.debug("Updated cache with freshly loaded data");
                
                // Add the form to the target to refresh the lists
                target.add(dataForm);
                logger.info("Manual data refresh complete for all tabs");
                
                // Trigger data reload for other pages if they're open
                DataReloadService.getInstance().triggerAllDataReload(target);
                logger.info("Triggered data reload for all pages");

                // Show success message
                info("Data refreshed successfully for all tabs");
                target.add(feedbackPanel);

            } catch (Exception e) {
                logger.error("Error during manual data refresh: {}", e.getMessage(), e);
                // Show an error message to the user
                error("Error refreshing data: " + e.getMessage());
                target.add(feedbackPanel);
            } finally {
                // Hide loading overlay
                hideLoadingOverlay(target);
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
                
                // Get the current wlanUserData list from the list view
                @SuppressWarnings("unchecked")
                ListView<wlanUserData> wlanListView = (ListView<wlanUserData>) dataForm.get("wlanlist");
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
                            target.add(dataForm); // Refresh the form to show updated statuses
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

    // Add the dataForm to the webMarkupContainer
    webMarkupContainer.add(dataForm);
    
    add(webMarkupContainer.setEscapeModelStrings(false));

    /* 
    // Email notifications are completely optional and should never crash the page
    // DISABLED: Email functionality temporarily disabled
    try {
      logger.info("Checking for email notifications availability");
      if (wlanUserDataList != null && !wlanUserDataList.isEmpty()) {
        try {
          // Try to load Jakarta Mail classes as a test
          Class.forName("jakarta.mail.Session");
          Class.forName("jakarta.mail.Transport");
            
          // If we got here, try to initialize the EmailService
          EmailService emailService = new EmailService("emailConfig.properties");
          logger.info("Email service created, sending notifications if configured");
            
          for (wlanUserData user : wlanUserDataList) {
            try {
              boolean sent = emailService.sendEmail(user);
              if (sent) {
                logger.info("Notification sent for user: {}", user.getSrcUser());
              } else {
                logger.warn("Failed to send notification for user: {}", user.getSrcUser());
              }
            } catch (Throwable ex) {
              // Catch absolutely any exception/error to avoid crashing the page
              logger.error("Error during notification: {}", ex.getMessage());
            }
          }
        } catch (ClassNotFoundException | NoClassDefFoundError e) {
          // This is expected if Jakarta Mail is not available, so just log at info level
          logger.info("Email functionality not available - Jakarta Mail classes not found");
        } catch (Throwable ex) {
          // Any other error is unexpected but still shouldn't crash the page
          logger.error("Unexpected error in email system: {}", ex.getMessage());
        }
      } else {
        logger.info("No user data to send notifications for");
      }
    } catch (Throwable t) {
      // Absolutely ensure no exception propagates from here
      logger.error("Critical error in notification system: {}", t.getMessage());
    }
    */

    // Log that email functionality is disabled
    //logger.info("Email functionality is temporarily disabled");

    // Initialize WlanController for blacklist operations
    try {
        wlanController = new WlanController();
        logger.info("WlanController initialized successfully");
    } catch (Exception e) {
        logger.error("Failed to initialize WlanController: {}", e.getMessage(), e);
    }

    // Register with the DataReloadService to receive reload callbacks for WLAN data
    DataReloadService.getInstance().registerWlanDataReloadCallback(target -> {
        // Guard: ensure we are operating on the correct page instance
        if (target == null || target.getPage() != HomePage.this) {
            // Skip UI updates when the AjaxRequestTarget originates from another page
            logger.debug("Skipping WLAN reload callback UI updates: target page does not match this HomePage instance");
            return;
        }
        try {
            logger.info("WLAN data reload callback triggered");
            
            // Show loading overlay
            showLoadingOverlay(target);
            
            try {
                // Re-fetch RoamData
                List<NetflowData> updatedRoamData = loadRoamData();
                
                // Re-fetch CSV data
                List<CsvModel> updatedCsvData = loadCsvData(handler);
                
                // Re-process WLAN User Data
                wlanUserDataHandler wlanDataProcessor = new wlanUserDataHandler();
                List<wlanUserData> updatedWlanData = wlanDataProcessor.handleWlanUserData(updatedRoamData, updatedCsvData);
                if (!updatedWlanData.isEmpty()) {
                    Collections.sort(updatedWlanData, wlanUserData.getTimestampComparator());
                }
                
                // Update the list view
                updateListView("wlanlist", updatedWlanData);
                
                // Add the form to the target to refresh the lists
                target.add(dataForm);
                info("WLAN data reloaded from global trigger");
                target.add(feedbackPanel);
                
                logger.info("WLAN data reload from global trigger complete");
            } finally {
                // Hide loading overlay regardless of success or failure
                hideLoadingOverlay(target);
            }
        } catch (Exception e) {
            logger.error("Error reloading WLAN data from global trigger: {}", e.getMessage(), e);
            error("Failed to reload WLAN data: " + e.getMessage());
            target.add(feedbackPanel);
        }
    });
  }

	private static ListView<NetflowData> datalistview(String markupid, List<NetflowData> data) {
		logger.debug("Creating datalistview with {} records", data.size());
		return new ListView<NetflowData>(markupid, data) {
			@Override
			protected void populateItem(ListItem<NetflowData> listItem) {
				NetflowData model = listItem.getModelObject();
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
	//wlan-user-data
	private static ListView<wlanUserData> wlanlistview(String markupid, List<wlanUserData> data) {
		logger.debug("Creating wlanlistview with {} records", data.size());
		return new ListView<wlanUserData>(markupid, data) {
			@Override
			protected void populateItem(ListItem<wlanUserData> listItem) {
				wlanUserData model = listItem.getModelObject();
				logger.trace("Populating wlan user data item");
				
				// Create labels with proper encoding
				Label srcUser = new Label("srcUser", model.getSrcUser() != null ? model.getSrcUser() : "");
				//Label dstUser = new Label("dstUser", model.getDstUser() != null ? model.getDstUser() : "");
				
				// Create a label for MAC address
				Label macAddress = new Label("macAddress", model.getMacAddress() != null ? model.getMacAddress() : "");
				
				// Add a label for the MAC status
				String status = model.getBlacklistStatus();
				Label macStatus = new Label("macStatus", status != null ? status : "");
				
				// Add appropriate CSS class based on the status
				if (status != null) {
					String cssClass = "value mac-status";
					if ("success".equals(status)) {
						cssClass += " success";
					} else if ("failure".equals(status)) {
						cssClass += " failure";
					} else if ("pending".equals(status)) {
						cssClass += " pending";
					}
					macStatus.add(AttributeModifier.replace("class", cssClass));
				}
				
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
                    Label srcUserInfo = new Label("srcUserInfo", srcUserInfoText);
                    srcUserInfo.setEscapeModelStrings(false);
					listItem.add(srcUserInfo);
					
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
                    Label dstUserInfo = new Label("dstUserInfo", dstUserInfoText);
                    dstUserInfo.setEscapeModelStrings(false);
					listItem.add(dstUserInfo);
					
					
				} catch (Exception e) {
					logger.error("Error processing in wlan-user-data: {}", e.getMessage(), e);
                    listItem.add(new Label("srcUserInfo","Error processing user info"));
                    //listItem.add(new Label("dstUserInfo","Error processing user info"));
				}
                // Add the constructed labels to the list item
                listItem.add(srcUser);
                
                listItem.add(macAddress);
                listItem.add(macStatus);
                listItem.add(event);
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
    private void addNotificationButtons(StatelessForm<NetflowData> dataForm, List<wlanUserData> wlanUserDataList, wlanUserDataHandler wlanHandler) {
        // Implementation of addNotificationButtons method
    }
    */
    
    // Placeholder for the disabled addNotificationButtons method
    private void addNotificationButtons(StatelessForm<NetflowData> dataForm, List<wlanUserData> wlanUserDataList, wlanUserDataHandler wlanHandler) {
        // Method temporarily disabled - email functionality removed
        logger.info("Email notification buttons disabled");
    }

    private void updateListView(String id, List<?> newData) {
        ListView<?> listView = null;
        
        // wlanlist is in dataForm, datalist and csvlist are in webMarkupContainer
        if ("wlanlist".equals(id)) {
            listView = (ListView<?>) dataForm.get(id);
        } else if ("datalist".equals(id) || "csvlist".equals(id)) {
            listView = (ListView<?>) webMarkupContainer.get(id);
        }
        
        if (listView != null) {
            // Update the model's underlying list
            listView.setDefaultModelObject(newData);
            logger.debug("Updated model for ListView: {}", id);
        } else {
            logger.error("Could not find ListView with id: {}", id);
        }
    }

    /**
     * Gets the WlanController instance, initializing it if necessary.
     * This lazy initialization approach helps with serialization issues.
     * 
     * @return The WlanController instance
     */
    private WlanController getWlanController() {
        if (wlanController == null) {
            wlanController = new WlanController();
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
     * Load roam data, using cache if available
     * @return List of NetflowData objects
     */
    private List<NetflowData> loadRoamData() {
        // Try to get from cache first
        DataCache cache = DataCache.getInstance();
        List<NetflowData> dataModel = cache.getNetflowData();
        
        if (dataModel == null) {
            logger.info("Cache miss or expired for Netflow data. Loading from source.");
            try {
                dataModel = DataHandler.getDataList();
                cache.setNetflowData(dataModel); // Update cache
                logger.info("Retrieved {} roam data records from source", dataModel.size());
            } catch (Exception e) {
                logger.error("Error loading Netflow data from source: {}", e.getMessage(), e);
                dataModel = Collections.emptyList();
            }
        } else {
            logger.info("Using cached Netflow data ({} records)", dataModel.size());
        }
        
        // Log some debug info
        if (dataModel != null && !dataModel.isEmpty()) {
            int recordsToLog = Math.min(dataModel.size(), 3);
            for (int i = 0; i < recordsToLog; i++) {
                NetflowData model = dataModel.get(i);
                logger.debug("Roam data record {}: IP={}, time={}, reason={}", 
                    i+1, model.getIp_addr(), model.getS_dt(), model.getLk_reason());
            }
        }
        
        return dataModel;
    }

    /**
     * Load CSV data, using cache if available
     * @return List of CsvModel objects
     */
    private List<CsvModel> loadCsvData(DataHandler handler) {
        // Try to get from cache first
        DataCache cache = DataCache.getInstance();
        List<CsvModel> csvModel = cache.getCsvData();
        
        if (csvModel == null) {
            logger.info("Cache miss or expired for CSV data. Loading from source.");
            try {
                logger.info("Starting CSV data retrieval process");
                csvModel = handler.getCsvData();
                if (csvModel == null || csvModel.isEmpty()) {
                    logger.error("CSV data from source is empty");
                    csvModel = Collections.emptyList();
                } else {
                    logger.debug("Retrieved {} CSV records from source", csvModel.size());
                    // Log some records
                    int recordsToLog = Math.min(csvModel.size(), 3);
                    for (int i = 0; i < recordsToLog; i++) {
                        CsvModel record = csvModel.get(i);
                        logger.debug("CSV record {}: src_user={}, src_ip={}, time={}", 
                            i+1, record.getSrc_user(), record.getSrcIp(), record.getLogTime());
                    }
                    // Update cache
                    cache.setCsvData(csvModel);
                }
            } catch (Exception e) {
                logger.error("Error getting CSV data from source", e);
                csvModel = Collections.emptyList();
            }
        } else {
            logger.info("Using cached CSV data ({} records)", csvModel.size());
        }
        
        return csvModel;
    }

    /**
     * Process WLAN user data, using cache if available
     * @param dataModel Netflow data for processing
     * @param csvModel CSV data for processing
     * @return List of wlanUserData objects
     */
    private List<wlanUserData> loadWlanUserData(List<NetflowData> dataModel, List<CsvModel> csvModel) {
        // Try to get from cache first
        DataCache cache = DataCache.getInstance();
        List<wlanUserData> wlanUserDataList = cache.getWlanData();
        
        if (wlanUserDataList == null) {
            logger.info("Cache miss or expired for WLAN User data. Processing.");
            wlanUserDataHandler wlanHandler = new wlanUserDataHandler();
            try {
                logger.info("Starting wlan user data processing");
                wlanUserDataList = wlanHandler.handleWlanUserData(dataModel, csvModel);
                if (wlanUserDataList == null) {
                    wlanUserDataList = Collections.emptyList();
                    logger.warn("WLAN data handler returned null list");
                }
                
                if (!wlanUserDataList.isEmpty()) {
                    logger.debug("Sorting {} wlan user records by timestamp (latest first)", wlanUserDataList.size());
                    Collections.sort(wlanUserDataList, wlanUserData.getTimestampComparator());
                    // Log some records
                    int recordsToLog = Math.min(wlanUserDataList.size(), 3);
                    for (int i = 0; i < recordsToLog; i++) {
                        wlanUserData user = wlanUserDataList.get(i);
                        logger.debug("WLAN user {}: srcUser={}, event count={}", 
                            i+1, user.getSrcUser(), user.getEventTimeMap().size());
                    }
                }
                
                logger.info("Successfully processed wlan user data: {} records", wlanUserDataList.size());
                logWlanData(wlanUserDataList);
                
                // Update cache
                cache.setWlanData(wlanUserDataList);
            } catch (Exception e) {
                logger.error("Error processing WLAN User data: {}", e.getMessage(), e);
                wlanUserDataList = Collections.emptyList();
            }
        } else {
            logger.info("Using cached WLAN user data ({} records)", wlanUserDataList.size());
            // Ensure sorting even when loaded from cache
            if (!wlanUserDataList.isEmpty()) {
                Collections.sort(wlanUserDataList, wlanUserData.getTimestampComparator());
                logger.debug("Sorted cached WLAN data by timestamp.");
            }
        }
        
        return wlanUserDataList;
    }

    /**
     * Adds the reload, blacklist, and purge buttons to the form
     * @param dataForm The form to add buttons to
     */
    private void addFormButtons(StatelessForm<NetflowData> dataForm) {
        // Add the reload button
        AjaxLink<Void> reloadButton = new AjaxLink<Void>("reloadButton") {
            private static final long serialVersionUID = 1L;

            @Override
            public void onClick(AjaxRequestTarget target) {
                logger.info("Reload button clicked. Refreshing data for all tabs...");
                
                // Show loading overlay
                showLoadingOverlay(target);
                
                try {
                    // Re-fetch RoamData for netflow tab
                    List<NetflowData> updatedRoamData = DataHandler.getDataList();
                    logger.debug("Refreshed RoamData: {} records", updatedRoamData.size());
                    updateListView("datalist", updatedRoamData);

                    // Re-fetch CSV data for csv tab
                    DataHandler handler = new DataHandler();
                    List<CsvModel> updatedCsvData = handler.getCsvData();
                     if (updatedCsvData == null || updatedCsvData.isEmpty()) {
                        logger.warn("Refreshed CSV data is empty");
                        updatedCsvData = Collections.emptyList();
                     } else {
                        logger.debug("Refreshed CSV Data: {} records", updatedCsvData.size());
                     }
                    updateListView("csvlist", updatedCsvData);

                    // Re-process WLAN User Data for wlan tab
                    wlanUserDataHandler wlanHandler = new wlanUserDataHandler();
                    List<wlanUserData> updatedWlanData = wlanHandler.handleWlanUserData(updatedRoamData, updatedCsvData);
                    if (!updatedWlanData.isEmpty()) {
                        Collections.sort(updatedWlanData, wlanUserData.getTimestampComparator());
                        logger.debug("Refreshed and sorted WLAN User Data: {} records", updatedWlanData.size());
                        logWlanData(updatedWlanData); // Log summary of new data
                    }
                    updateListView("wlanlist", updatedWlanData);
                    
                    // Add the form to the target to refresh the lists
                    target.add(dataForm);
                    updateListView("csvlist", updatedCsvData);
                    updateListView("wlanlist", updatedWlanData);
                    
                    // 4. Add the form to the target to refresh the lists
                    target.add(dataForm);
                    logger.info("Data refresh complete.");
                    
                    // 5. Trigger data reload for other pages if they're open
                    DataReloadService.getInstance().triggerAllDataReload(target);
                    logger.info("Triggered data reload for all pages");

                } catch (Exception e) {
                    logger.error("Error during data refresh: {}", e.getMessage(), e);
                    error("Error refreshing data: " + e.getMessage());
                    target.add(feedbackPanel);
                } finally {
                    // Hide loading overlay
                    hideLoadingOverlay(target);
                }
            }
        };
        dataForm.add(reloadButton);

        // Add the "Add to Blacklist" button
        AjaxLink<Void> addToBlacklistButton = new AjaxLink<Void>("addToBlacklistButton") {
            private static final long serialVersionUID = 1L;

            @Override
            public void onClick(AjaxRequestTarget target) {
                logger.info("Add to blacklist button clicked");
                
                // Show loading overlay
                showLoadingOverlay(target);
                
                try {
                    // Get the WLAN controller
                    WlanController controller = getWlanController();
                    if (controller == null) {
                        error("Failed to initialize WLAN controller for blacklisting");
                        target.add(feedbackPanel);
                        return;
                    }
                    
                    // Get the current wlanUserData list from the list view
                    ListView<wlanUserData> wlanListView = (ListView<wlanUserData>) dataForm.get("wlanlist");
                    if (wlanListView == null) {
                        error("Could not find WLAN user list");
                        target.add(feedbackPanel);
                        return;
                    }
                    
                    @SuppressWarnings("unchecked")
                    List<wlanUserData> wlanUsers = (List<wlanUserData>) wlanListView.getDefaultModelObject();
                    if (wlanUsers == null || wlanUsers.isEmpty()) {
                        warn("No WLAN users found to blacklist");
                        target.add(feedbackPanel);
                        return;
                    }
                    
                    // Extract MAC addresses
                    Map<String, String> macAddresses = new HashMap<>();
                    for (wlanUserData user : wlanUsers) {
                        if (user.getMacAddress() != null && !user.getMacAddress().isEmpty()) {
                            macAddresses.put(user.getMacAddress(), user.getSrcUser());
                        }
                    }
                    
                    if (macAddresses.isEmpty()) {
                        warn("No MAC addresses found to add to blacklist");
                        target.add(feedbackPanel);
                        return;
                    }
                    
                    // Get the wlanUserDataDao
                    WlanUserDataDao wlanUserDataDao = getWlanUserDataDao();
                    
                    // Add to blacklist
                    Map<String, String> macStatusMap = controller.updateArubaBlacklistsWithStatus();
                    logger.debug("Black: " + macStatusMap);
                    
                    // Update blacklist status in database and UI
                    if (wlanUsers != null && !wlanUsers.isEmpty() && wlanUserDataDao != null) {
                        List<wlanUserData> updatedWlanUsers = wlanUserDataDao.updateBlacklistStatus(wlanUsers, macStatusMap);
                        logger.debug("Updated blacklist status for {} wlanUserData objects", updatedWlanUsers.size());
                        
                        // Update the cache with the modified status
                        DataCache.getInstance().setWlanData(updatedWlanUsers);
                        
                        // Update the list view with the updated users
                        updateListView("wlanlist", updatedWlanUsers);
                        target.add(dataForm);
                    } else {
                        logger.warn("Could not update blacklist status in UI or cache");
                    }
                    
                    // Process results and show appropriate message
                    long successCount = macStatusMap.values().stream().filter(s -> "success".equals(s)).count();
                    long failureCount = macStatusMap.values().stream().filter(s -> "failure".equals(s)).count();
                    
                    if (failureCount == 0 && successCount > 0) {
                        info("Successfully added all " + successCount + " MAC addresses to blacklist");
                        logger.info("All MAC addresses added to blacklist successfully");
                    } else if (successCount == 0 && failureCount > 0) {
                        error("Failed to add any MAC addresses to blacklist. Check logs for details.");
                        logger.warn("Failed to add any MAC addresses to blacklist");
                    } else if (successCount > 0 && failureCount > 0) {
                        warn("Added " + successCount + " MAC addresses to blacklist, " + failureCount + " failed. Check logs for details.");
                        logger.warn("Some MAC addresses failed to be added to blacklist");
                    } else {
                        // Case where map was not empty but no success/failure (shouldn't happen with current logic)
                        warn("Blacklist operation completed with unclear results. Check logs.");
                        logger.warn("Blacklist status map contained unexpected values: " + macStatusMap);
                    }
                } catch (Exception e) {
                    error("Failed to update blacklist: " + e.getMessage());
                    logger.error("Error updating blacklist: {}", e.getMessage(), e);
                } finally {
                    // Hide loading overlay
                    hideLoadingOverlay(target);
                    target.add(feedbackPanel); // Ensure feedback is always updated
                }
            }
        };
        dataForm.add(addToBlacklistButton);

        // Add purgeblacklist button
        AjaxLink<Void> purgeBlacklistButton = new AjaxLink<Void>("purgeBlacklistButton") {
            private static final long serialVersionUID = 1L;

            @Override
            public void onClick(AjaxRequestTarget target) {
                logger.info("Purge blacklist button clicked");
                
                // Show loading overlay
                showLoadingOverlay(target);
                
                try {
                    boolean purgeSuccess = getWlanController().purgeAllControllerBlacklists();
                    
                    if (purgeSuccess) {
                        info("Successfully purged blacklists on all controllers");
                        logger.info("Successfully purged all blacklists");
                        
                        // After purging, clear the status in the cache and UI
                        List<wlanUserData> currentWlanData = DataCache.getInstance().getWlanData();
                        if(currentWlanData != null && !currentWlanData.isEmpty()) {
                            for (wlanUserData user : currentWlanData) {
                                user.setBlacklistStatus(null); // Clear status
                            }
                            DataCache.getInstance().setWlanData(currentWlanData); // Update cache
                            updateListView("wlanlist", currentWlanData);
                            target.add(dataForm);
                        }
                    } else {
                        error("Some errors occurred while purging blacklists. Check logs for details.");
                        logger.warn("Errors occurred while purging blacklists");
                    }
                } catch (Exception e) {
                    error("Failed to purge blacklist: " + e.getMessage());
                    logger.error("Error purging blacklist: {}", e.getMessage(), e);
                } finally {
                    // Hide loading overlay
                    hideLoadingOverlay(target);
                    target.add(feedbackPanel); // Ensure feedback is always updated
                }
            }
        };
        dataForm.add(purgeBlacklistButton);
    }

    /**
     * Gets the WlanUserDataDao instance, either from controller or creating a new one
     * @return WlanUserDataDao instance or null if creation fails
     */
    private WlanUserDataDao getWlanUserDataDao() {
        WlanUserDataDao wlanUserDataDao = null;
        try {
            wlanUserDataDao = getWlanController().getWlanUserDataDao();
        } catch (Exception e) {
            logger.error("Failed to get WlanUserDataDao from controller: {}", e.getMessage(), e);
        }
        
        if (wlanUserDataDao == null) {
            try {
                wlanUserDataDao = new WlanUserDataDao("db.properties");
            } catch (Exception e) {
                logger.error("Failed to create WlanUserDataDao: {}", e.getMessage(), e);
            }
        }
        
        return wlanUserDataDao;
    }
    
    /**
     * Helper method to handle tab navigation.
     * This works with the JavaScript in the HTML to ensure proper tab activation.
     * The actual tab switching is handled client-side via Bootstrap and our custom JS.
     */
    private void handleTabNavigation() {
        logger.debug("Tab navigation is handled via JavaScript and URL hash fragments");
        logger.debug("Each tab has an ID: wlan, netflow, csv");
        logger.debug("URL format: #tabId (e.g., #wlan, #netflow, #csv)");
        logger.debug("Browser back/forward navigation will work with the tab history");
    }
    
    /**
     * Handles data caching for tab switching.
     * This is important to understand the app's behavior:
     * 
     * 1. All tab data (WLAN, Netflow, CSV) is loaded only ONCE during initial page load
     * 2. When switching tabs, NO new data is loaded - we just show/hide different sections
     * 3. Data is refreshed ONLY when the user explicitly clicks the "Reload" button
     * 4. DataCache is used to optimize initial page loads
     * 
     * This ensures efficient tab switching without unnecessary network/database calls.
     */
    private void ensureEfficientTabDataLoading() {
        // This method exists purely for documentation - the actual implementation
        // is split between the initial data loading in the constructor and
        // the client-side JavaScript tab switching that doesn't trigger data reloading
        
        logger.info("Tab switching uses already-loaded data from initial page load");
        logger.info("No new data is fetched during tab switching");
        logger.info("Data is refreshed only on explicit reload button click");
        
        // The page already contains all data needed for all tabs:
        // - wlanlist contains data for the WLAN User Management tab
        // - datalist contains data for the Netflow Data tab
        // - csvlist contains data for the NCloud CSV Data tab
    }
}
