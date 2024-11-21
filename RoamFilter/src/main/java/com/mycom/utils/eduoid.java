package com.mycom.utils;

import java.io.Serializable;
import java.util.List;
import org.apache.commons.lang3.builder.ReflectionToStringBuilder;

public class eduoid implements Serializable {
  private static final long serialVersionUID = -7180318835689043971L;
  private String eduid;
  private String schoolname;
  private String county;
  private String oid;
  private String tel;
  private String url;
  private String address;
  private String coordinates;
  private String year;
  private List<String> schoolsystem;

  public eduoid() {
  }

  public List<String> getSchoolsystem() {
    return this.schoolsystem;
  }

  public void setSchoolsystem(List<String> schoolsystem) {
    this.schoolsystem = schoolsystem;
  }

  public String getYear() {
    return this.year;
  }

  public void setYear(String year) {
    this.year = year;
  }

  public String getEduid() {
    return this.eduid;
  }

  public void setEduid(String eduid) {
    this.eduid = eduid;
  }

  public String getSchoolname() {
    return this.schoolname;
  }

  public void setSchoolname(String schoolname) {
    this.schoolname = schoolname;
  }

  public String getCounty() {
    return this.county;
  }

  public void setCounty(String county) {
    this.county = county;
  }

  public String getUrl() {
    return this.url;
  }

  public void setUrl(String url) {
    this.url = url;
  }

  public String getOid() {
    return this.oid;
  }

  public void setOid(String oid) {
    this.oid = oid;
  }

  public String getTel() {
    return this.tel;
  }

  public void setTel(String tel) {
    this.tel = tel;
  }

  public String getAddress() {
    return this.address;
  }

  public void setAddress(String address) {
    this.address = address;
  }

  public String getCoordinates() {
    return this.coordinates;
  }

  public void setCoordinates(String coordinates) {
    this.coordinates = coordinates;
  }

  public String toString() {
    return ReflectionToStringBuilder.toString(this);
  }

}
