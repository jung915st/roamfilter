package com.mycom.test;

import com.mycom.process.wlanUserData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Test class for HomePage functionality
 */
public class TestHomePage {
    private static final Logger logger = LoggerFactory.getLogger(TestHomePage.class);

    /**
     * Test method to verify wlanUserDataHandler functionality
     */
    public static void testWlanHandler(List<wlanUserData> wlanUsers) {
        logger.info("======= WLAN HANDLER TEST OUTPUT =======");
        logger.info("Total wlanUserData objects: {}", wlanUsers.size());
        
        for (int i = 0; i < wlanUsers.size(); i++) {
            wlanUserData userData = wlanUsers.get(i);
            logger.info("User #{}: ", i + 1);
            logger.info("  Source User: {}", userData.getSrcUser());
            logger.info("  Source User Info: {}", userData.getSrcUserInfo());
            logger.info("  Earliest Timestamp: {}", userData.getEarliestTimestamp());
            logger.info("  Events count: {}", userData.getEventTimeMap().size());
            
            List<String> events = userData.getFormattedEventTimeList();
            for (int j = 0; j < events.size(); j++) {
                logger.info("    Event #{}: {}", j + 1, events.get(j));
            }
        }
        
        logger.info("======= END TEST OUTPUT =======");
    }
} 