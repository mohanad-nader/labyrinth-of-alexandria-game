package com.alexu.cse223.labyrinth.api.dto;

/** Structured JSON error returned by {@code GlobalExceptionHandler}. */
public class ErrorResponse {

    private final int status;
    private final String error;
    private final String message;
    private final String timestamp;

    /**
     * Creates an error payload.
     *
     * @param status    HTTP status code
     * @param error     machine-readable error code
     * @param message   human-readable explanation
     * @param timestamp ISO-8601 instant
     */
    public ErrorResponse(int status, String error, String message, String timestamp) {
        this.status = status;
        this.error = error;
        this.message = message;
        this.timestamp = timestamp;
    }

    /** @return HTTP status code */
    public int getStatus() { return status; }

    /** @return machine-readable error code */
    public String getError() { return error; }

    /** @return human-readable explanation */
    public String getMessage() { return message; }

    /** @return ISO-8601 instant */
    public String getTimestamp() { return timestamp; }
}
