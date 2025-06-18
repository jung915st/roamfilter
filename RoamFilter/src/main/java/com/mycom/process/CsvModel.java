package com.mycom.process;

import java.io.Serializable;

public class CsvModel implements Serializable {

  private String time;
  private String device;
  private String hitCount;
  private String event;
  private String severity;
  private String srcIp;
  private String srcPort;
  private String dstIp;
  private int dstPort;
  private int action;
  private int session;
  private int packet;
  private int byteCount;
  private String srcNatIp;
  private String srcNatPort;
  private String srcIntf;
  private int policyId;
  private String srcMac;
  private String status;
  private String srcHost;
  private String src_user;//blocked user name
  private String dst_user;
  private String application;
  private String agent;
  private String logTime;
  private String counter1;
  private String deviceName;
  private String netflowReason; // Store netflow lk_reason for fallback when event is empty

  public String getSrc_user() {
    return src_user;
  }

  public void setSrc_user(String src_user) {
    this.src_user = src_user;
  }

  public String getDst_user() {
    return dst_user;
  }

  public void setDst_user(String dst_user) {
    this.dst_user = dst_user;
  }

  public String getTime() {
    return time;
  }

  public void setTime(String time) {
    this.time = time;
  }

  public String getDevice() {
    return device;
  }

  public void setDevice(String device) {
    this.device = device;
  }

  public String getHitCount() {
    return hitCount;
  }

  public void setHitCount(String hitCount) {
    this.hitCount = hitCount;
  }

  public String getEvent() {
    return event;
  }

  public void setEvent(String event) {
    this.event = event;
  }

  public String getSeverity() {
    return severity;
  }

  public void setSeverity(String severity) {
    this.severity = severity;
  }

  public String getSrcIp() {
    return srcIp;
  }

  public void setSrcIp(String srcIp) {
    this.srcIp = srcIp;
  }

  public String getSrcPort() {
    return srcPort;
  }

  public void setSrcPort(String srcPort) {
    this.srcPort = srcPort;
  }

  public String getDstIp() {
    return dstIp;
  }

  public void setDstIp(String dstIp) {
    this.dstIp = dstIp;
  }

  public int getDstPort() {
    return dstPort;
  }

  public void setDstPort(int dstPort) {
    this.dstPort = dstPort;
  }

  public int getAction() {
    return action;
  }

  public void setAction(int action) {
    this.action = action;
  }

  public int getSession() {
    return session;
  }

  public void setSession(int session) {
    this.session = session;
  }

  public int getPacket() {
    return packet;
  }

  public void setPacket(int packet) {
    this.packet = packet;
  }

  public int getByteCount() {
    return byteCount;
  }

  public void setByteCount(int byteCount) {
    this.byteCount = byteCount;
  }

  public String getSrcNatIp() {
    return srcNatIp;
  }

  public void setSrcNatIp(String srcNatIp) {
    this.srcNatIp = srcNatIp;
  }

  public String getSrcNatPort() {
    return srcNatPort;
  }

  public void setSrcNatPort(String srcNatPort) {
    this.srcNatPort = srcNatPort;
  }

  public String getSrcIntf() {
    return srcIntf;
  }

  public void setSrcIntf(String srcIntf) {
    this.srcIntf = srcIntf;
  }

  public int getPolicyId() {
    return policyId;
  }

  public void setPolicyId(int policyId) {
    this.policyId = policyId;
  }

  public String getSrcMac() {
    return srcMac;
  }

  public void setSrcMac(String srcMac) {
    this.srcMac = srcMac;
  }

  public String getStatus() {
    return status;
  }

  public void setStatus(String status) {
    this.status = status;
  }

  public String getSrcHost() {
    return srcHost;
  }

  public void setSrcHost(String srcHost) {
    this.srcHost = srcHost;
  }

  public String getApplication() {
    return application;
  }

  public void setApplication(String application) {
    this.application = application;
  }

  public String getAgent() {
    return agent;
  }

  public void setAgent(String agent) {
    this.agent = agent;
  }

  public String getLogTime() {
    return logTime;
  }

  public void setLogTime(String logTime) {
    this.logTime = logTime;
  }

  public String getCounter1() {
    return counter1;
  }

  public void setCounter1(String counter1) {
    this.counter1 = counter1;
  }

  public String getDeviceName() {
    return deviceName;
  }

  public void setDeviceName(String deviceName) {
    this.deviceName = deviceName;
  }

  public String getNetflowReason() {
    return netflowReason;
  }

  public void setNetflowReason(String netflowReason) {
    this.netflowReason = netflowReason;
  }

  public String toString() {
    return
        "CsvModel [time=" + time + ", device=" + device + ", hitCount=" + hitCount
            + ", event=" + event + ", severity=" + severity + ", srcIp=" + srcIp + ", srcPort="
            + srcPort
            + ", dstIp=" + dstIp + ", dstPort=" + dstPort + ", action=" + action + ", session="
            + session
            + ", packet=" + packet + ", byteCount=" + byteCount + ", srcNatIp=" + srcNatIp
            + ", srcNatPort=" + srcNatPort
            + ", srcIntf=" + srcIntf + ", policyId=" + policyId + ", srcMac=" + srcMac + ", status="
            + status + ", srcHost=" + srcHost
            + ", application=" + application + ", agent=" + agent + ", logTime=" + logTime
            + ", counter1=" + counter1 + ", deviceName=" + deviceName + ", netflowReason=" + netflowReason + "]";
  }


}
