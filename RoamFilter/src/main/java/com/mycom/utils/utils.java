package com.mycom.utils;

import org.apache.commons.lang3.StringUtils;

public class utils {

  public static String ifEmpty(String str) {

    if (StringUtils.isEmpty(str)) {
      return "";
    }
    return str;
  }

}
