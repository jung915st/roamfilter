package com.mycom;

import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.slf4j.Logger;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.WebMarkupContainer;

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
		htmLabel = new Label("htmLabel");
		webMarkupContainer.add(htmLabel.setEscapeModelStrings(false));

		//RoamDataModel dataModel = new RoamDataModel();
		//webMarkupContainer.add(createListView("utitle", dataModel));

		add(webMarkupContainer.setEscapeModelStrings(false));

	}

}
