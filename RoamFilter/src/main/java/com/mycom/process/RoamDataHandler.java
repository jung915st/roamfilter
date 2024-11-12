package com.mycom.process;

import java.io.Serializable;
import java.util.List;

public class RoamDataHandler implements Serializable {

  private static final long serialVersionUID = 2616076958596634553L;

  private String lk_pid_id; //流水號
  private String ip_addr; //封鎖的IP
  //u_id = 895 is "單位名稱:教育局-教網中心無線網路"
  private String u_id;
  private String s_dt; //開始封鎖的時間
  private String e_dt; //解封鎖時間(未解時為0000)
  private String lk_reason; //封鎖類型[IPS]或netflow分析類型(有閾值)
  private String lk_state; //lk_state(int)判斷是否已解除封鎖0(解)1(封)
  private String flow; //flow發生次數
  private List log; //紀錄ips log欄位資料

  public RoamDataHandler() {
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

  public List getLog() {
    return log;
  }

  public void setLog(List log) {
    this.log = log;
  }

  @Override
  public String toString() {
    return "RoamDataHandler{" +
        "lk_pid_id='" + lk_pid_id + '\'' +
        ", ip_addr='" + ip_addr + '\'' +
        ", u_id='" + u_id + '\'' +
        ", s_dt='" + s_dt + '\'' +
        ", e_dt='" + e_dt + '\'' +
        ", lk_reason='" + lk_reason + '\'' +
        ", lk_state='" + lk_state + '\'' +
        ", flow='" + flow + '\'' +
        ", log=" + log +
        '}';
  }

}
