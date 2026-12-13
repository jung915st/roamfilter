package com.mycom.services;

import com.mycom.process.RoamDataModel;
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
import com.mycom.utils.DbErrorSummary;
import com.mycom.utils.EnvPlaceholderResolver;
import com.mycom.utils.utils;

/**
 * Database Access Manager for querying lk_ip4_in table.
 * 
 * IMPORTANT FILTERING RULES:
 * - Methods used for IPS/netflow data (CheckData, CheckDataByMonth, CheckDataByIP, etc.) 
 *   ALWAYS filter by "lk_reason LIKE '%[IPS]%'" to ensure only IPS-related records are returned.
 * - These filtered records are used to form ncloud API requests where the event keyword 
 *   is extracted by removing the [IPS] prefix from lk_reason.
 * - General lookup methods (CheckDataByUID) do NOT filter by [IPS] as they serve broader purposes.
 */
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
    private String lastError;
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
            this.DBUsername = EnvPlaceholderResolver.resolve(properties.getString("dbusername"));
            this.DBPassword = EnvPlaceholderResolver.resolve(properties.getString("dbpassword"));
            this.ConnectionString = EnvPlaceholderResolver.resolve(properties.getString("connectionstring"));

            Iterator<String> keys = this.properties.getKeys();
            while (keys.hasNext()) {
                String key = keys.next();
                String logValue = key.toLowerCase().contains("password") ? "****" : this.properties.getString(key);
                logger.info("DB Properties : {} - {}", key, logValue);
            }

            if (this.UseJNDI) {
                this.JNDIUrl = EnvPlaceholderResolver.resolve(this.properties.getString("jndiurl"));
                try {
                    InitialContext ctx = new InitialContext();
                    this.datasource = (DataSource) ctx.lookup(this.JNDIUrl);
                } catch (NamingException e) {
                    this.lastError = DbErrorSummary.formatBriefError("Netflow MySQL", this.JNDIUrl, e);
                    logger.error(e.getMessage(), e);
                }
            }
        } catch (ConfigurationException ex) {
            this.lastError = DbErrorSummary.formatBriefError("Netflow MySQL", propfile, ex);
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

    public String getLastError() {
        return this.lastError;
    }

    public String getConnectionTarget() {
        if (this.UseJNDI && this.JNDIUrl != null && !this.JNDIUrl.trim().isEmpty()) {
            return this.JNDIUrl.trim();
        }
        return DbErrorSummary.extractSafeTarget(this.ConnectionString);
    }

    /*
     * 開啟資料庫連線
     * @throws SQLException
     */
    public final void open() throws SQLException {
        if (this.properties == null) {
            SQLException ex = new SQLException("Properties not loaded");
            if (this.lastError == null) {
                this.lastError = DbErrorSummary.formatBriefError("Netflow MySQL", "db.properties", ex);
            }
            logger.error("Properties not loaded");
            throw ex;

        }
        try {
            if (this.connection == null || this.connection.isClosed()) {
                synchronized (DaoManager.class) {
                    if (this.UseJNDI) {
                        this.connection = this.datasource.getConnection();
                    } else {
                        Properties connectionProps = new Properties();
                        connectionProps.put("user", this.DBUsername);
                        connectionProps.put("password", this.DBPassword);

                        this.connection = DriverManager.getConnection(this.ConnectionString,
                            connectionProps);
                        /*this.connection = DriverManager.getConnection(
                            MYSQLURL, connectionProps);*/
                    }
                    this.lastError = null;
                    logger.info("DB Connection opened");
                }
            }
        } catch (SQLException e) {
            this.lastError = DbErrorSummary.formatBriefError("Netflow MySQL", getConnectionTarget(), e);
            logger.error("Database connection error ({}): {}", getConnectionTarget(), e.getMessage(), e);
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

    public List<RoamDataModel> CheckDataByUID(String uid) {
        RoamDataModel rdh = new RoamDataModel();
        List<RoamDataModel> rdhList = new ArrayList<>();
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
                rdh.setLk_pid_id(result.getString("lk_p_id"));
                rdh.setIp_addr(result.getString("ip_addr"));
                rdh.setU_id(result.getString("u_id"));
                rdh.setS_dt(result.getString("s_dt"));
                rdh.setE_dt(result.getString("e_dt"));
                rdh.setLk_reason(result.getString("lk_reason"));
                rdh.setLk_state(result.getString("lk_state"));
                rdh.setFlow(result.getString("flow"));
                rdh.setWlan_user(utils.ifEmpty(result.getString("wlan_user")));
                rdh.setL_dt(result.getString("l_dt"));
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


    public List<RoamDataModel> CheckDataByIP(String ip) {
        RoamDataModel rdh = new RoamDataModel();
        List<RoamDataModel> rdhList = new ArrayList<>();
        PreparedStatement pstmt = null;
        ResultSet result = null;
        String sql = "select * from lk_ip4_in where u_id = 895 and ip_addr = ? AND lk_reason LIKE '%[IPS]%'";
        try {
            open();
            // Do something with the connection
            pstmt = getConnection().prepareStatement(sql);
            pstmt.setString(1, ip);
            result = pstmt.executeQuery();
            if (result.next()) {
                rdh.setLk_pid_id(result.getString("lk_p_id"));
                rdh.setIp_addr(result.getString("ip_addr"));
                rdh.setU_id(result.getString("u_id"));
                rdh.setS_dt(result.getString("s_dt"));
                rdh.setE_dt(result.getString("e_dt"));
                rdh.setLk_reason(result.getString("lk_reason"));
                rdh.setLk_state(result.getString("lk_state"));
                rdh.setFlow(result.getString("flow"));
                rdh.setWlan_user(utils.ifEmpty(result.getString("wlan_user")));
                rdh.setL_dt(result.getString("l_dt"));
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
//check the data from the current month
//sql2 is the sql for 8 months ago
    public List<RoamDataModel> CheckData() {
        List<RoamDataModel> rdhList = new ArrayList<RoamDataModel>();
        PreparedStatement pstmt = null;
        ResultSet result = null;
        String sql = "SELECT * FROM lk_ip4_in WHERE u_id = 895 AND lk_reason LIKE '%[IPS]%' AND YEAR(s_dt) = YEAR(CURRENT_DATE()) AND MONTH(s_dt) = MONTH(CURRENT_DATE()) ORDER BY s_dt DESC";
        logger.info("sql: " + sql);
        String sql2 = "SELECT * FROM lk_ip4_in WHERE u_id = 895 AND lk_reason LIKE '%[IPS]%' AND YEAR(s_dt) = YEAR(DATE_SUB(CURRENT_DATE(), INTERVAL 8 MONTH)) AND MONTH(s_dt) = MONTH(DATE_SUB(CURRENT_DATE(), INTERVAL 8 MONTH)) ORDER BY s_dt DESC";
        logger.info("sql2: " + sql2);
        // New SQL for fetching data from the last 6 months
         String sqlMonths = "SELECT * FROM lk_ip4_in WHERE u_id = 895 AND lk_reason LIKE '%[IPS]%' AND s_dt >= DATE_SUB(CURRENT_DATE(), INTERVAL 6 MONTH) ORDER BY s_dt DESC";
         logger.info("sql months: "+sqlMonths);

        if (this.properties != null) {
            this.lastError = null;
        }

        try {
            open();
            // Do something with the connection
            pstmt = getConnection().prepareStatement(sqlMonths);
            result = pstmt.executeQuery();
            while (result.next()) {
                RoamDataModel rdh = new RoamDataModel();
                rdh.setLk_pid_id(result.getString("lk_p_id"));
                rdh.setIp_addr(result.getString("ip_addr"));
                rdh.setU_id(result.getString("u_id"));
                rdh.setS_dt(result.getString("s_dt"));
                rdh.setE_dt(result.getString("e_dt"));
                rdh.setLk_reason(result.getString("lk_reason"));
                rdh.setLk_state(result.getString("lk_state"));
                rdh.setFlow(result.getString("flow"));
                rdh.setWlan_user(utils.ifEmpty(result.getString("wlan_user")));
                rdh.setL_dt(result.getString("l_dt"));
                String logString = utils.ifEmpty(result.getString("log"));
                rdh.setLog(List.of(logString.split("\n")));
                rdhList.add(rdh);
            }

        } catch (SQLException e) {
            if (this.lastError == null) {
                this.lastError = DbErrorSummary.formatBriefError("Netflow MySQL", getConnectionTarget(), e);
            }
            logger.error("Error querying Netflow MySQL ({}): {}", getConnectionTarget(), e.getMessage(), e);
        } finally {
            try {
                close();
            } catch (SQLException e) {
                logger.error(e.getMessage());
            }
        }
        return rdhList;
    }

    /**
     * Fetches data from the last specified number of months.
     * @param months The number of months to look back.
     * @return A list of RoamDataModel objects.
     */
    public List<RoamDataModel> CheckDataByMonth(int months) {
        List<RoamDataModel> rdhList = new ArrayList<>();
        PreparedStatement pstmt = null;
        ResultSet result = null;
        String sql = "SELECT * FROM lk_ip4_in WHERE u_id = 895 AND lk_reason LIKE '%[IPS]%' AND s_dt >= DATE_SUB(CURRENT_DATE(), INTERVAL ? MONTH) ORDER BY s_dt DESC";
        logger.info("Executing query for last {} months: {}", months, sql);
        try {
            open();
            pstmt = getConnection().prepareStatement(sql);
            pstmt.setInt(1, months);
            result = pstmt.executeQuery();
            while (result.next()) {
                RoamDataModel rdh = new RoamDataModel();
                rdh.setLk_pid_id(result.getString("lk_p_id"));
                rdh.setIp_addr(result.getString("ip_addr"));
                rdh.setU_id(result.getString("u_id"));
                rdh.setS_dt(result.getString("s_dt"));
                rdh.setE_dt(result.getString("e_dt"));
                rdh.setLk_reason(result.getString("lk_reason"));
                rdh.setLk_state(result.getString("lk_state"));
                rdh.setFlow(result.getString("flow"));
                rdh.setWlan_user(utils.ifEmpty(result.getString("wlan_user")));
                rdh.setL_dt(result.getString("l_dt"));
                String logString = utils.ifEmpty(result.getString("log"));
                rdh.setLog(List.of(logString.split("\n")));
                rdhList.add(rdh);
            }
        } catch (SQLException e) {
            logger.error("Error fetching data for last {} months: {}", months, e.getMessage());
        } finally {
            try {
                close();
            } catch (SQLException e) {
                logger.error(e.getMessage());
            }
        }
        return rdhList;
    }

  //lk_reason is the major parameter to filter the data
  //log contains the desip
  public List<RoamDataModel> CheckDataByReason(String reason, String ip) {
    List<RoamDataModel> rdhList = new ArrayList<RoamDataModel>();
    PreparedStatement pstmt = null;
    ResultSet result = null;
    String sql = "select * from lk_ip4_in where u_id=895 AND lk_reason LIKE '%[IPS]%' and lk_reason = ? and ip_addr = ? ";
    try {
      open();
      // Do something with the connection
      pstmt = getConnection().prepareStatement(sql);
      pstmt.setString(1, reason);
      pstmt.setString(2, ip);
      result = pstmt.executeQuery();
      while (result.next()) {
        RoamDataModel rdh = new RoamDataModel();
        rdh.setLk_pid_id(result.getString("lk_p_id"));
        rdh.setIp_addr(result.getString("ip_addr"));
        rdh.setU_id(result.getString("u_id"));
        rdh.setS_dt(result.getString("s_dt"));
        rdh.setE_dt(result.getString("e_dt"));
        rdh.setLk_reason(result.getString("lk_reason"));
        rdh.setLk_state(result.getString("lk_state"));
        rdh.setFlow(result.getString("flow"));
        rdh.setWlan_user(utils.ifEmpty(result.getString("wlan_user")));
        rdh.setL_dt(result.getString("l_dt"));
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

  /**
   * Query existing IPS records by IP address and reason from the log field
   * This method searches the log field for records that contain the IP and event pattern
   * Filters data from the last 8 months to match netflow data time range
   * IMPORTANT: Only returns records where lk_reason contains [IPS] keyword
   * 
   * @param ip The IP address to search for
   * @param reason The lk_reason (event type) to filter by - should already contain [IPS]
   * @return List of matching RoamDataModel records
   */
  public List<RoamDataModel> queryIpsRecordsByIpAndReason(String ip, String reason) {
    List<RoamDataModel> rdhList = new ArrayList<>();
    PreparedStatement pstmt = null;
    ResultSet result = null;
    
    // Query for records with matching IP and reason from the last 8 months
    // Explicitly filter for [IPS] in lk_reason to ensure only IPS records are returned
    String sql = "SELECT * FROM lk_ip4_in WHERE u_id = 895 AND lk_reason LIKE '%[IPS]%' " +
                 "AND ip_addr = ? AND lk_reason LIKE ? " +
                 "AND s_dt >= DATE_SUB(CURRENT_DATE(), INTERVAL 8 MONTH) ORDER BY s_dt DESC LIMIT 10";
    
    logger.info("Querying existing IPS records (last 8 months) for IP: {}, reason pattern: {}", ip, reason);
    
    try {
      open();
      pstmt = getConnection().prepareStatement(sql);
      pstmt.setString(1, ip);
      // Use LIKE with wildcards to match partial reason strings
      pstmt.setString(2, "%" + reason + "%");
      
      result = pstmt.executeQuery();
      
      while (result.next()) {
        RoamDataModel rdh = new RoamDataModel();
        rdh.setLk_pid_id(result.getString("lk_p_id"));
        rdh.setIp_addr(result.getString("ip_addr"));
        rdh.setU_id(result.getString("u_id"));
        rdh.setS_dt(result.getString("s_dt"));
        rdh.setE_dt(result.getString("e_dt"));
        rdh.setLk_reason(result.getString("lk_reason"));
        rdh.setLk_state(result.getString("lk_state"));
        rdh.setFlow(result.getString("flow"));
        rdh.setWlan_user(utils.ifEmpty(result.getString("wlan_user")));
        rdh.setL_dt(result.getString("l_dt"));
        String logString = utils.ifEmpty(result.getString("log"));
        rdh.setLog(List.of(logString.split("\n")));
        rdhList.add(rdh);
      }
      
      logger.info("Found {} existing IPS records for IP: {}, reason: {}", rdhList.size(), ip, reason);
      
    } catch (SQLException e) {
      logger.error("Error querying IPS records for IP {}: {}", ip, e.getMessage());
    } finally {
      try {
        close();
      } catch (SQLException e) {
        logger.error(e.getMessage());
      }
    }
    
    return rdhList;
  }

  /**
   * Unlocks an IPS record by setting lk_state=0 and updating e_dt.
   * Matches records by src IP and start time while enforcing the IPS filter.
   *
   * @param srcIp the source IP address (ip_addr)
   * @param startTime the start time (s_dt)
   * @param endTime the end time to set (e_dt)
   * @return number of rows updated
   */
  public int updateIpsUnlockState(String srcIp, String startTime, String endTime) {
    if (utils.ifEmpty(srcIp).isEmpty() || utils.ifEmpty(startTime).isEmpty() || utils.ifEmpty(endTime).isEmpty()) {
      logger.warn("Skipping IPS unlock update due to missing data: srcIp={}, startTime={}, endTime={}",
          srcIp, startTime, endTime);
      return 0;
    }

    PreparedStatement pstmt = null;
    String sql = "UPDATE lk_ip4_in SET lk_state = 0, e_dt = ? " +
        "WHERE u_id = 895 AND lk_reason LIKE '%[IPS]%' AND ip_addr = ? AND s_dt = ?";
    try {
      open();
      pstmt = getConnection().prepareStatement(sql);
      pstmt.setString(1, endTime);
      pstmt.setString(2, srcIp);
      pstmt.setString(3, startTime);
      int updated = pstmt.executeUpdate();
      logger.info("Updated {} IPS record(s) to unlock for srcIp={}, startTime={}, endTime={}",
          updated, srcIp, startTime, endTime);
      return updated;
    } catch (SQLException e) {
      logger.error("Error updating IPS unlock state for srcIp={}, startTime={}: {}", srcIp, startTime, e.getMessage());
      return 0;
    } finally {
      try {
        close();
      } catch (SQLException e) {
        logger.error(e.getMessage());
      }
    }
  }

}
