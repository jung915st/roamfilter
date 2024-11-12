package com.mycom;

import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.slf4j.Logger;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.repeater.data.DataView;
import org.apache.wicket.markup.repeater.data.ListDataProvider;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.WebPage;

public class HomePage extends BasePage {
	private static final long serialVersionUID = 1L;
	private static final Logger logger = org.slf4j.LoggerFactory.getLogger(HomePage.class);
	private Label htmLabel;
	private WebMarkupContainer container, blocklist;
	private DataView<RoamDataHandler> roamDataView;
	private LoadableDetachableModel<List<RoamDataHandler>> roamDataModel;


	public HomePage(final PageParameters parameters) {
		super(parameters);

		container = new WebMarkupContainer("container");
		container.setOutputMarkupId(true);
		blocklist = new WebMarkupContainer("blocklist");
		blocklist.setOutputMarkupId(true);

		// TODO Add your page's components here
		//add(new Label("version", getApplication().getFrameworkSettings().getVersion()));

		htmLabel = new Label("htmLabel", "this is blocked list");
		htmLabel.setOutputMarkupId(true);
		

	}
}
