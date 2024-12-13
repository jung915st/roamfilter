package com.mycom;

import static com.mycom.DataPage.createListView;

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

	public HomePage(final PageParameters parameters) {
		super(parameters);

		webMarkupContainer = new WebMarkupContainer("container");
		webMarkupContainer.setOutputMarkupId(true);

		// TODO Add your page's components here
		//add(new Label("version", getApplication().getFrameworkSettings().getVersion()));
		//htmLabel = new Label("htmLabel");
		//webMarkupContainer.add(htmLabel.setEscapeModelStrings(false));

		//RoamDataModel dataModel = new RoamDataModel();
		//webMarkupContainer.add(createListView("utitle", dataModel));

		add(webMarkupContainer.setEscapeModelStrings(false));

	}
}
