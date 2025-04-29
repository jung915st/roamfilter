package com.mycom.utils;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mycom.model.NetflowData;
import com.mycom.services.DaoManager;

public class ipFilter implements Serializable {

  private static final long serialVersionUID = 1L;
  private static final Logger logger = LoggerFactory.getLogger(ipFilter.class);
  private final DaoManager daoManager;

  public ipFilter() {
    this.daoManager = new DaoManager("db.properties");
  }

  public List<NetflowData> CheckDataByIP(String ip) {
    List<NetflowData> dataList = new ArrayList<>();
    try {
      if (StringUtils.isNotEmpty(ip)) {
        dataList = daoManager.CheckDataByIP(ip);
        logger.info("Found {} records for IP {}", dataList.size(), ip);
      } else {
        logger.warn("Empty IP provided for CheckDataByIP");
      }
    } catch (Exception e) {
      logger.error("Error checking data by IP {}: {}", ip, e.getMessage(), e);
    }
    return dataList;
  }
}
