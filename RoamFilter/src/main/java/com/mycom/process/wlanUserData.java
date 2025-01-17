package com.mycom.process;

import java.io.Serializable;

public class wlanUserData implements Serializable {

  private String wlanUser;
  private String srcUser;
  private String dstUser;
  private static final long serialVersionUID = 2616076958596634553L;

  private String event;

  public String getWlanUser() {
    return wlanUser;
  }

  public void setWlanUser(String wlanUser) {
    this.wlanUser = wlanUser;
  }

  public String getSrcUser() {
    return srcUser;
  }

  public void setSrcUser(String srcUser) {
    this.srcUser = srcUser;
  }

  public String getDstUser() {
    return dstUser;
  }

  public void setDstUser(String dstUser) {
    this.dstUser = dstUser;
  }

  public String getEvent() {
    return event;
  }

  public void setEvent(String event) {
    this.event = event;
  }

  @Override
  public String toString() {
    return "WlanUserData{" +
        "wlanUser='" + wlanUser + '\'' +
        ", srcUser='" + srcUser + '\'' +
        ", dstUser='" + dstUser + '\'' +
        '}';
  }

}
