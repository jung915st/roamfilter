package com.mycom;

import com.mycom.process.RoamDataModel;
import com.mycom.utils.eduoid;
import com.mycom.utils.roamfilter;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.wicket.markup.html.form.StatelessForm;
import org.apache.wicket.markup.html.form.TextField;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.slf4j.Logger;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.repeater.data.DataView;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.*;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;

public class HomePage extends BasePage {
	private static final long serialVersionUID = 1L;
	private static final Logger logger = org.slf4j.LoggerFactory.getLogger(HomePage.class);
	private Label htmLabel;
	private WebMarkupContainer webMarkupContainer;
	private StatelessForm<RoamDataModel> dataForm;
	//private TextField<String> ip_addr,u_id,s_dt,e_dt,lk_reason,lk_state,flow;
	private Label schoolname;

	public HomePage() {
		super();
	}

	public HomePage(final PageParameters parameters, RoamDataModel rdh) {
		super(parameters);
		RoamDataModel dataModel = rdh;
		List<String> logs = dataModel.getLog();

		// TODO Add your page's components here
		//add(new Label("version", getApplication().getFrameworkSettings().getVersion()));

		ListView blocklistView = new ListView<RoamDataModel>("utitle") {
			private static final long serialVersionUID = 4949588177564901031L;

			@Override
			protected void populateItem(ListItem<RoamDataModel> item) {
				RoamDataModel itemModel = item.getModelObject();
				//List<eduoid> eduoids = RoamDataModel.SchoolInfo(itemModel.getIp_addr());
				Label uname = new Label("uname", itemModel.getU_id());
				Label ip = new Label("ip_addr", itemModel.getIp_addr());
				Label sdt = new Label("s_dt", itemModel.getS_dt());
				Label edt = new Label("e_dt", itemModel.getE_dt());
				Label lkreason = new Label("lk_reason", itemModel.getLk_reason());
				Label lkstate = new Label("lk_state", itemModel.getLk_state());
				Label flow = new Label("flow", itemModel.getFlow());
				ListView logView = new ListView("log", logs) {
					private static final long serialVersionUID = 1L;
					@Override
					protected void populateItem(ListItem item) {
						item.add(new Label("log", item.getModelObject().toString()));
					}
				};
				item.add(uname);
				item.add(ip);
				item.add(sdt);
				item.add(edt);
				item.add(lkreason);
				item.add(lkstate);
				item.add(flow);
				item.add(logView);
			}

		};
		dataForm = new StatelessForm<>("dataForm");
		dataForm.add(blocklistView);

	}
}
