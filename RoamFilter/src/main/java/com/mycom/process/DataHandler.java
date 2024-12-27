package com.mycom.process;

import com.mycom.services.DaoManager;
import java.util.List;

public class DataHandler {

  public static RoamDataModel getRoamData(String id) {
    DaoManager dao = new DaoManager("data.properties");
    return dao.CheckRoamData(id);
  }

}
