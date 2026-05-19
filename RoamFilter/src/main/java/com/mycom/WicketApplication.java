package com.mycom;

import org.apache.wicket.csp.CSPDirective;
import org.apache.wicket.csp.CSPDirectiveSrcValue;
import org.apache.wicket.markup.html.WebPage;
import org.apache.wicket.protocol.http.WebApplication;
import org.wicketstuff.annotation.scan.AnnotatedMountScanner;
import com.mycom.jobs.AutoUpdateJob;
import com.mycom.api.CronUpdateResource;
import org.apache.wicket.request.resource.ResourceReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Application object for your web application.
 * If you want to run this application without deploying, run the Start class.
 * 
 * This application automatically starts the AutoUpdateJob service to run
 * periodic background updates of netflow data and Aruba blacklists.
 * 
 * @see com.mycom.Start#main(String[])
 */
public class WicketApplication extends WebApplication
{
	private static final Logger logger = LoggerFactory.getLogger(WicketApplication.class);
	private AutoUpdateJob autoUpdateJob;

	/**
	 * @see org.apache.wicket.Application#getHomePage()
	 * @return HomePage.class
	 * org.apache.wicket.Application#getDataPage()
	 */
	@Override
	public Class<? extends WebPage> getHomePage()
	{
		return HomePage.class;
	}

	public Class<? extends WebPage> getDataPage() {
		return DataPage.class;
	}

	/**
	 * @see org.apache.wicket.Application#init()
	 */
	@Override
	public void init()
	{
		super.init();
		
		logger.info("Initializing RoamFilter WicketApplication...");
		
		getMarkupSettings().setDefaultMarkupEncoding("UTF-8");

		AnnotatedMountScanner scanner = new AnnotatedMountScanner();
		scanner.scanPackage("com.mycom").mount(this);
		
		// CSP settings for styling
		getCspSettings().blocking()
			.add(CSPDirective.STYLE_SRC, CSPDirectiveSrcValue.SELF)
			.add(CSPDirective.STYLE_SRC, "https://fonts.googleapis.com/css")
			.add(CSPDirective.FONT_SRC, "https://fonts.gstatic.com");

		// Initialize and start the automated update service
		initializeAutoUpdateService();
		
		// Mount cron API
		mountResource("/api/cron/update", new ResourceReference("cronUpdate") {
			@Override
			public CronUpdateResource getResource() {
				return new CronUpdateResource();
			}
		});
		
		logger.info("RoamFilter WicketApplication initialization completed");
	}
	
	/**
	 * Initializes and starts the AutoUpdateJob service
	 */
	private void initializeAutoUpdateService() {
		try {
			logger.info("Initializing AutoUpdateJob service...");
			
			// Get the singleton instance of AutoUpdateJob
			autoUpdateJob = AutoUpdateJob.getInstance();
			
			// Start the automated service
			autoUpdateJob.startService();
			
			logger.info("AutoUpdateJob service initialized and started successfully - running every {} hour(s)", 
				autoUpdateJob.getUpdateIntervalHours());
				
		} catch (Exception e) {
			logger.error("Failed to initialize AutoUpdateJob service: {}", e.getMessage(), e);
			logger.warn("Application will continue without automated updates - manual updates still available through web interface");
		}
	}
	
	/**
	 * Called when the application is being destroyed.
	 * Ensures proper cleanup of the AutoUpdateJob service.
	 */
	@Override
	protected void onDestroy() {
		logger.info("Destroying RoamFilter WicketApplication...");
		
		// Stop the automated update service
		stopAutoUpdateService();
		
		super.onDestroy();
		
		logger.info("RoamFilter WicketApplication destroyed");
	}
	
	/**
	 * Stops the AutoUpdateJob service gracefully
	 */
	private void stopAutoUpdateService() {
		if (autoUpdateJob != null) {
			try {
				logger.info("Stopping AutoUpdateJob service...");
				autoUpdateJob.stopService();
				logger.info("AutoUpdateJob service stopped successfully");
			} catch (Exception e) {
				logger.error("Error stopping AutoUpdateJob service: {}", e.getMessage(), e);
			}
		} else {
			logger.info("AutoUpdateJob service was not running");
		}
	}
	
	/**
	 * Gets the AutoUpdateJob instance for manual operations (if needed)
	 * @return AutoUpdateJob instance or null if not initialized
	 */
	public AutoUpdateJob getAutoUpdateJob() {
		return autoUpdateJob;
	}
}
