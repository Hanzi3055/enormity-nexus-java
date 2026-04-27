package com.tour.util;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public final class PatrolRequestValidator {
    private PatrolRequestValidator() {
    }

    public static String validateAndSanitize(String param) {
        if (param == null) {
            return null;
        }
        if (param.length() > 512 || param.indexOf('\u0000') >= 0 || param.contains(";") || param.contains("'") || param.contains("\"") || param.contains("--") || param.contains("/*") || param.contains("*/") || param.contains("#") || param.contains("\\")) {
            throw new IllegalArgumentException("Unsafe request parameter");
        }
        return param.trim();
    }

    public static List<Integer> parseIntegerList(String param, String paramName, boolean required) {
        ArrayList<Integer> values = new ArrayList<Integer>();
        String sanitized = PatrolRequestValidator.validateAndSanitize(param);
        if (sanitized == null || sanitized.trim().equals("")) {
            if (required) {
                throw new IllegalArgumentException(paramName + " is required");
            }
            return values;
        }
        String[] tokens = sanitized.split(",");
        for (String token : tokens) {
            String value = token.trim();
            if (!value.matches("[0-9]{1,10}")) {
                throw new IllegalArgumentException(paramName + " must be a comma-separated numeric list");
            }
            values.add(Integer.parseInt(value));
        }
        return values;
    }

    public static List<String> parseReaderCodeList(String param) {
        ArrayList<String> values = new ArrayList<String>();
        if (param == null || param.trim().equals("")) {
            return values;
        }
        for (String token : param.split(",")) {
            String value = token.trim();
            if (value.length() > 64 || !value.matches("[A-Za-z0-9_./:-]+")) {
                throw new IllegalArgumentException("Readercode contains invalid characters");
            }
            values.add(value);
        }
        return values;
    }

    public static Date parseDateTimeParam(String param, String paramName, boolean endOfDay) throws Exception {
        if (param == null || param.trim().equals("")) {
            throw new IllegalArgumentException(paramName + " is required");
        }
        String value = param.trim();
        if (!value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}([ ][0-9]{2}:[0-9]{2}(:[0-9]{2})?)?")) {
            throw new IllegalArgumentException(paramName + " has invalid date format");
        }
        if (value.length() == 10) {
            value = value + (endOfDay ? " 23:59:59" : " 00:00:00");
        } else if (value.length() == 16) {
            value = value + ":00";
        }
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        sdf.setLenient(false);
        return sdf.parse(value);
    }

    public static int parseBoundedInt(String param, String paramName, int defaultValue, int minValue, int maxValue) {
        if (param == null || param.trim().equals("")) {
            return defaultValue;
        }
        if (!param.matches("[0-9]{1,9}")) {
            throw new IllegalArgumentException(paramName + " must be numeric");
        }
        int value = Integer.parseInt(param);
        if (value < minValue || value > maxValue) {
            throw new IllegalArgumentException(paramName + " out of allowed range");
        }
        return value;
    }

    public static Integer parseOptionalInt(String param, String paramName, int minValue, int maxValue) {
        if (param == null || param.trim().equals("")) {
            return null;
        }
        return Integer.valueOf(PatrolRequestValidator.parseBoundedInt(param, paramName, minValue, minValue, maxValue));
    }

    public static Integer[] toIntegerArray(List<Integer> values) {
        return values.toArray(new Integer[0]);
    }

    public static int validateCompanyId(String raw) {
        if (raw == null || raw.trim().equals("")) {
            return 0;
        }
        return PatrolRequestValidator.parseBoundedInt(raw, "companyId", 1, 1, 99999);
    }

    public static int validateMonth(String raw) {
        return PatrolRequestValidator.parseBoundedInt(raw, "month", 1, 1, 12);
    }

    public static int validateYear(String raw) {
        return PatrolRequestValidator.parseBoundedInt(raw, "year", 2024, 2020, 2099);
    }

    public static String validateDate(String raw) {
        if (raw == null || !raw.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
            throw new IllegalArgumentException("Invalid date format. Expected YYYY-MM-DD.");
        }
        return raw;
    }

    public static int validateLimit(String raw, int defaultVal) {
        if (raw == null || raw.trim().equals("")) {
            return defaultVal;
        }
        return PatrolRequestValidator.parseBoundedInt(raw, "limit", defaultVal, 1, 1000);
    }

    public static String validateEnum(String raw, String paramName, String... allowed) {
        if (raw == null || raw.trim().equals("")) {
            return null;
        }
        for (String value : allowed) {
            if (value.equals(raw)) {
                return raw;
            }
        }
        throw new IllegalArgumentException(paramName + " must be one of: " + String.join(", ", allowed));
    }
}
