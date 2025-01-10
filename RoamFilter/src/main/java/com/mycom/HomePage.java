package com.mycom;

import static com.mycom.DataPage.createListView;

import com.mycom.process.DataHandler;
import com.mycom.process.RoamDataModel;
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

@MountPath("/home")
public class HomePage extends BasePage {
	private static final long serialVersionUID = 1L;
	private static final Logger logger = org.slf4j.LoggerFactory.getLogger(HomePage.class);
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

}
