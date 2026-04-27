package com.tour.nexus;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.PostConstruct;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class NexusQueryService {
    private static final int MAX_LIMIT = 1000;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    @PostConstruct
    public void init() {
        this.jdbcTemplate = new JdbcTemplate(this.dataSource);
    }

    public List<Map<String, Object>> getDailySummary(Integer companyId, String date) {
        QueryParts query = new QueryParts("SELECT * FROM v_daily_summary");
        appendTenantFilter(query, "v_daily_summary", companyId);
        String dateColumn = resolveColumn("v_daily_summary", "summary_date", "report_date", "date", "day", "created_at");
        if (StringUtils.hasText(date) && dateColumn != null) {
            query.where("DATE(" + quote(dateColumn) + ") = ?", date);
        }
        query.orderBy(resolveColumn("v_daily_summary", "summary_date", "report_date", "date", "day", "created_at"), true);
        query.limit(1);
        return queryRows(query.sql(), query.args());
    }

    public List<Map<String, Object>> getLiveOperations(Integer companyId, int limit) {
        QueryParts query = new QueryParts("SELECT * FROM v_live_operations");
        appendTenantFilter(query, "v_live_operations", companyId);
        query.orderBy(resolveColumn("v_live_operations", "happentime", "happen_time", "event_time", "created_at", "id"), true);
        query.limit(limit);
        return queryRows(query.sql(), query.args());
    }

    public List<Map<String, Object>> getActiveAlerts(Integer companyId, int limit) {
        QueryParts query = new QueryParts("SELECT * FROM enormity_escalations");
        appendTenantFilter(query, "enormity_escalations", companyId);
        String statusColumn = resolveColumn("enormity_escalations", "status", "state", "alert_status");
        if (statusColumn != null) {
            query.where(quote(statusColumn) + " IN ('active','open','new','pending','ACTIVE','OPEN','NEW','PENDING')");
        }
        query.orderBy(resolveColumn("enormity_escalations", "created_at", "updated_at", "happentime", "id"), true);
        query.limit(limit);
        return queryRows(query.sql(), query.args());
    }

    public List<Map<String, Object>> getGuardStreaks(Integer companyId, int limit) {
        QueryParts query = new QueryParts("SELECT * FROM enormity_guard_streaks");
        appendTenantFilter(query, "enormity_guard_streaks", companyId);
        query.orderBy(resolveColumn("enormity_guard_streaks", "currentStreak", "current_streak", "longestStreak", "longest_streak", "updated_at", "guardId", "guardid"), true);
        query.limit(limit);
        return queryRows(query.sql(), query.args());
    }

    public List<Map<String, Object>> getGuardLeaderboard(Integer companyId, int limit) {
        QueryParts query = new QueryParts(
            "SELECT companyId AS companyId, " +
                "guardId AS guardId, " +
                "guardName AS guardName, " +
                "guardCode AS guardCode, " +
                "scansToday AS totalScans, " +
                "currentStreak AS activeDays, " +
                "CASE WHEN currentStreak > 0 THEN ROUND(scans30Days / currentStreak, 2) ELSE scans30Days END AS avgScansPerDay, " +
                "lastScanTime AS lastScanTime, " +
                "status AS topSite " +
                "FROM v_guard_leaderboard");
        appendTenantFilter(query, "v_guard_leaderboard", companyId);
        query.orderBy(resolveColumn("v_guard_leaderboard", "scansToday", "scans30Days", "currentStreak", "lastScanTime"), true);
        query.limit(limit);
        return queryRows(query.sql(), query.args());
    }

    public List<Map<String, Object>> getAuditLogs(Integer days, String eventType, int limit) {
        QueryParts query = new QueryParts("SELECT * FROM enormity_audit_log");
        String createdColumn = resolveColumn("enormity_audit_log", "created_at", "createdAt");
        if (createdColumn != null) {
            query.where(quote(createdColumn) + " >= DATE_SUB(NOW(), INTERVAL ? DAY)", days);
        }
        String eventColumn = resolveColumn("enormity_audit_log", "event_type", "eventType");
        if (StringUtils.hasText(eventType) && eventColumn != null) {
            query.where(quote(eventColumn) + " = ?", eventType);
        }
        query.orderBy(createdColumn != null ? createdColumn : resolveColumn("enormity_audit_log", "id"), true);
        query.limit(limit);
        return queryRows(query.sql(), query.args());
    }

    public List<Map<String, Object>> callGuardEfficiency(Integer companyId, int month, int year) {
        return queryRows("CALL sp_guard_efficiency_score(?, ?, ?)", companyId, month, year);
    }

    public List<Map<String, Object>> callMissedCheckpoints(Integer companyId, String date) {
        return queryRows("CALL sp_missed_checkpoints(?, ?)", companyId, date);
    }

    public List<Map<String, Object>> callAnomalyDetection(Integer companyId, String date) {
        return queryRows("CALL sp_anomaly_detection(?, ?)", companyId, date);
    }

    public List<Map<String, Object>> callComplianceReport(Integer companyId, int month, int year) {
        return queryRows("CALL sp_company_compliance_report(?, ?, ?)", companyId, month, year);
    }

    public List<Map<String, Object>> callDeviceHealth(Integer companyId, int month, int year, String date) {
        int parameterCount = procedureParameterCount("sp_device_health_report");
        if (parameterCount <= 0) {
            return queryRows("CALL sp_device_health_report()");
        }
        if (parameterCount == 1) {
            return queryRows("CALL sp_device_health_report(?)", companyId);
        }
        if (parameterCount == 2) {
            return queryRows("CALL sp_device_health_report(?, ?)", companyId, date);
        }
        return queryRows("CALL sp_device_health_report(?, ?, ?)", companyId, month, year);
    }

    public List<Map<String, Object>> getSiteRisk(Integer companyId, String date) {
        return queryRows("CALL sp_anomaly_detection(?, ?)", companyId, date);
    }

    public List<Map<String, Object>> getPatrolHeatmap(Integer companyId, int days) {
        QueryParts query = new QueryParts(
            "SELECT DATE(HAPPENTIME) AS date, " +
                "HOUR(HAPPENTIME) AS hour, " +
                "COUNT(*) AS count, " +
                "LEAST(100, COUNT(*) * 5) AS intensity " +
                "FROM historydatas");
        if (days > 0) {
            query.where("HAPPENTIME >= DATE_SUB(CURDATE(), INTERVAL ? DAY)", Integer.valueOf(Math.max(days - 1, 0)));
        }
        appendTenantFilter(query, "historydatas", companyId);
        query.groupBy("DATE(HAPPENTIME), HOUR(HAPPENTIME)");
        query.orderBy("date", false);
        return queryRows(query.sql(), query.args());
    }

    public List<Map<String, Object>> getDevicesExpiring(int days) {
        return queryRows(
            "SELECT r.READERCODE AS readerCode, " +
                "c.COMPANYNAME AS companyName, " +
                "r.ENDDATE AS licenceExpiry, " +
                "DATEDIFF(DATE(r.ENDDATE), CURDATE()) AS daysRemaining, " +
                "CASE WHEN DATE(r.ENDDATE) < CURDATE() THEN 'EXPIRED' ELSE 'EXPIRING_SOON' END AS status " +
                "FROM readers r " +
                "LEFT JOIN companys c ON c.COMPANYID = r.COMPANYID " +
                "WHERE r.DELETED = 0 " +
                "AND DATEDIFF(DATE(r.ENDDATE), CURDATE()) <= ? " +
                "ORDER BY r.ENDDATE ASC, r.READERCODE ASC",
            Integer.valueOf(days));
    }

    public List<Map<String, Object>> getUnacknowledgedAlerts(Integer companyId, int limit) {
        QueryParts query = new QueryParts(
            "SELECT escalation_id AS id, " +
                "alarm_type AS alarmType, " +
                "severity AS escalationLevel, " +
                "guard_name AS guardId, " +
                "site_name AS siteId, " +
                "created_at AS createdAt, " +
                "TIMESTAMPDIFF(MINUTE, created_at, NOW()) AS minutesOpen " +
                "FROM enormity_escalations");
        query.where("requiresAck = 1");
        appendTenantFilter(query, "enormity_escalations", companyId);
        query.orderBy(resolveColumn("enormity_escalations", "created_at", "escalation_id"), true);
        query.limit(limit);
        return queryRows(query.sql(), query.args());
    }

    public Map<String, Object> acknowledgeAlert(Long alertId, String acknowledgedBy) {
        int updated = this.jdbcTemplate.update(
            "UPDATE enormity_escalations SET requiresAck = 0, status = 'ACKNOWLEDGED', acknowledged_at = NOW(), acknowledged_by = ? WHERE escalation_id = ?",
            acknowledgedBy,
            alertId);
        this.jdbcTemplate.update(
            "INSERT INTO enormity_audit_log (event_type, user_name, endpoint, request_params, response_code, created_at) VALUES (?, ?, ?, ?, ?, NOW())",
            "nexus_alert_acknowledge",
            acknowledgedBy,
            "/api/nexus/v1/alerts/" + alertId + "/acknowledge",
            "{\"alertId\":" + alertId + "}",
            Integer.valueOf(updated > 0 ? 200 : 404));
        Map<String, Object> response = new LinkedHashMap<String, Object>();
        response.put("alertId", alertId);
        response.put("acknowledgedBy", acknowledgedBy);
        response.put("success", Boolean.valueOf(updated > 0));
        return response;
    }

    public Map<String, Object> getReportSummary(Integer companyId, int month, int year) {
        Map<String, Object> response = new LinkedHashMap<String, Object>();
        response.put("companyId", companyId);
        response.put("month", Integer.valueOf(month));
        response.put("year", Integer.valueOf(year));
        response.put("rows", callComplianceReport(companyId, month, year));
        return response;
    }

    public Map<String, Object> getDatabaseHealth(Integer companyId) {
        Map<String, Object> response = new LinkedHashMap<String, Object>();
        response.put("companyId", companyId);
        response.put("database", scalar("SELECT DATABASE()", String.class, ""));
        response.put("dbSizeMb", scalar(
            "SELECT ROUND(SUM(data_length + index_length) / 1024 / 1024, 2) FROM information_schema.TABLES WHERE table_schema = DATABASE()",
            Double.class, Double.valueOf(0.0D)));
        response.put("uptimeSeconds", scalar(
            "SELECT VARIABLE_VALUE FROM information_schema.GLOBAL_STATUS WHERE VARIABLE_NAME = 'UPTIME'",
            Long.class, Long.valueOf(0L)));
        response.put("tables", queryRows(
            "SELECT 'historydatas' AS table_name, COUNT(*) AS row_count FROM historydatas " +
                "UNION ALL SELECT 'alarmdatas' AS table_name, COUNT(*) AS row_count FROM alarmdatas " +
                "UNION ALL SELECT 'guards' AS table_name, COUNT(*) AS row_count FROM guards " +
                "UNION ALL SELECT 'sites' AS table_name, COUNT(*) AS row_count FROM sites"));
        response.put("enormityTables", queryRows(
            "SELECT TABLE_NAME AS table_name, TABLE_ROWS AS row_count FROM information_schema.TABLES " +
                "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME LIKE 'enormity\\_%' ORDER BY TABLE_NAME"));
        response.put("procedures", queryRows(
            "SELECT ROUTINE_NAME AS name FROM information_schema.ROUTINES " +
                "WHERE ROUTINE_SCHEMA = DATABASE() AND ROUTINE_TYPE = 'PROCEDURE' AND ROUTINE_NAME LIKE 'sp\\_%' ORDER BY ROUTINE_NAME"));
        response.put("triggers", queryRows(
            "SELECT TRIGGER_NAME AS name FROM information_schema.TRIGGERS " +
                "WHERE TRIGGER_SCHEMA = DATABASE() AND TRIGGER_NAME LIKE 'tr\\_%' ORDER BY TRIGGER_NAME"));
        response.put("views", queryRows(
            "SELECT TABLE_NAME AS name FROM information_schema.VIEWS " +
                "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME LIKE 'v\\_%' ORDER BY TABLE_NAME"));
        List<Map<String, Object>> recentActivity = queryRows(
            "SELECT " +
                "SUM(CASE WHEN HAPPENTIME >= DATE_SUB(NOW(), INTERVAL 1 HOUR) THEN 1 ELSE 0 END) AS scansLastHour, " +
                "SUM(CASE WHEN DATE(HAPPENTIME) = CURDATE() THEN 1 ELSE 0 END) AS scansToday " +
                "FROM historydatas");
        response.put("recentActivity", recentActivity.isEmpty() ? new LinkedHashMap<String, Object>() : recentActivity.get(0));
        response.put("alarmsToday", scalar(
            "SELECT COUNT(*) FROM alarmdatas WHERE DATE(CREATEDATE) = CURDATE()",
            Integer.class, Integer.valueOf(0)));
        return response;
    }

    private List<Map<String, Object>> queryRows(String sql, Object... args) {
        List<Map<String, Object>> rows = this.jdbcTemplate.queryForList(sql, args);
        return rows == null ? new ArrayList<Map<String, Object>>() : rows;
    }

    private <T> T scalar(String sql, Class<T> requiredType, T fallback) {
        try {
            T value = this.jdbcTemplate.queryForObject(sql, requiredType);
            return value == null ? fallback : value;
        }
        catch (Exception ex) {
            return fallback;
        }
    }

    private int procedureParameterCount(String procedureName) {
        try {
            Integer count = this.jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.PARAMETERS WHERE SPECIFIC_SCHEMA = DATABASE() AND SPECIFIC_NAME = ? AND PARAMETER_MODE IN ('IN','INOUT')",
                new Object[] { procedureName },
                Integer.class);
            return count == null ? 0 : count.intValue();
        }
        catch (Exception ex) {
            return 0;
        }
    }

    private void appendTenantFilter(QueryParts query, String tableName, Integer companyId) {
        String companyColumn = resolveColumn(tableName, "companyid", "company_id", "COMPANYID", "CompanyID");
        if (companyColumn != null && companyId != null) {
            query.where(quote(companyColumn) + " = ?", companyId);
        }
    }

    private String resolveColumn(String tableName, String... candidates) {
        try {
            List<String> columns = this.jdbcTemplate.queryForList(
                "SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ?",
                new Object[] { tableName },
                String.class);
            for (String candidate : candidates) {
                for (String column : columns) {
                    if (column != null && column.equalsIgnoreCase(candidate)) {
                        return column;
                    }
                }
            }
        }
        catch (Exception ignored) {
            return null;
        }
        return null;
    }

    private String quote(String identifier) {
        return "`" + identifier.replace("`", "``") + "`";
    }

    private static class QueryParts {
        private final String base;
        private final List<String> where = new ArrayList<String>();
        private final List<Object> args = new ArrayList<Object>();
        private String orderBy;
        private Integer limit;

        QueryParts(String base) {
            this.base = base;
        }

        void where(String clause, Object... values) {
            this.where.add(clause);
            if (values != null) {
                for (Object value : values) {
                    this.args.add(value);
                }
            }
        }

        void orderBy(String column, boolean descending) {
            if (column != null) {
                this.orderBy = "`" + column.replace("`", "``") + "` " + (descending ? "DESC" : "ASC");
            }
        }

        void groupBy(String value) {
            this.groupBy = value;
        }

        void limit(int value) {
            this.limit = Math.min(value, MAX_LIMIT);
        }

        String sql() {
            StringBuilder builder = new StringBuilder(this.base);
            if (!this.where.isEmpty()) {
                builder.append(" WHERE ");
                for (int i = 0; i < this.where.size(); ++i) {
                    if (i > 0) {
                        builder.append(" AND ");
                    }
                    builder.append(this.where.get(i));
                }
            }
            if (this.groupBy != null) {
                builder.append(" GROUP BY ").append(this.groupBy);
            }
            if (this.orderBy != null) {
                builder.append(" ORDER BY ").append(this.orderBy);
            }
            if (this.limit != null) {
                builder.append(" LIMIT ?");
                this.args.add(this.limit);
            }
            return builder.toString();
        }

        Object[] args() {
            return this.args.toArray(new Object[this.args.size()]);
        }

        private String groupBy;
    }
}
