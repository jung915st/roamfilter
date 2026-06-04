package com.mycom.services;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.UpdateOptions;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.*;
import java.util.Base64;
import com.mycom.process.wlanUserData;
import java.util.List;

public class MongoCacheService {

    private static final Logger logger = LoggerFactory.getLogger(MongoCacheService.class);
    private static final String DEFAULT_CONNECTION_STRING = "mongodb://localhost:27017";
    private static final String DB_NAME = "roamfilter_cache";
    private static final String COLLECTION_NAME = "last_query_data";
    private static final String DOCUMENT_ID = "home_page_data";
    private static final String REMOVALS_COLLECTION_NAME = "monthly_removals";

    private MongoClient mongoClient;
    private MongoDatabase database;
    private MongoCollection<Document> collection;

    private static MongoCacheService instance;

    private MongoCacheService() {
        try {
            String connectionString = System.getenv("MONGO_URL");
            if (connectionString == null || connectionString.trim().isEmpty()) {
                connectionString = DEFAULT_CONNECTION_STRING;
            }
            mongoClient = MongoClients.create(connectionString);
            database = mongoClient.getDatabase(DB_NAME);
            collection = database.getCollection(COLLECTION_NAME);
            logger.info("Connected to MongoDB successfully for caching.");
        } catch (Exception e) {
            logger.error("Failed to connect to MongoDB: {}", e.getMessage(), e);
        }
    }

    public static synchronized MongoCacheService getInstance() {
        if (instance == null) {
            instance = new MongoCacheService();
        }
        return instance;
    }

    /**
     * Saves the cached data as a serialized Base64 string.
     */
    public void saveLatestData(HomePageCacheData data) {
        if (collection == null) return;
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ObjectOutputStream oos = new ObjectOutputStream(baos);
            oos.writeObject(data);
            oos.close();
            String base64Data = Base64.getEncoder().encodeToString(baos.toByteArray());

            Document doc = new Document("_id", DOCUMENT_ID)
                    .append("data", base64Data)
                    .append("timestamp", System.currentTimeMillis());

            Document filter = new Document("_id", DOCUMENT_ID);
            com.mongodb.client.model.ReplaceOptions options = new com.mongodb.client.model.ReplaceOptions().upsert(true);
            collection.replaceOne(filter, doc, options);
            logger.info("Successfully saved latest query data to MongoDB cache.");
        } catch (Exception e) {
            logger.error("Failed to save data to MongoDB: {}", e.getMessage(), e);
        }
    }

    /**
     * Retrieves the cached HomePageCacheData.
     */
    public HomePageCacheData getLatestData() {
        if (collection == null) return null;
        try {
            Document filter = new Document("_id", DOCUMENT_ID);
            Document doc = collection.find(filter).first();
            if (doc != null) {
                String base64Data = doc.getString("data");
                byte[] dataBytes = Base64.getDecoder().decode(base64Data);
                ByteArrayInputStream bais = new ByteArrayInputStream(dataBytes);
                ObjectInputStream ois = new ObjectInputStream(bais);
                HomePageCacheData cacheData = (HomePageCacheData) ois.readObject();
                ois.close();
                return cacheData;
            }
        } catch (Exception e) {
            logger.error("Failed to retrieve data from MongoDB: {}", e.getMessage(), e);
        }
        return null;
    }

    /**
     * Saves a monthly removal record/reference log to MongoDB.
     * 
     * @param removedMacs The list of user records removed from the blacklist
     */
    public void saveMonthlyRemovalRecord(List<wlanUserData> removedMacs) {
        if (database == null) return;
        try {
            MongoCollection<Document> removalsCollection = database.getCollection(REMOVALS_COLLECTION_NAME);
            
            java.util.List<Document> recordsList = new java.util.ArrayList<>();
            for (wlanUserData data : removedMacs) {
                Document doc = new Document()
                    .append("user_identifier", data.getSrcUser())
                    .append("wlan_user", data.getWlanUser())
                    .append("mac_address", data.getMacAddress())
                    .append("recorded_date", data.getEarliestTimestamp());
                recordsList.add(doc);
            }
            
            Document record = new Document()
                .append("timestamp", new java.util.Date())
                .append("removed_count", removedMacs.size())
                .append("removed_records", recordsList);
                
            removalsCollection.insertOne(record);
            logger.info("Successfully saved monthly removal record to MongoDB cache (Count: {}).", removedMacs.size());
        } catch (Exception e) {
            logger.error("Failed to save monthly removal record to MongoDB: {}", e.getMessage(), e);
        }
    }

    /**
     * Retrieves the latest monthly removal record sorted by timestamp descending.
     * 
     * @return The latest monthly removal record Document, or null if none exists
     */
    public Document getLatestMonthlyRemovalRecord() {
        if (database == null) return null;
        try {
            MongoCollection<Document> removalsCollection = database.getCollection(REMOVALS_COLLECTION_NAME);
            return removalsCollection.find().sort(new Document("timestamp", -1)).first();
        } catch (Exception e) {
            logger.error("Failed to retrieve latest monthly removal record from MongoDB: {}", e.getMessage(), e);
        }
        return null;
    }
}
