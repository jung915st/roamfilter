package com.mycom.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mycom.process.CsvDataResult;
import com.mycom.services.HomePageCacheData;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ConnectException;
import java.sql.SQLException;
import java.util.Collections;
import org.junit.jupiter.api.Test;

class DbErrorSummaryTest {

    @Test
    void extractSafeTargetStripsSchemeCredentialsAndQueryParams() {
        assertEquals(
                "140.128.53.69/tcweb_net",
                DbErrorSummary.extractSafeTarget("jdbc:mysql://140.128.53.69/tcweb_net?useSSL=false"));
        assertEquals(
                "mariadb:3306/wlanUserData",
                DbErrorSummary.extractSafeTarget(
                        "jdbc:mariadb://user:secret@mariadb:3306/wlanUserData?autoReconnect=true"));
        assertEquals("unknown target", DbErrorSummary.extractSafeTarget(null));
        assertEquals("unknown target", DbErrorSummary.extractSafeTarget("   "));
    }

    @Test
    void formatBriefErrorCollapsesMultilineMysqlMessageAndIncludesRootCause() {
        SQLException mysqlEx = new SQLException(
                "Communications link failure\n\nThe last packet sent successfully to the server was 0 milliseconds ago.",
                new ConnectException("Connection refused"));

        String summary = DbErrorSummary.formatBriefError(
                "Netflow MySQL", "140.128.53.69/tcweb_net", mysqlEx);

        assertEquals(
                "Netflow MySQL (140.128.53.69/tcweb_net): Communications link failure (ConnectException: Connection refused)",
                summary);
    }

    @Test
    void combineMessagesDeduplicatesAndSkipsBlanks() {
        assertNull(DbErrorSummary.combineMessages(null, "", "   "));
        assertEquals(
                "Netflow MySQL (140.128.53.69/tcweb_net): Communications link failure | Local MariaDB (mariadb:3306/wlanUserData): Access denied",
                DbErrorSummary.combineMessages(
                        "Netflow MySQL (140.128.53.69/tcweb_net): Communications link failure",
                        "   ",
                        "Local MariaDB (mariadb:3306/wlanUserData): Access denied",
                        "Netflow MySQL (140.128.53.69/tcweb_net): Communications link failure"));
    }

    @Test
    void cacheDataAndCsvDataResultCarryDbStatusThroughSerialization() throws Exception {
        CsvDataResult result = new CsvDataResult();
        assertFalse(result.hasDbError());
        result.setDbStatusMessage("Netflow MySQL (140.128.53.69/tcweb_net): Communications link failure");
        assertTrue(result.hasDbError());

        HomePageCacheData cacheData = new HomePageCacheData(
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                null,
                result.getDbStatusMessage());

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ObjectOutputStream oos = new ObjectOutputStream(baos)) {
            oos.writeObject(cacheData);
        }

        HomePageCacheData restored;
        try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(baos.toByteArray()))) {
            restored = (HomePageCacheData) ois.readObject();
        }

        assertEquals(
                "Netflow MySQL (140.128.53.69/tcweb_net): Communications link failure",
                restored.getDbStatusMessage());
        assertNull(restored.getApiStatusMessage());
    }
}
