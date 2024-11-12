package com.mycom.services;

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

public abstract class DaoManager {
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


}
