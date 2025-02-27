package com.mycom;

import static com.mycom.DataPage.createListView;
import com.mycom.process.CsvModel;
import com.mycom.process.RoamDataModel;
import com.mycom.process.DataHandler;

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
import org.slf4j.LoggerFactory;
import org.wicketstuff.annotation.mount.MountPath;

@MountPath("/home")
public class HomePage extends BasePage {
	private static final long serialVersionUID = 1L;
	private static final Logger logger = LoggerFactory.getLogger(HomePage.class);
	private Label htmLabel;
	private WebMarkupContainer webMarkupContainer;
	private StatelessForm<RoamDataModel> dataForm;

	public HomePage(final PageParameters parameters) {
    super(parameters);

    webMarkupContainer = new WebMarkupContainer("container");
    webMarkupContainer.setOutputMarkupId(true);

    // TODO Add your page's components here
    //add(new Label("version", getApplication().getFrameworkSettings().getVersion()));
    htmLabel = new Label("htmLabel");
    webMarkupContainer.add(htmLabel.setEscapeModelStrings(false));

    //DataHandler data = new DataHandler();
    List<RoamDataModel> dataModel = DataHandler.getDataList();
    //webMarkupContainer.add(datalistview("datalist",dataModel));
    dataForm = new StatelessForm<RoamDataModel>("dataForm");
    dataForm.setOutputMarkupId(true);
    dataForm.add(datalistview("datalist", dataModel));

    DataHandler handler = new DataHandler();
    //List<CsvModel> csvModel = Collections.emptyList();
    List<CsvModel> csvModel = null;
    try {
      csvModel = handler.getCsvData();
      if (csvModel.isEmpty()) {
        logger.error("CSV data is empty");
        csvModel = Collections.emptyList();
      }
    } catch (Exception e) {
      logger.error("Error getting CSV data", e);
    }
    dataForm.add(csvlistview("csvlist", csvModel));

    wlanUserDataHandler wlanHandler = new wlanUserDataHandler();
    List<wlanUserData> wlanUserData = null;
    try {
      wlanUserData = Collections.singletonList(wlanHandler.handleWlanUserData(dataModel, csvModel));
    } catch (Exception e) {
      logger.error("Error getting WLAN User data", e);
    }
    dataForm.add(wlanlistview("wlanlist", wlanUserData));

    webMarkupContainer.add(dataForm);

    add(webMarkupContainer.setEscapeModelStrings(false));

  }

	private static ListView<RoamDataModel> datalistview(String markupid, List<RoamDataModel> data) {
		return new ListView<RoamDataModel>(markupid, data) {
			@Override
			protected void populateItem(ListItem<RoamDataModel> listItem) {
				RoamDataModel model = listItem.getModelObject();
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

	private static ListView<CsvModel> csvlistview(String markupid, List<CsvModel> data) {
		return new ListView<CsvModel>(markupid, data) {
			@Override
			protected void populateItem(ListItem<CsvModel> listItem) {
				CsvModel model = listItem.getModelObject();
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

	private static ListView<wlanUserData> wlanlistview(String markupid, List<wlanUserData> data) {
		return new ListView<wlanUserData>(markupid, data) {
			@Override
			protected void populateItem(ListItem<wlanUserData> listItem) {
				wlanUserData model = listItem.getModelObject();
				Label wlanUser = new Label("wlanUser", model.getWlanUser());
				Label srcUser = new Label("srcUser", model.getSrcUser());
				Label dstUser = new Label("dstUser", model.getDstUser());
				Label event = new Label("event", model.getEvent());
				Label srcUserInfo = new Label("srcUserInfo", model.getSrcUserInfo());
				Label dstUserInfo = new Label("dstUserInfo", model.getDstUserInfo());
				listItem.add(wlanUser);
				listItem.add(srcUser);
				listItem.add(dstUser);
				listItem.add(event);
				listItem.add(srcUserInfo);
				listItem.add(dstUserInfo);
			}
		};
	}

}
