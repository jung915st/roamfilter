package com.mycom.services;

import com.mycom.process.RoamDataModel;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.apache.commons.configuration2.Configuration;
import org.apache.commons.configuration2.FileBasedConfiguration;
import org.apache.commons.configuration2.PropertiesConfiguration;
import org.apache.commons.configuration2.builder.ReloadingFileBasedConfigurationBuilder;
import org.apache.commons.configuration2.builder.fluent.Parameters;
import org.apache.commons.configuration2.convert.DefaultListDelimiterHandler;
import org.apache.commons.configuration2.ex.ConfigurationException;
import org.apache.commons.configuration2.reloading.PeriodicReloadingTrigger;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.sql.DataSource;
import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Iterator;
import java.util.Properties;
import com.mycom.utils.utils;

public class DaoManager {
    private static final Logger logger = LoggerFactory.getLogger(DaoManager.class);
    
    private DataSource datasource;
    private Connection connection;
    private Configuration properties;
    private String DBUsername;
    private String DBPassword;
    private boolean UseJNDI;
    private String JNDIUrl;
    private String ConnectionString;
    private String BASE_PROP_DIR = "/opt/settings/";

    public DaoManager (String propfile) {
        try {

            File propertiesFile = new File(BASE_PROP_DIR.concat(propfile));
            if (!propertiesFile.exists()) {
                propertiesFile = new File(propfile);
            }
            Parameters parameters = new Parameters();
            ReloadingFileBasedConfigurationBuilder<FileBasedConfiguration> builder =
                    new ReloadingFileBasedConfigurationBuilder<FileBasedConfiguration>(PropertiesConfiguration.class)
                            .configure(parameters.fileBased()
                                    .setListDelimiterHandler(new DefaultListDelimiterHandler(','))
                                    .setFile(propertiesFile)
                            );

            properties = builder.getConfiguration();
            UseJNDI = properties.getBoolean("usejndi");
            DBUsername = properties.getString("dbusername");
            DBPassword = properties.getString("dbpassword");
            ConnectionString = properties.getString("connectionstring");

            Iterator<String> keys = properties.getKeys();
            while (keys.hasNext()) {
                String key = keys.next();
                logger.info("DB Properties : {} - {}", key, properties.getString(key));
            }

            if (UseJNDI) {
                JNDIUrl = properties.getString("jndiurl");
                try {
                    InitialContext ctx = new InitialContext();
                    this.datasource = (DataSource) ctx.lookup(JNDIUrl);
                } catch (NamingException e) {
                    logger.error(e.getMessage());
                }
            }
        } catch (ConfigurationException ex) {
            logger.error(ex.getLocalizedMessage());
        }
    }

    /*
     * 開啟資料庫連線
     * @throws SQLException
     */
    public final void open() throws SQLException {
        try {
            if (this.connection == null || this.connection.isClosed()) {
                synchronized (DaoManager.class) {
                    if (UseJNDI) {
                        this.connection = datasource.getConnection();
                    } else {
                        Properties connectionProps = new Properties();
                        connectionProps.put("user", this.DBUsername);
                        connectionProps.put("password", this.DBPassword);

                        this.connection = DriverManager.getConnection(this.ConnectionString,
                                connectionProps);
                    }
                }
            }
        } catch (SQLException e) {
            logger.error(e.getMessage());
            throw e;
        }
    }


    /*
     * 閉閉資料庫連線
     * @throws SQLException
     */
    public final void close() throws SQLException {
        try {
            if (this.connection != null || !this.connection.isClosed()) {
                synchronized (DaoManager.class) {
                    this.connection.close();
                }
            }
        } catch (SQLException e) {
            logger.error(e.getMessage());
            throw e;
        }
    }

    public final Connection getConnection() {
        return this.connection;
    }

    public RoamDataModel CheckDataByUID(String uid) {
        RoamDataModel rdh = new RoamDataModel();
        PreparedStatement pstmt = null;
        ResultSet result = null;
        String sql = "select * from tcweb_net where u_id = ? ";
        try {
            open();
            // Do something with the connection
            pstmt = getConnection().prepareStatement(sql);
            pstmt.setString(1, uid);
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
                rdh.setWlan_user(utils.ifEmpty(result.getString("wlan_user")));
                String logString = utils.ifEmpty(result.getString("log"));
                rdh.setLog(List.of(logString.split("\n")));
            }

        } catch (SQLException e) {
            logger.error(e.getMessage());
        } finally {
            try {
                close();
            } catch (SQLException e) {
                logger.error(e.getMessage());
            }
        }
        return rdh;
    }


    public RoamDataModel CheckDataByIP(String ip) {
        RoamDataModel rdh = new RoamDataModel();
        PreparedStatement pstmt = null;
        ResultSet result = null;
        String sql = "select * from tcweb_net where  ip_addr = ? ";
        try {
            open();
            // Do something with the connection
            pstmt = getConnection().prepareStatement(sql);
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
                rdh.setWlan_user(utils.ifEmpty(result.getString("wlan_user")));
                String logString = utils.ifEmpty(result.getString("log"));
                rdh.setLog(List.of(logString.split("\n")));
            }

        } catch (SQLException e) {
            logger.error(e.getMessage());
        } finally {
            try {
                close();
            } catch (SQLException e) {
                logger.error(e.getMessage());
            }
        }
        return rdh;
    }

    public List<RoamDataModel> CheckData() {
        List<RoamDataModel> rdhList = null;
        PreparedStatement pstmt = null;
        ResultSet result = null;
        String sql = "select * from tcweb_net where u_id = 895 ";
        try {
            open();
            // Do something with the connection
            pstmt = getConnection().prepareStatement(sql);
            result = pstmt.executeQuery();
            while (result.next()) {
                RoamDataModel rdh = new RoamDataModel();
                rdh.setLk_pid_id(result.getString("lk_pid_id"));
                rdh.setIp_addr(result.getString("ip_addr"));
                rdh.setU_id(result.getString("u_id"));
                rdh.setS_dt(result.getString("s_dt"));
                rdh.setE_dt(result.getString("e_dt"));
                rdh.setLk_reason(result.getString("lk_reason"));
                rdh.setLk_state(result.getString("lk_state"));
                rdh.setFlow(result.getString("flow"));
                rdh.setWlan_user(utils.ifEmpty(result.getString("wlan_user")));
                String logString = utils.ifEmpty(result.getString("log"));
                rdh.setLog(List.of(logString.split("\n")));
                rdhList.add(rdh);
            }

        } catch (SQLException e) {
            logger.error(e.getMessage());
        } finally {
            try {
                close();
            } catch (SQLException e) {
                logger.error(e.getMessage());
            }
        }
        return rdhList;
    }
}
