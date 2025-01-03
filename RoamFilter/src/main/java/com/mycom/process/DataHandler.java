package com.mycom.process;

import com.mycom.services.DaoManager;
import java.util.Collections;
import java.util.List;

public class DataHandler {

  public DataHandler() {

  }

  public static RoamDataModel getRoamDataByUID(String id) {
    DaoManager dao = new DaoManager("data.properties");
    return dao.CheckDataByUID(id);
  }

  public static RoamDataModel getRoamDataByIP(String ip) {
    DaoManager dao = new DaoManager("data.properties");
    return dao.CheckDataByIP(ip);
  }

  public static List<RoamDataModel> getDataListByIP(String ip) {
    DaoManager dao = new DaoManager("data.properties");
    return Collections.singletonList(dao.CheckDataByIP(ip));
  }

  public static List<RoamDataModel> getDataListByUID(String id) {
    DaoManager dao = new DaoManager("data.properties");
    return Collections.singletonList(dao.CheckDataByUID(id));
  }

  //get u_id = 895 教網中心無線網路
  public static List<RoamDataModel> getDataList() {
    DaoManager dao = new DaoManager("data.properties");
    return dao.CheckData();
  }

}
