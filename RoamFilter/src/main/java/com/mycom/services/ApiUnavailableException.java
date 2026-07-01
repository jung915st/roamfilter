package com.mycom.services;

/**
 * Thrown when the NCloud API is disabled server-side rather than merely
 * returning no data. The typical cause is an expired License MA, in which case
 * the API responds with a message such as "Your License MA has expired, and the
 * API functionality has been disabled.".
 *
 * <p>Callers should treat this differently from an empty result: stop attempting
 * further live API calls and fall back to locally stored records, while
 * surfacing the server message to the user.
 */
public class ApiUnavailableException extends Exception {
  private static final long serialVersionUID = 1L;

  public ApiUnavailableException(String message) {
    super(message);
  }
}
