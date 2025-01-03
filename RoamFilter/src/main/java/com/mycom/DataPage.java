package com.mycom;

import com.mycom.process.DataHandler;
import com.mycom.process.RoamDataModel;
import com.mycom.utils.eduoid;
import java.util.Collections;
import java.util.List;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.StatelessForm;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.markup.repeater.Item;
import org.apache.wicket.markup.repeater.data.DataView;
import org.apache.wicket.markup.repeater.data.ListDataProvider;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.wicketstuff.annotation.mount.MountPath;

@MountPath("/datalist")
public class DataPage extends BasePage {

  private static final long serialVersionUID = 1L;
  private static final Logger logger = LoggerFactory.getLogger(DataPage.class);
  private Label htmLabel;
  public DataView dataList;
  private StatelessForm<RoamDataModel> dataForm;
  private DataView<RoamDataModel> dataView;
  //private final LoadableDetachableModel<List<RoamDataModel>> listLoadableDetachableModel;
  //private TextField<String> ip_addr,u_id,s_dt,e_dt,lk_reason,lk_state,flow;
  private Label schoolname;
  public LoadableDetachableModel<List<RoamDataModel>> listLoadableDetachableModel;
  private WebMarkupContainer webMarkupContainer;


  public DataPage(final PageParameters parameters, final List<RoamDataModel> dataModel) {
    super(parameters);
    // TODO Add your page's components here
    //add(new Label("version", getApplication().getFrameworkSettings().getVersion()));
    //add(createListView("utitle", dataList.get(0));
    List<RoamDataModel> data = dataModel;
    //List<RoamDataModel> dataList = Collections.singletonList(
    //    DataHandler.getRoamData(data.getIp_addr()));

    ListView dataListView =
        new ListView<RoamDataModel>("utitle", data) {

          @Override
          protected void populateItem(ListItem<RoamDataModel> listItem) {
            RoamDataModel itemModel = listItem.getModelObject();
/*        List<eduoid> eduoidList = RoamDataModel.SchoolInfo(itemModel.getU_id());
        Label uname = new Label("uname", itemModel.getU_id());
        schoolname = new Label("schoolname",
            ObjectUtils.isEmpty(eduoidList) ? itemModel.getU_id()
                : eduoidList.get(0).getSchoolname());
        Label ip = new Label("ip_addr", itemModel.getIp_addr());
        Label sdt = new Label("s_dt", itemModel.getS_dt());
        Label edt = new Label("e_dt", itemModel.getE_dt());
        Label lkreason = new Label("lk_reason", itemModel.getLk_reason());
        Label lkstate = new Label("lk_state", itemModel.getLk_state());
        Label flow = new Label("flow", itemModel.getFlow());
        Label wlan_user = new Label("wlan_user", itemModel.getWlan_user());
        */

            Label uname = new Label("uname", "895");
            Label schoolname = new Label("schoolname", "教育局-教網中心無線網路");
            Label ip = new Label("ip_addr", "127.0.0.1");
            Label sdt = new Label("s_dt", "2021-01-01 00:00:00");
            Label edt = new Label("e_dt", "2021-01-01 00:00:00");
            Label lkreason = new Label("lk_reason", "IPS");
            Label lkstate = new Label("lk_state", "0");
            Label flow = new Label("flow", "1");
            Label wlan_user = new Label("wlan_user", "wlan_user");

            listItem.add(uname);
            listItem.add(schoolname);
            listItem.add(ip);
            listItem.add(sdt);
            listItem.add(edt);
            listItem.add(lkreason);
            listItem.add(lkstate);
            listItem.add(flow);
            listItem.add(wlan_user);
          }
        };
    webMarkupContainer = new WebMarkupContainer("data-container");
    webMarkupContainer.setOutputMarkupId(true);
    dataForm = new StatelessForm<>("dataForm");
    dataForm.setOutputMarkupId(true);
    dataForm.add(dataListView);

    webMarkupContainer.add(dataForm);

  }

  @Override
  protected void onInitialize() {
    super.onInitialize();
    add(webMarkupContainer.setEscapeModelStrings(false));
  }


  public static ListView<RoamDataModel> createListView(String id, RoamDataModel dataModel) {
    return new ListView<RoamDataModel>(id, Collections.singletonList(dataModel)) {
      @Override
      protected void populateItem(ListItem<RoamDataModel> listItem) {
        RoamDataModel itemModel = listItem.getModelObject();
        List<eduoid> eduoidList = RoamDataModel.SchoolInfo(itemModel.getU_id());
/*      Label uname = new Label("uname", itemModel.getU_id());
        Label schoolname = new Label("schoolname",
            ObjectUtils.isEmpty(eduoidList) ? itemModel.getU_id()
                : eduoidList.get(0).getSchoolname());
        Label ip = new Label("ip_addr", itemModel.getIp_addr());
        Label sdt = new Label("s_dt", itemModel.getS_dt());
        Label edt = new Label("e_dt", itemModel.getE_dt());
        Label lkreason = new Label("lk_reason", itemModel.getLk_reason());
        Label lkstate = new Label("lk_state", itemModel.getLk_state());
        Label flow = new Label("flow", itemModel.getFlow());*/

        //test data
/*        Label uname = new Label("uname", "895");
        Label schoolname = new Label("schoolname", "教育局-教網中心無線網路");
        Label ip = new Label("ip_addr", "127.0.0.1");
        Label sdt = new Label("s_dt", "2021-01-01 00:00:00");
        Label edt = new Label("e_dt", "2021-01-01 00:00:00");
        Label lkreason = new Label("lk_reason", "IPS");
        Label lkstate = new Label("lk_state", "0");
        Label flow = new Label("flow", "1");

        listItem.add(uname);
        listItem.add(schoolname);
        listItem.add(ip);
        listItem.add(sdt);
        listItem.add(edt);
        listItem.add(lkreason);
        listItem.add(lkstate);
        listItem.add(flow);

 */

      }
    };
  }
}




