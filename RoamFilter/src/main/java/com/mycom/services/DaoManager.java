package com.mycom.services;

import com.mycom.model.NetflowData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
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
    //private static final String MYSQLURL = "jdbc:mysql://mysql:3300/tcweb_net?useSSL=false";

    public DaoManager(String propfile) {

        try {

            File propertiesFile = new File("/opt/settings/".concat(propfile));
            //File propertiesFile = new File("/app/".concat(propfile));
            if (!propertiesFile.exists()) {
                //propertiesFile = new File(propfile);
                logger.info("Properties file not found:" + propertiesFile.getAbsolutePath());
                throw new ConfigurationException(
                    "Properties file not found:" + propertiesFile.getAbsolutePath());
            }
            Parameters parameters = new Parameters();
            ReloadingFileBasedConfigurationBuilder<FileBasedConfiguration> builder =
                    new ReloadingFileBasedConfigurationBuilder<FileBasedConfiguration>(PropertiesConfiguration.class)
                            .configure(parameters.fileBased()
                                    .setListDelimiterHandler(new DefaultListDelimiterHandler(','))
                                    .setFile(propertiesFile)
                            );

            this.properties = builder.getConfiguration();
            this.UseJNDI = properties.getBoolean("usejndi");
            this.DBUsername = properties.getString("dbusername");
            this.DBPassword = properties.getString("dbpassword");
            this.ConnectionString = properties.getString("connectionstring");

            Iterator<String> keys = this.properties.getKeys();
            while (keys.hasNext()) {
                String key = keys.next();
                logger.info("DB Properties : {} - {}", key, this.properties.getString(key));
            }

            if (this.UseJNDI) {
                this.JNDIUrl = this.properties.getString("jndiurl");
                try {
                    InitialContext ctx = new InitialContext();
                    this.datasource = (DataSource) ctx.lookup(this.JNDIUrl);
                } catch (NamingException e) {
                    logger.error(e.getMessage());
                }
            }
        } catch (ConfigurationException ex) {
            logger.error(ex.getLocalizedMessage() + "error on reading properties file");
        }
/*        static {
            try {
                Class.forName("com.mysql.cj.jdbc.Driver");
            } catch (ClassNotFoundException e) {
                logger.error(e.getMessage()+"error on loading mysql driver");
            }
        }*/
    }

    /*
     * 開啟資料庫連線
     * @throws SQLException
     */
    public final void open() throws SQLException {
        if (this.properties == null) {
            logger.error("Properties not loaded");
            throw new SQLException("Properties not loaded");

        }
        try {
            if (this.connection == null || this.connection.isClosed()) {
                synchronized (DaoManager.class) {
                    if (this.UseJNDI) {
                        this.connection = this.datasource.getConnection();
                    } else {
                        Properties connectionProps = new Properties();
                        connectionProps.put("user", this.DBUsername);
                        //connectionProps.put("user", "root");
                        connectionProps.put("password", this.DBPassword);
                        //connectionProps.put("password", "my-secret-pw");

                        this.connection = DriverManager.getConnection(this.ConnectionString,
                            connectionProps);
                        /*this.connection = DriverManager.getConnection(
                            MYSQLURL, connectionProps);*/
                    }
                    logger.info("DB Connection opened");
                }
            }
        } catch (SQLException e) {
            logger.error(e.getMessage() + "database connection error");
            throw e;
        }
    }


    /*
     * 閉閉資料庫連線
     * @throws SQLException
     */
    public final void close() throws SQLException {
        if (this.connection != null) {
            try {
                if (!this.connection.isClosed()) {
                    synchronized (DaoManager.class) {
                        this.connection.close();
                        logger.info("DB Connection closed");
                    }
                }
            } catch (SQLException e) {
                logger.error(e.getMessage() + "error on closing connection");
                throw e;
            }
        }
    }

    public final Connection getConnection() {
        return this.connection;
    }

    public List<NetflowData> CheckDataByUID(String uid) {
        NetflowData data = new NetflowData();
        List<NetflowData> dataList = new ArrayList<>();
        PreparedStatement pstmt = null;
        ResultSet result = null;
        String sql = "select * from lk_ip4_in where u_id = ? ";
        try {
            open();
            // Do something with the connection
            pstmt = getConnection().prepareStatement(sql);
            pstmt.setString(1, uid);
            result = pstmt.executeQuery();
            if (result.next()) {
                data.setId(result.getLong("lk_p_id"));
                data.setIpAddress(result.getString("ip_addr"));
                data.setUnitId(result.getString("u_id"));
                data.setStartTime(result.getTimestamp("s_dt"));
                data.setEndTime(result.getTimestamp("e_dt"));
                data.setReason(result.getString("lk_reason"));
                data.setState(result.getString("lk_state"));
                data.setFlowCount(result.getInt("flow"));
                data.setWlanUser(utils.ifEmpty(result.getString("wlan_user")));
                data.setLockTime(result.getString("l_dt"));
                String logString = utils.ifEmpty(result.getString("log"));
                data.setLogEntries(List.of(logString.split("\n")));
                dataList.add(data);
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
        return dataList;
    }


    public List<NetflowData> CheckDataByIP(String ip) {
        NetflowData data = new NetflowData();
        List<NetflowData> dataList = new ArrayList<>();
        PreparedStatement pstmt = null;
        ResultSet result = null;
        String sql = "select * from lk_ip4_in where u_id = 895 and ip_addr = ? ";
        try {
            open();
            // Do something with the connection
            pstmt = getConnection().prepareStatement(sql);
            pstmt.setString(1, ip);
            result = pstmt.executeQuery();
            if (result.next()) {
                data.setId(result.getLong("lk_p_id"));
                data.setIpAddress(result.getString("ip_addr"));
                data.setUnitId(result.getString("u_id"));
                data.setStartTime(result.getTimestamp("s_dt"));
                data.setEndTime(result.getTimestamp("e_dt"));
                data.setReason(result.getString("lk_reason"));
                data.setState(result.getString("lk_state"));
                data.setFlowCount(result.getInt("flow"));
                data.setWlanUser(utils.ifEmpty(result.getString("wlan_user")));
                data.setLockTime(result.getString("l_dt"));
                String logString = utils.ifEmpty(result.getString("log"));
                data.setLogEntries(List.of(logString.split("\n")));
                dataList.add(data);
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
        return dataList;
    }
//check the data from the current month
    public List<NetflowData> CheckData() {
        List<NetflowData> dataList = new ArrayList<NetflowData>();
        PreparedStatement pstmt = null;
        ResultSet result = null;
        //get the data from the current month
        String sql = "SELECT * FROM lk_ip4_in WHERE u_id = 895 AND YEAR(s_dt) = YEAR(CURRENT_DATE()) AND MONTH(s_dt) = MONTH(CURRENT_DATE()) ORDER BY s_dt DESC";
        
        //get the data from the last month for testing
        //String sql = "SELECT * FROM lk_ip4_in WHERE u_id = 895 AND YEAR(s_dt) = YEAR(CURRENT_DATE() - INTERVAL 2 MONTH) AND MONTH(s_dt) = MONTH(CURRENT_DATE() - INTERVAL 2 MONTH) ORDER BY s_dt DESC";
        try {
            open();
            // Do something with the connection
            pstmt = getConnection().prepareStatement(sql);
            result = pstmt.executeQuery();
            while (result.next()) {
                NetflowData data = new NetflowData();
                data.setId(result.getLong("lk_p_id"));
                data.setIpAddress(result.getString("ip_addr"));
                data.setUnitId(result.getString("u_id"));
                data.setStartTime(result.getTimestamp("s_dt"));
                data.setEndTime(result.getTimestamp("e_dt"));
                data.setReason(result.getString("lk_reason"));
                data.setState(result.getString("lk_state"));
                data.setFlowCount(result.getInt("flow"));
                data.setWlanUser(utils.ifEmpty(result.getString("wlan_user")));
                data.setLockTime(result.getString("l_dt"));
                String logString = utils.ifEmpty(result.getString("log"));
                data.setLogEntries(List.of(logString.split("\n")));
                dataList.add(data);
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
        return dataList;
    }

  //lk_reason is the major parameter to filter the data
  //log contains the desip
  public List<NetflowData> CheckDataByReason(String reason, String ip) {
    List<NetflowData> dataList = new ArrayList<NetflowData>();
    PreparedStatement pstmt = null;
    ResultSet result = null;
    String sql = "select * from lk_ip4_in where u_id=895 and lk_reason = ? and ip_addr = ? ";
    try {
      open();
      // Do something with the connection
      pstmt = getConnection().prepareStatement(sql);
      pstmt.setString(1, reason);
      pstmt.setString(2, ip);
      result = pstmt.executeQuery();
      while (result.next()) {
        NetflowData data = new NetflowData();
        data.setId(result.getLong("lk_p_id"));
        data.setIpAddress(result.getString("ip_addr"));
        data.setUnitId(result.getString("u_id"));
        data.setStartTime(result.getTimestamp("s_dt"));
        data.setEndTime(result.getTimestamp("e_dt"));
        data.setReason(result.getString("lk_reason"));
        data.setState(result.getString("lk_state"));
        data.setFlowCount(result.getInt("flow"));
        data.setWlanUser(utils.ifEmpty(result.getString("wlan_user")));
        data.setLockTime(result.getString("l_dt"));
        String logString = utils.ifEmpty(result.getString("log"));
        data.setLogEntries(List.of(logString.split("\n")));
        dataList.add(data);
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
    return dataList;
  }

}
