package com.mycom;

import static com.mycom.DataPage.createListView;
import com.mycom.process.CsvModel;
import com.mycom.process.RoamDataModel;
import com.mycom.process.DataHandler;
import com.mycom.utils.eduoid;
import com.mycom.utils.utils;

import com.mycom.process.wlanUserData;
import com.mycom.services.wlanUserDataHandler;
import java.util.Collections;
import java.util.List;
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
import com.mycom.services.EmailService;

@MountPath("/home")
public class HomePage extends BasePage {
	private static final long serialVersionUID = 1L;
	private static final Logger logger = org.slf4j.LoggerFactory.getLogger(HomePage.class);
	private Label htmLabel;
	private WebMarkupContainer webMarkupContainer;
	private StatelessForm<RoamDataModel> dataForm;

	public HomePage(final PageParameters parameters) {
    super(parameters);
	getApplication().getMarkupSettings().setDefaultMarkupEncoding("UTF-8");

    webMarkupContainer = new WebMarkupContainer("container");
    webMarkupContainer.setOutputMarkupId(true);

    // TODO Add your page's components here
    //add(new Label("version", getApplication().getFrameworkSettings().getVersion()));
    htmLabel = new Label("htmLabel");
    webMarkupContainer.add(htmLabel.setEscapeModelStrings(false));

    //DataHandler data = new DataHandler();
    List<RoamDataModel> dataModel = DataHandler.getDataList();
    logger.info("Retrieved {} roam data records", dataModel.size());
    
    dataForm = new StatelessForm<RoamDataModel>("dataForm");
    dataForm.setOutputMarkupId(true);
    dataForm.add(datalistview("datalist", dataModel));

    DataHandler handler = new DataHandler();
    List<CsvModel> csvModel = null;
    try {
      csvModel = handler.getCsvData();
      if (csvModel.isEmpty()) {
        logger.error("CSV data is empty");
        csvModel = Collections.emptyList();
      } else {
        logger.info("Retrieved {} CSV records", csvModel.size());
      }
    } catch (Exception e) {
      logger.error("Error getting CSV data", e);
    }
    dataForm.add(csvlistview("csvlist", csvModel));

    wlanUserDataHandler wlanHandler = new wlanUserDataHandler();
    List<wlanUserData> wlanUserDataList = Collections.emptyList();
    try {
      logger.info("Starting wlan user data processing");
      wlanUserDataList = wlanHandler.handleWlanUserData(dataModel, csvModel);
      
      // Sort the wlanUserData list by timestamp (latest first)
      if (!wlanUserDataList.isEmpty()) {
        logger.info("Sorting {} wlan user records by timestamp (latest first)", wlanUserDataList.size());
        Collections.sort(wlanUserDataList, wlanUserData.getTimestampComparator());
      }
      
      logger.info("Successfully processed wlan user data: {} records", wlanUserDataList.size());
      
      // Log some basic statistics for debugging purposes
      logWlanData(wlanUserDataList);
    } catch (Exception e) {
      logger.error("Error processing WLAN User data: {}", e.getMessage(), e);
    }
    dataForm.add(wlanlistview("wlanlist", wlanUserDataList));

    // Add email notification button
    addNotificationButtons(dataForm, wlanUserDataList, wlanHandler);

    webMarkupContainer.add(dataForm);

    add(webMarkupContainer.setEscapeModelStrings(false));

    // Send email notifications for each WLAN user
    EmailService emailService = new EmailService("emailConfig.properties");
    for (wlanUserData user : wlanUserDataList) {
        if (!emailService.sendEmail(user)) {
            logger.error("Failed to send email for user: {}", user.getSrcUser());
        }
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
				Label log = new Label("log", model.getLog().toString());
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
				logger.trace("Populating CSV data item for src_user: {}", model.getSrc_user());
				Label src_user = new Label("src_user", model.getSrc_user());
				//Label dst_user = new Label("dst_user", model.getDst_user());
				Label src_ip = new Label("src_ip", model.getSrcIp());
				Label dst_ip = new Label("dst_ip", model.getDstIp());
				Label time = new Label("log_time", model.getLogTime());
				Label event = new Label("event", model.getEvent());

				listItem.add(src_user);
				//listItem.add(dst_user);
				listItem.add(src_ip);
				listItem.add(dst_ip);
				listItem.add(time);
				listItem.add(event);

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
					
					// Handle source user info
					if (model.getSrcUser() != null && !model.getSrcUser().isEmpty()) {
						if (model.getSrcUserInfo() != null && !model.getSrcUserInfo().isEmpty()) {
							try {
								JSONObject srcInfo = new JSONObject(model.getSrcUserInfo());
								String srcTruename = srcInfo.optString("truename", "");
								String srcEduNo = srcInfo.optString("edu_no", "");
								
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
								
								logger.info("Processed source user info for {}: {}", model.getSrcUser(), srcUserInfoText);
							} catch (Exception e) {
								logger.error("Error processing source user info for {}: {}", model.getSrcUser(), e.getMessage());
								srcUserInfoText = String.format("Error processing user info for %s", model.getSrcUser());
							}
						} else {
							srcUserInfoText = String.format("No user info found for %s", model.getSrcUser());
							logger.info("No user info available for source user: {}", model.getSrcUser());
						}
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
					
					logger.debug("Rendered user info - src: {}, dst: {}", srcUserInfoText, dstUserInfoText);
				} catch (Exception e) {
					logger.error("Error in wlanlistview: {}", e.getMessage(), e);
					listItem.add(new Label("srcUserInfo", "Error processing user information"));
					//listItem.add(new Label("dstUserInfo", "Error processing user information"));
				}
				
				listItem.add(srcUser);
				//listItem.add(dstUser);
				listItem.add(event);
			}
		};
	}

	/**
     * Simple logging method to capture basic wlan user statistics
     */
    private void logWlanData(List<wlanUserData> users) {
        logger.info("WLAN Data Summary: {} users found", users.size());
        
        int eventCount = 0;
        for (wlanUserData user : users) {
            eventCount += user.getEventTimeMap().size();
        }
        
        logger.info("WLAN Data Summary: {} total events found", eventCount);
    }

    private void addNotificationButtons(StatelessForm<RoamDataModel> dataForm, List<wlanUserData> wlanUserDataList, wlanUserDataHandler wlanHandler) {
        // Implementation of addNotificationButtons method
    }

}
