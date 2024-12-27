package com.mycom.process;

import com.mycom.services.DaoManager;
import java.util.List;

public class DataHandler {

  public static RoamDataModel getRoamDataByUID(String id) {
    DaoManager dao = new DaoManager("data.properties");
    return dao.CheckDataByUID(id);
  }

  public static RoamDataModel getRoamDataByIP(String ip) {
    DaoManager dao = new DaoManager("data.properties");
    return dao.CheckDataByIP(ip);
  }

}
