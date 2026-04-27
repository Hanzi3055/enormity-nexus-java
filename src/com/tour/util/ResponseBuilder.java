package com.tour.util;

import com.tour.bean.ResponseData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ResponseBuilder {
    private static final Logger log = LoggerFactory.getLogger(ResponseBuilder.class);

    private ResponseBuilder() {
    }

    public static ResponseData validationFailure(String message) {
        return new ResponseData(400, 0, message, null);
    }

    public static ResponseData unauthorised() {
        return new ResponseData(401, 0, "Unauthorised", null);
    }

    public static ResponseData notFound(String entity) {
        return new ResponseData(404, 0, entity + " not found", null);
    }

    public static ResponseData serverFailure(String context, Exception e) {
        log.error("[Enormity] {} failed: {}", context, e.getMessage(), e);
        return new ResponseData(500, 0, "Internal server error", null);
    }

    public static ResponseData ok(Object data) {
        return new ResponseData(200, 1, "success", data);
    }

    public static ResponseData ok(String message, Object data) {
        return new ResponseData(200, 1, message, data);
    }
}
