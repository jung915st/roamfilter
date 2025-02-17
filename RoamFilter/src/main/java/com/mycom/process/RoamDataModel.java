package com.mycom.process;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mycom.services.DaoManager;
import com.mycom.utils.eduoid;
import java.io.IOException;
import java.io.Serializable;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.apache.http.HttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;
import com.mycom.services.ApiRequestHandler;

public class RoamDataModel implements Serializable {

  private static final long serialVersionUID = 2616076958596634553L;

  private String lk_ip4_in;
  private String lk_ip4_in_ips;
  //lk_ip4_mnt
  //lk_ip4_out
  //lk_ip4_out_Archives
  //lk_ip6_in
  //lk_ip6_in_ips
  //lk_ip6_out
  //m_attr
  //m_region
  //m_unit
  //m_unit_dns
  //m_unit_dns_check
  //m_unit_ip
  //m_unit_ip6
  //m_unit_ncserver
  //m_unit_ncserver_check
  //m_unit_net
  //m_unit_net_check


  private String lk_pid_id; //流水號
  private String ip_addr; //封鎖的IP
  //u_id = 895 is "單位名稱:教育局-教網中心無線網路"
  private String u_id;
  private String s_dt; //開始封鎖的時間
  private String e_dt; //解封鎖時間(未解時為0000)
  private String lk_reason; //封鎖類型[IPS]或netflow分析類型(有閾值)
  private String lk_state; //lk_state(int)判斷是否已解除封鎖0(解)1(封)
  private String flow; //flow發生次數
  private String wlan_user;
  private String l_dt; //lock時間
  private List<String> log; //紀錄ips log欄位資料

  public RoamDataModel() {
  }

  public String getLk_pid_id() {
    return lk_pid_id;
  }

  public void setLk_pid_id(String lk_pid_id) {
    this.lk_pid_id = lk_pid_id;
  }

  public String getIp_addr() {
    return ip_addr;
  }

  public void setIp_addr(String ip_addr) {
    this.ip_addr = ip_addr;
  }

  public String getU_id() {
    return u_id;
  }

  public void setU_id(String u_id) {
    this.u_id = u_id;
  }

  public String getS_dt() {
    return s_dt;
  }

  public void setS_dt(String s_dt) {
    this.s_dt = s_dt;
  }

  public String getE_dt() {
    return e_dt;
  }

  public void setE_dt(String e_dt) {
    this.e_dt = e_dt;
  }

  public String getLk_reason() {
    return lk_reason;
  }

  public void setLk_reason(String lk_reason) {
    this.lk_reason = lk_reason;
  }

  public String getLk_state() {
    return lk_state;
  }

  public void setLk_state(String lk_state) {
    this.lk_state = lk_state;
  }

  public String getFlow() {
    return flow;
  }

  public void setFlow(String flow) {
    this.flow = flow;
  }

  public String getWlan_user() {
    return wlan_user;
  }

  public void setWlan_user(String wlan_user) {
    this.wlan_user = wlan_user;
  }

  public String getL_dt() {
    return l_dt;
  }

  public void setL_dt(String l_dt) {
    this.l_dt = l_dt;
  }

  public List<String> getLog() {
    return log;
  }

  public void setLog(List<String> log) {
    this.log = log;
  }

  @Override
  public String toString() {
    return "RoamData{" +
        "lk_pid_id='" + lk_pid_id + '\'' +
        ", ip_addr='" + ip_addr + '\'' +
        ", u_id='" + u_id + '\'' +
        ", s_dt='" + s_dt + '\'' +
        ", e_dt='" + e_dt + '\'' +
        ", lk_reason='" + lk_reason + '\'' +
        ", lk_state='" + lk_state + '\'' +
        ", flow='" + flow + '\'' +
        ", wlan_user='" + wlan_user + '\'' +
        ", l_dt='" + l_dt + '\'' +
        ", log=" + log +
        '}';
  }

  public static List<eduoid> SchoolInfo(String schoolid) {
    List<eduoid> eduOids = new ArrayList<>();

    if (StringUtils.isNoneEmpty(schoolid)) {
      URI uri =
          URI.create(
              "https://oidc.tanet.edu.tw/moeresource/api/v2/eduoid/single/eduid/" + schoolid);
      try (CloseableHttpClient httpAsyncClient = HttpClients.createDefault()) {
        HttpGet httpGet = new HttpGet(uri);
        HttpResponse response = httpAsyncClient.execute(httpGet);
        int statusCode = response.getStatusLine().getStatusCode();
        if (statusCode == 200) {
          String result = EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8);
          ObjectMapper objectMapper = new ObjectMapper();
          eduOids = objectMapper.readValue(result, new TypeReference<>() {
          });
        }
      } catch (IOException e) {
        throw new RuntimeException(e);
      }
    }
    return eduOids;
  }

  public static List<RoamDataModel> getRoamDataByUID(String id) {
    DaoManager dao = new DaoManager("db.properties");
    return dao.CheckDataByUID(id);
  }

  public static List<RoamDataModel> getRoamDataByIP(String ip) {
    DaoManager dao = new DaoManager("db.properties");
    return dao.CheckDataByIP(ip);
  }

  public static List<CsvModel> getCsvData() throws Exception {
    //DaoManager dao = new DaoManager("db.properties");
    List<RoamDataModel> flowdata = DataHandler.getDataList();
    List<CsvModel> csvData = new ArrayList<>();
    ApiRequestHandler requestHandler = new ApiRequestHandler();
    for (RoamDataModel roamData : flowdata) {
      String stime = roamData.getS_dt();
      String etime = roamData.getE_dt();
      csvData = requestHandler.retrieveCsvData(stime, etime);
    }


    return csvData;
  }


}
