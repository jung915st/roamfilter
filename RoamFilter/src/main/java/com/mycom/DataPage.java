package com.mycom;

import com.mycom.model.NetflowData;
import com.mycom.utils.eduoid;
import java.util.Collections;
import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.markup.html.panel.Panel;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.form.StatelessForm;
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
  private WebMarkupContainer formlist;
  private WebMarkupContainer container;
  private StatelessForm<NetflowData> dataForm;
  private DataView<NetflowData> dataView;
  //private final LoadableDetachableModel<List<NetflowData>> listLoadableDetachableModel;
  private Label htmLabel;
  public LoadableDetachableModel<List<NetflowData>> listLoadableDetachableModel;

  public DataPage(final PageParameters parameters, final List<NetflowData> dataModel) {
    super(parameters);
    // TODO Add your page's components here
    //add(new Label("version", getApplication().getFrameworkSettings().getVersion()));
    //add(createListView("utitle", dataList.get(0));
    List<NetflowData> data = dataModel;
    //List<NetflowData> dataList = Collections.singletonList(
    //    DataHandler.getRoamData(data.getIp_addr()));

    container = new WebMarkupContainer("container");
    container.setOutputMarkupId(true);
    add(container);
    htmLabel = new Label("htmlid", "");
    htmLabel.setEscapeModelStrings(false);
    ListView<NetflowData> listView = new ListView<NetflowData>("utitle", data) {

          @Override
      protected void populateItem(ListItem<NetflowData> listItem) {
        NetflowData itemModel = listItem.getModelObject();
        /*        List<eduoid> eduoidList = NetflowData.SchoolInfo(itemModel.getUnitId());
        StringBuilder eduoidBuilder = new StringBuilder();
        for (eduoid edu : eduoidList) {
          eduoidBuilder.append("<p>").append(edu.getOid()).append(": ").append(edu.getCh_name())
              .append("</p>");
        }
        eduoidBuilder.append(itemModel.getU_id());*/
        Label uid = new Label("uid", itemModel.getUnitId());

        //Use the school name to show the data
        listItem.add(uid);

        Label sdt = new Label("sdt", itemModel.getStartTimeAsString());
            listItem.add(sdt);
        listItem.add(
            new Label("ip", itemModel.getIpAddress()));
        listItem.add(
            new Label("log", itemModel.getLogEntries() != null ? 
                String.join(", ", itemModel.getLogEntries()) : ""));
        listItem.add(
            new Label("lk_reason", itemModel.getReason()));
      }
    };

    listView.setOutputMarkupId(true);
    listView.setReuseItems(true);
    container.add(listView);
    container.add(htmLabel);
    container.add(new Label("id", "School Information"));

  }

  @Override
  protected void onInitialize() {
    super.onInitialize();
    add(container.setEscapeModelStrings(false));
  }


  public static ListView<NetflowData> createListView(String id, NetflowData dataModel) {
    return new ListView<NetflowData>(id, Collections.singletonList(dataModel)) {
      @Override
      protected void populateItem(ListItem<NetflowData> listItem) {
        NetflowData itemModel = listItem.getModelObject();
        List<eduoid> eduoidList = NetflowData.getSchoolInfo(itemModel.getUnitId());
        StringBuilder eduoidBuilder = new StringBuilder();
        for (eduoid edu : eduoidList) {
          eduoidBuilder.append("<p>").append(edu.getOid()).append(": ").append(edu.getSchoolname())
              .append("</p>");
        }
        Label uid = new Label("uid", eduoidBuilder.toString() + itemModel.getUnitId());

        //Use the school name to show the data
        uid.setEscapeModelStrings(false);
        listItem.add(uid);

        Label sdt = new Label("sdt", itemModel.getStartTimeAsString());
        listItem.add(sdt);
        listItem.add(
            new Label("ip", itemModel.getIpAddress()));
        listItem.add(
            new Label("log", itemModel.getLogEntries() != null ? 
                String.join(", ", itemModel.getLogEntries()) : ""));
        listItem.add(
            new Label("lk_reason", itemModel.getReason()));
      }
    };
  }
}




