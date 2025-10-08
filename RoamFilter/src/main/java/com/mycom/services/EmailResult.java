package com.mycom.services;

/**
 * Result object for email sending operations.
 * Contains information about whether the email was sent successfully
 * and to which recipient address.
 */
public class EmailResult {
    private final boolean success;
    private final String recipientAddress;
    private final boolean sentToUser;
    private final String errorMessage;
    
    /**
     * Constructor for successful email send.
     * 
     * @param recipientAddress The address the email was sent to
     * @param sentToUser True if sent to user's account, false if sent to admin
     */
    public EmailResult(boolean success, String recipientAddress, boolean sentToUser) {
        this.success = success;
        this.recipientAddress = recipientAddress;
        this.sentToUser = sentToUser;
        this.errorMessage = null;
    }
    
    /**
     * Constructor for failed email send.
     * 
     * @param errorMessage The error message describing why the email failed
     */
    public EmailResult(boolean success, String errorMessage) {
        this.success = success;
        this.recipientAddress = null;
        this.sentToUser = false;
        this.errorMessage = errorMessage;
    }
    
    /**
     * @return true if the email was sent successfully
     */
    public boolean isSuccess() {
        return success;
    }
    
    /**
     * @return the recipient email address
     */
    public String getRecipientAddress() {
        return recipientAddress;
    }
    
    /**
     * @return true if the email was sent to the user's account, false if sent to admin
     */
    public boolean isSentToUser() {
        return sentToUser;
    }
    
    /**
     * @return the error message if the email failed, null otherwise
     */
    public String getErrorMessage() {
        return errorMessage;
    }
    
    /**
     * @return a user-friendly message describing the result
     */
    public String getUserFriendlyMessage(String username) {
        if (!success) {
            return "Failed to send email" + (errorMessage != null ? ": " + errorMessage : "");
        }
        
        if (sentToUser) {
            return "✅ Email sent successfully to user account: " + recipientAddress;
        } else {
            return "⚠️ Email sent to system administrator (nc.net@tc.edu.tw) - User " + username + " has no registered email";
        }
    }
}

