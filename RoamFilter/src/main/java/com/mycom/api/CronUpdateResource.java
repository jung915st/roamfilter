package com.mycom.api;

import com.mycom.jobs.AutoUpdateJob;
import org.apache.wicket.request.resource.AbstractResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.json.JSONObject;

public class CronUpdateResource extends AbstractResource {

    private static final Logger logger = LoggerFactory.getLogger(CronUpdateResource.class);

    @Override
    protected ResourceResponse newResourceResponse(Attributes attributes) {
        ResourceResponse response = new ResourceResponse();
        response.setContentType("application/json");

        logger.info("CronUpdateResource invoked via API.");

        try {
            AutoUpdateJob job = AutoUpdateJob.getInstance();
            if (job.isExecuting()) {
                JSONObject json = new JSONObject();
                json.put("status", "skipped");
                json.put("message", "Job is already executing.");
                response.setWriteCallback(new WriteCallback() {
                    @Override
                    public void writeData(Attributes attributes) {
                        attributes.getResponse().write(json.toString());
                    }
                });
                logger.info("Job execution skipped because it is already running.");
            } else {
                job.executeNow();
                JSONObject json = new JSONObject();
                json.put("status", "started");
                json.put("message", "Job execution has been triggered in the background.");
                response.setWriteCallback(new WriteCallback() {
                    @Override
                    public void writeData(Attributes attributes) {
                        attributes.getResponse().write(json.toString());
                    }
                });
                logger.info("Job execution triggered successfully via API.");
            }
        } catch (Exception e) {
            logger.error("Failed to trigger update job via API: {}", e.getMessage(), e);
            response.setError(500, "Internal Server Error");
        }

        return response;
    }
}
