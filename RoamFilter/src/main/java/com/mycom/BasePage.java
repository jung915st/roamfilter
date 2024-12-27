package com.mycom;

import de.agilecoders.wicket.core.markup.html.bootstrap.html.HtmlTag;
import org.apache.wicket.markup.html.WebPage;
import org.apache.wicket.request.mapper.parameter.PageParameters;

public class BasePage extends WebPage {
    private static final long serialVersionUID = 1L;

    //public BasePage(final PageParameters parameters) {
    //    super(parameters);
    //}

    public BasePage(final PageParameters parameters) {
        super(parameters);
        init();
    }

    private void init() {
        // TODO Add your page's components here
        //add(new Label("version", getApplication().getFrameworkSettings().getVersion()));
        //add(new HtmlTag("html"));
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();

    }

}
