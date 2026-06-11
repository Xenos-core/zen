package com.macronis.zen.bale;

public class BaleApiResponse {
    private final boolean ok;
    private final int statusCode;
    private final String body;
    private final String error;

    private BaleApiResponse(boolean ok, int statusCode, String body, String error) {
        this.ok = ok;
        this.statusCode = statusCode;
        this.body = body;
        this.error = error;
    }

    public static BaleApiResponse success(int statusCode, String body) {
        return new BaleApiResponse(true, statusCode, body, null);
    }

    public static BaleApiResponse failure(int statusCode, String error) {
        return new BaleApiResponse(false, statusCode, null, error);
    }

    public static BaleApiResponse error(String error) {
        return new BaleApiResponse(false, -1, null, error);
    }

    public boolean isOk() {
        return ok;
    }

    public int getStatusCode() {
        return statusCode;
    }

    public String getBody() {
        return body;
    }

    public String getError() {
        return error;
    }
}