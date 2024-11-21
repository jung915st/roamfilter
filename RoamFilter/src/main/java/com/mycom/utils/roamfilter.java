package com.mycom.utils;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.apache.commons.lang3.StringUtils;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mycom.services.DaoManager;

import com.mycom.process.RoamDataModel;

public class roamfilter extends DaoManager{
    private static final Logger logger = LoggerFactory.getLogger(roamfilter.class);
    public roamfilter() {super("roamfilter.properties");}
    public void init() {
        logger.info("RoamFilter init");
    }

    public RoamDataModel CheckData(String ip) {
        RoamDataModel rdh = new RoamDataModel();
        PreparedStatement pstmt = null;
        ResultSet result;
        String sql = "SELECT * FROM roam_data WHERE ip_addr = ?";
        try {
            open();
            pstmt = getConnection().prepareStatement(sql);
            logger.info("DB connected: sql={}", sql);
            pstmt.setString(1, ip);
            result = pstmt.executeQuery();
            if (result.next()) {
                rdh.setLk_pid_id(result.getString("lk_pid_id"));
                rdh.setIp_addr(result.getString("ip_addr"));
                rdh.setU_id(result.getString("u_id"));
                rdh.setS_dt(result.getString("s_dt"));
                rdh.setE_dt(result.getString("e_dt"));
                rdh.setLk_reason(result.getString("lk_reason"));
                rdh.setLk_state(result.getString("lk_state"));
                rdh.setFlow(result.getString("flow"));
                String logString = result.getString("log");
                List<String> logList = Arrays.asList(logString.split(","));
                rdh.setLog(logList);
            }
        }
        catch (Exception e) {
            logger.error("Error: {}", e.getMessage());
        }
        finally {
            try {
                close();
            } catch (SQLException e) {
                // TODO Auto-generated catch block
                e.printStackTrace();
            }
        }
        return rdh;
    }


    
}
