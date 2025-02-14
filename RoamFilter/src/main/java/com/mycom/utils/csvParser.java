package com.mycom.utils;

import com.mycom.process.CsvModel;
import com.opencsv.CSVReader;
import java.io.Serializable;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

public class csvParser implements Serializable {

  public List<CsvModel> parseCsvResponse(String response) throws Exception {
    List<CsvModel> csvecords = new ArrayList<>();
    try (CSVReader csvReader = new CSVReader(new StringReader(response))) {
      String[] values = null;
      while ((values = csvReader.readNext()) != null) {
        CsvModel csvModel = new CsvModel();
        csvModel.setTime(values[0]);
        csvModel.setDevice(values[1]);
        csvModel.setHitCount(Integer.parseInt(values[2]));
        csvModel.setEvent(values[5]);
        csvModel.setSeverity(values[6]);
        csvModel.setSrcIp(values[7]);
        csvModel.setSrcPort(Integer.parseInt(values[9]));
        csvModel.setDstIp(values[10]);
        csvModel.setSrcNatIp(values[17]);
        csvModel.setSrcNatPort(Integer.parseInt(values[19]));
        csvModel.setSrcIntf(values[21]);
        csvModel.setSrcMac(values[26]);
        csvModel.setSrcHost(values[28]);
        csvModel.setSrc_user(values[32]);//src_user is the eduroam username
        csvModel.setDst_user(values[33]);
        csvModel.setAgent(values[38]);
        csvModel.setLogTime(values[45]);
        csvModel.setDeviceName(values[50]);
        csvecords.add(csvModel);
      }
    } catch (Exception e) {
      throw new Exception("Error parsing CSV response: " + e.getMessage());
    }
    return null;
  }

}
