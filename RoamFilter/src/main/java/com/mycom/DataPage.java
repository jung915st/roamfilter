package com.mycom;

import com.mycom.process.DataHandler;
import com.mycom.process.RoamDataModel;
import com.mycom.utils.eduoid;
import java.util.Collections;
import java.util.List;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.StatelessForm;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.markup.repeater.data.DataView;
import org.apache.wicket.markup.repeater.data.ListDataProvider;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.slf4j.Logger;

public class DataPage extends BasePage {

  private static final long serialVersionUID = 1L;
  private static final Logger logger = org.slf4j.LoggerFactory.getLogger(DataPage.class);
  private Label htmLabel;
  private WebMarkupContainer webMarkupContainer;
  private StatelessForm<RoamDataModel> dataForm;
  private DataView<RoamDataModel> dataView;
  //private final LoadableDetachableModel<List<RoamDataModel>> listLoadableDetachableModel;
  //private TextField<String> ip_addr,u_id,s_dt,e_dt,lk_reason,lk_state,flow;
  private Label schoolname;

  public DataPage(final PageParameters parameters, final RoamDataModel dataModel) {
    super(parameters);
    RoamDataModel rdh = dataModel;

    // TODO Add your page's components here
    //add(new Label("version", getApplication().getFrameworkSettings().getVersion()));

    ListView blocklistView = new ListView<RoamDataModel>("utitle") {
      @Override
      protected void populateItem(ListItem<RoamDataModel> listItem) {
        RoamDataModel itemModel = listItem.getModelObject();
        List<eduoid> eduoidList = RoamDataModel.SchoolInfo(itemModel.getU_id());
        Label uname = new Label("uname", itemModel.getU_id());
        Label schoolname = new Label("schoolname",
            ObjectUtils.isEmpty(eduoidList) ? itemModel.getU_id()
                : eduoidList.get(0).getSchoolname());
        Label ip = new Label("ip_addr", itemModel.getIp_addr());
        Label sdt = new Label("s_dt", itemModel.getS_dt());
        Label edt = new Label("e_dt", itemModel.getE_dt());
        Label lkreason = new Label("lk_reason", itemModel.getLk_reason());
        Label lkstate = new Label("lk_state", itemModel.getLk_state());
        Label flow = new Label("flow", itemModel.getFlow());
        listItem.add(uname);
        listItem.add(ip);
        listItem.add(sdt);
        listItem.add(edt);
        listItem.add(lkreason);
        listItem.add(lkstate);
        listItem.add(flow);
      }
    };
    add(blocklistView);
  }
}
