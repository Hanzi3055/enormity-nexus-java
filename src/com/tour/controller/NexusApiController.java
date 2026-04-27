package com.tour.controller;

import com.tour.dao.Companys;
import com.tour.dao.Users;
import com.tour.interceptor.JwtAuthenticationFilter;
import com.tour.nexus.NexusQueryService;
import com.tour.nexus.NexusJwtUtil;
import com.tour.nexus.NexusPrincipal;
import com.tour.service.CompanysService;
import com.tour.service.EnormityGuardQueryService;
import com.tour.service.UsersService;
import com.tour.util.PatrolRequestValidator;
import com.tour.util.Ut;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.PostConstruct;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/nexus/v1")
public class NexusApiController {
    private static final int DEFAULT_LIMIT = 100;
    private static final int MAX_LIMIT = 1000;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private UsersService usersService;

    @Autowired
    private CompanysService companysService;

    @Autowired
    private NexusJwtUtil jwtUtil;

    @Autowired
    private NexusQueryService queryService;

    @Autowired
    private EnormityGuardQueryService guardQueryService;

    @Autowired
    private PdfController pdfController;

    @Value("${softwareVersion:}")
    private String softwareVersion;

    private JdbcTemplate jdbcTemplate;

    @PostConstruct
    public void init() {
        this.jdbcTemplate = new JdbcTemplate(this.dataSource);
    }

    @RequestMapping(value = "/auth/token", method = RequestMethod.POST)
    @ResponseBody
    public ResponseEntity<Map<String, Object>> issueToken(
        @RequestBody(required = false) Map<String, Object> body,
        @RequestParam(value = "userName", required = false) String userNameParam,
        @RequestParam(value = "username", required = false) String usernameParam,
        @RequestParam(value = "password", required = false) String passwordParam,
        @RequestParam(value = "companyCode", required = false) String companyCodeParam,
        HttpServletRequest request) {
        String userName = firstText(userNameParam, usernameParam, bodyValue(body, "userName"), bodyValue(body, "username"));
        String password = firstText(passwordParam, bodyValue(body, "password"), bodyValue(body, "userPwd"), bodyValue(body, "UserPwd"));
        String companyCode = firstText(companyCodeParam, bodyValue(body, "companyCode"), bodyValue(body, "companycode"), bodyValue(body, "CompanyCode"));

        if (!StringUtils.hasText(userName) || !StringUtils.hasText(password) || !StringUtils.hasText(companyCode)) {
            audit(request, "nexus_auth_token", null, null, false, "missing_credentials");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error("bad_request", "userName, password, and companyCode are required"));
        }

        try {
            Companys company = resolveCompany(companyCode);
            if (company == null) {
                audit(request, "nexus_auth_token", companyCode, userName, false, "company_not_found");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(error("unauthorized", "Invalid credentials"));
            }
            if (isExpiredCompany(company)) {
                audit(request, "nexus_auth_token", companyCode, userName, false, "company_expired");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(error("unauthorized", "Company account is expired"));
            }

            String plainPassword = decryptPassword(password);
            List<Users> users = this.usersService.findByUsernameAndUserpasswordAndCompanyid(userName, plainPassword, company);
            if (users == null || users.isEmpty()) {
                audit(request, "nexus_auth_token", company.getCompanycode(), userName, false, "invalid_credentials");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(error("unauthorized", "Invalid credentials"));
            }
            Users user = users.get(0);
            if (!plainPassword.equals(user.getUserpassword())) {
                audit(request, "nexus_auth_token", company.getCompanycode(), userName, false, "password_mismatch");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(error("unauthorized", "Invalid credentials"));
            }

            String token = this.jwtUtil.createToken(user, company);
            Map<String, Object> response = new LinkedHashMap<String, Object>();
            response.put("token", token);
            response.put("tokenType", "Bearer");
            response.put("expiresIn", Long.valueOf(this.jwtUtil.getTtlSeconds()));
            response.put("userId", user.getUserid());
            response.put("userName", user.getUsername());
            response.put("companyId", company.getCompanyid());
            response.put("companyCode", company.getCompanycode());
            audit(request, "nexus_auth_token", company.getCompanycode(), user.getUsername(), true, "issued");
            return ResponseEntity.ok(response);
        }
        catch (Exception ex) {
            audit(request, "nexus_auth_token", companyCode, userName, false, ex.getClass().getSimpleName());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error("server_error", ex.getMessage()));
        }
    }

    @RequestMapping(value = "/patrol/summary", method = RequestMethod.GET)
    @ResponseBody
    public ResponseEntity<Object> patrolSummary(HttpServletRequest request) {
        return jsonEndpoint(request, "nexus_patrol_summary", new JsonAction() {
            @Override
            public Object run() {
                List<Map<String, Object>> rows = queryService.getDailySummary(
                    principal(request) == null ? null : principal(request).getCompanyId(),
                    StringUtils.hasText(request.getParameter("date")) ? validateDateOrDefault(request.getParameter("date")) : null);
                return rows.isEmpty() ? Collections.emptyMap() : rows.get(0);
            }
        });
    }

    @RequestMapping(value = "/patrol/live", method = RequestMethod.GET)
    @ResponseBody
    public ResponseEntity<Object> patrolLive(HttpServletRequest request) {
        return jsonEndpoint(request, "nexus_patrol_live", new JsonAction() {
            @Override
            public Object run() {
                NexusPrincipal principal = principal(request);
                return queryService.getLiveOperations(principal == null ? null : principal.getCompanyId(), parseLimit(request.getParameter("limit")));
            }
        });
    }

    @RequestMapping(value = "/guards/efficiency", method = RequestMethod.GET)
    @ResponseBody
    public ResponseEntity<Object> guardEfficiency(HttpServletRequest request) {
        return jsonEndpoint(request, "nexus_guards_efficiency", new JsonAction() {
            @Override
            public Object run() {
                Calendar calendar = Calendar.getInstance();
                int month = StringUtils.hasText(request.getParameter("month")) ? PatrolRequestValidator.validateMonth(request.getParameter("month")) : calendar.get(Calendar.MONTH) + 1;
                int year = StringUtils.hasText(request.getParameter("year")) ? PatrolRequestValidator.validateYear(request.getParameter("year")) : calendar.get(Calendar.YEAR);
                return queryService.callGuardEfficiency(principal(request).getCompanyId(), month, year);
            }
        });
    }

    @RequestMapping(value = "/devices/status", method = RequestMethod.GET)
    @ResponseBody
    public ResponseEntity<Object> deviceStatus(HttpServletRequest request) {
        return jsonEndpoint(request, "nexus_devices_status", new JsonAction() {
            @Override
            public Object run() {
                Calendar calendar = Calendar.getInstance();
                int month = StringUtils.hasText(request.getParameter("month")) ? PatrolRequestValidator.validateMonth(request.getParameter("month")) : calendar.get(Calendar.MONTH) + 1;
                int year = StringUtils.hasText(request.getParameter("year")) ? PatrolRequestValidator.validateYear(request.getParameter("year")) : calendar.get(Calendar.YEAR);
                String date = validateDateOrDefault(request.getParameter("date"));
                return queryService.callDeviceHealth(principal(request).getCompanyId(), month, year, date);
            }
        });
    }

    @RequestMapping(value = "/alerts/active", method = RequestMethod.GET)
    @ResponseBody
    public ResponseEntity<Object> activeAlerts(HttpServletRequest request) {
        return jsonEndpoint(request, "nexus_alerts_active", new JsonAction() {
            @Override
            public Object run() {
                NexusPrincipal principal = principal(request);
                return queryService.getActiveAlerts(principal == null ? null : principal.getCompanyId(), parseLimit(request.getParameter("limit")));
            }
        });
    }

    @RequestMapping(value = "/patrol/missed", method = RequestMethod.GET)
    @ResponseBody
    public ResponseEntity<Object> patrolMissed(HttpServletRequest request) {
        return jsonEndpoint(request, "nexus_patrol_missed", new JsonAction() {
            @Override
            public Object run() {
                String date = validateDateOrDefault(request.getParameter("date"));
                NexusPrincipal principal = principal(request);
                Map<String, Object> response = new LinkedHashMap<String, Object>();
                response.put("companyId", principal == null ? null : principal.getCompanyId());
                response.put("date", date);
                response.put("rows", queryService.callMissedCheckpoints(principal.getCompanyId(), date));
                return response;
            }
        });
    }

    @RequestMapping(value = "/analytics/anomalies", method = RequestMethod.GET)
    @ResponseBody
    public ResponseEntity<Object> anomalies(HttpServletRequest request) {
        return jsonEndpoint(request, "nexus_analytics_anomalies", new JsonAction() {
            @Override
            public Object run() {
                String date = validateDateOrDefault(request.getParameter("date"));
                NexusPrincipal principal = principal(request);
                Map<String, Object> response = new LinkedHashMap<String, Object>();
                response.put("companyId", principal == null ? null : principal.getCompanyId());
                response.put("date", date);
                response.put("rows", queryService.callAnomalyDetection(principal.getCompanyId(), date));
                return response;
            }
        });
    }

    @RequestMapping(value = "/analytics/compliance", method = RequestMethod.GET)
    @ResponseBody
    public ResponseEntity<Object> compliance(HttpServletRequest request) {
        return jsonEndpoint(request, "nexus_analytics_compliance", new JsonAction() {
            @Override
            public Object run() {
                Calendar calendar = Calendar.getInstance();
                int month = StringUtils.hasText(request.getParameter("month")) ? PatrolRequestValidator.validateMonth(request.getParameter("month")) : calendar.get(Calendar.MONTH) + 1;
                int year = StringUtils.hasText(request.getParameter("year")) ? PatrolRequestValidator.validateYear(request.getParameter("year")) : calendar.get(Calendar.YEAR);
                NexusPrincipal principal = principal(request);
                Map<String, Object> response = new LinkedHashMap<String, Object>();
                response.put("companyId", principal == null ? null : principal.getCompanyId());
                response.put("month", Integer.valueOf(month));
                response.put("year", Integer.valueOf(year));
                response.put("rows", queryService.callComplianceReport(principal.getCompanyId(), month, year));
                return response;
            }
        });
    }

    @RequestMapping(value = "/guards/streaks", method = RequestMethod.GET)
    @ResponseBody
    public ResponseEntity<Object> guardStreaks(HttpServletRequest request) {
        return jsonEndpoint(request, "nexus_guards_streaks", new JsonAction() {
            @Override
            public Object run() {
                int limit = parseLimit(request.getParameter("limit"));
                NexusPrincipal principal = principal(request);
                Map<String, Object> response = new LinkedHashMap<String, Object>();
                response.put("companyId", principal == null ? null : principal.getCompanyId());
                response.put("rows", queryService.getGuardStreaks(principal == null ? null : principal.getCompanyId(), limit));
                return response;
            }
        });
    }

    @RequestMapping(value = "/guards/leaderboard", method = RequestMethod.GET)
    @ResponseBody
    public ResponseEntity<Object> guardLeaderboard(HttpServletRequest request) {
        return jsonEndpoint(request, "nexus_guards_leaderboard", new JsonAction() {
            @Override
            public Object run() {
                int limit = parseLimit(request.getParameter("limit"));
                Integer companyId = resolveCompanyId(request);
                Map<String, Object> response = new LinkedHashMap<String, Object>();
                response.put("companyId", companyId);
                response.put("limit", Integer.valueOf(limit));
                response.put("rows", guardQueryService.getLeaderboard(companyId, limit));
                return response;
            }
        });
    }

    @RequestMapping(value = "/guards/history", method = RequestMethod.GET)
    @ResponseBody
    public ResponseEntity<Object> guardHistory(HttpServletRequest request) {
        return jsonEndpoint(request, "nexus_guards_history", new JsonAction() {
            @Override
            public Object run() {
                int guardId = PatrolRequestValidator.parseBoundedInt(request.getParameter("guardId"), "guardId", 0, 1, Integer.MAX_VALUE);
                int days = PatrolRequestValidator.parseBoundedInt(request.getParameter("days"), "days", 30, 1, 90);
                Map<String, Object> response = new LinkedHashMap<String, Object>();
                response.put("guardId", Integer.valueOf(guardId));
                response.put("days", Integer.valueOf(days));
                response.put("rows", guardQueryService.getGuardHistory(Integer.valueOf(guardId), days));
                return response;
            }
        });
    }

    @RequestMapping(value = "/guards/idle", method = RequestMethod.GET)
    @ResponseBody
    public ResponseEntity<Object> idleGuards(HttpServletRequest request) {
        return jsonEndpoint(request, "nexus_guards_idle", new JsonAction() {
            @Override
            public Object run() {
                Integer companyId = resolveCompanyId(request);
                Map<String, Object> response = new LinkedHashMap<String, Object>();
                response.put("companyId", companyId);
                response.put("rows", guardQueryService.getIdleGuards(companyId));
                return response;
            }
        });
    }

    @RequestMapping(value = "/operations/live", method = RequestMethod.GET)
    @ResponseBody
    public ResponseEntity<Object> operationsLive(HttpServletRequest request) {
        return jsonEndpoint(request, "nexus_operations_live", new JsonAction() {
            @Override
            public Object run() {
                int limit = parseLimit(request.getParameter("limit"));
                NexusPrincipal principal = principal(request);
                Map<String, Object> response = new LinkedHashMap<String, Object>();
                response.put("companyId", principal == null ? null : principal.getCompanyId());
                response.put("rows", queryService.getLiveOperations(principal == null ? null : principal.getCompanyId(), limit));
                return response;
            }
        });
    }

    @RequestMapping(value = "/sites/risk", method = RequestMethod.GET)
    @ResponseBody
    public ResponseEntity<Object> siteRisk(HttpServletRequest request) {
        return jsonEndpoint(request, "nexus_sites_risk", new JsonAction() {
            @Override
            public Object run() {
                String date = validateDateOrDefault(request.getParameter("date"));
                Integer companyId = resolveCompanyId(request);
                Map<String, Object> response = new LinkedHashMap<String, Object>();
                response.put("companyId", companyId);
                response.put("date", date);
                response.put("rows", queryService.getSiteRisk(companyId, date));
                return response;
            }
        });
    }

    @RequestMapping(value = "/patrol/heatmap", method = RequestMethod.GET)
    @ResponseBody
    public ResponseEntity<Object> patrolHeatmap(HttpServletRequest request) {
        return jsonEndpoint(request, "nexus_patrol_heatmap", new JsonAction() {
            @Override
            public Object run() {
                int days = PatrolRequestValidator.parseBoundedInt(request.getParameter("days"), "days", 7, 1, 90);
                Integer companyId = resolveCompanyId(request);
                Map<String, Object> response = new LinkedHashMap<String, Object>();
                response.put("companyId", companyId);
                response.put("days", Integer.valueOf(days));
                response.put("rows", queryService.getPatrolHeatmap(companyId, days));
                return response;
            }
        });
    }

    @RequestMapping(value = "/devices/expiring", method = RequestMethod.GET)
    @ResponseBody
    public ResponseEntity<Object> devicesExpiring(HttpServletRequest request) {
        return jsonEndpoint(request, "nexus_devices_expiring", new JsonAction() {
            @Override
            public Object run() {
                int days = PatrolRequestValidator.parseBoundedInt(request.getParameter("days"), "days", 30, 1, 365);
                Map<String, Object> response = new LinkedHashMap<String, Object>();
                response.put("days", Integer.valueOf(days));
                response.put("rows", queryService.getDevicesExpiring(days));
                return response;
            }
        });
    }

    @RequestMapping(value = "/alerts/unacknowledged", method = RequestMethod.GET)
    @ResponseBody
    public ResponseEntity<Object> unacknowledgedAlerts(HttpServletRequest request) {
        return jsonEndpoint(request, "nexus_alerts_unacknowledged", new JsonAction() {
            @Override
            public Object run() {
                int limit = parseLimit(request.getParameter("limit"));
                Integer companyId = resolveCompanyId(request);
                Map<String, Object> response = new LinkedHashMap<String, Object>();
                response.put("companyId", companyId);
                response.put("rows", queryService.getUnacknowledgedAlerts(companyId, limit));
                return response;
            }
        });
    }

    @RequestMapping(value = "/alerts/{id}/acknowledge", method = RequestMethod.POST)
    @ResponseBody
    public ResponseEntity<Object> acknowledgeAlert(@PathVariable("id") final Long id, HttpServletRequest request) {
        return jsonEndpoint(request, "nexus_alerts_acknowledge", new JsonAction() {
            @Override
            public Object run() {
                NexusPrincipal current = principal(request);
                String acknowledgedBy = current == null ? firstText(request.getParameter("acknowledgedBy"), "nexus-api") : current.getUserName();
                return queryService.acknowledgeAlert(id, acknowledgedBy);
            }
        });
    }

    @RequestMapping(value = "/reports/summary", method = RequestMethod.GET)
    @ResponseBody
    public ResponseEntity<Object> reportSummary(HttpServletRequest request) {
        return jsonEndpoint(request, "nexus_reports_summary", new JsonAction() {
            @Override
            public Object run() {
                Calendar calendar = Calendar.getInstance();
                int month = StringUtils.hasText(request.getParameter("month")) ? PatrolRequestValidator.validateMonth(request.getParameter("month")) : calendar.get(Calendar.MONTH) + 1;
                int year = StringUtils.hasText(request.getParameter("year")) ? PatrolRequestValidator.validateYear(request.getParameter("year")) : calendar.get(Calendar.YEAR);
                return queryService.getReportSummary(resolveCompanyId(request), month, year);
            }
        });
    }

    @RequestMapping(value = "/audit/logs", method = RequestMethod.GET)
    @ResponseBody
    public ResponseEntity<Object> auditLogs(HttpServletRequest request) {
        return jsonEndpoint(request, "nexus_audit_logs", new JsonAction() {
            @Override
            public Object run() {
                int days = PatrolRequestValidator.parseBoundedInt(request.getParameter("days"), "days", 7, 1, 90);
                int limit = PatrolRequestValidator.validateLimit(request.getParameter("limit"), DEFAULT_LIMIT);
                String eventType = firstText(PatrolRequestValidator.validateAndSanitize(request.getParameter("eventType")));
                Map<String, Object> response = new LinkedHashMap<String, Object>();
                response.put("days", Integer.valueOf(days));
                response.put("eventType", eventType);
                response.put("rows", queryService.getAuditLogs(Integer.valueOf(days), eventType, limit));
                return response;
            }
        });
    }

    @RequestMapping(value = "/health/db", method = RequestMethod.GET)
    @ResponseBody
    public ResponseEntity<Object> healthDb(HttpServletRequest request) {
        return jsonEndpoint(request, "nexus_health_db", new JsonAction() {
            @Override
            public Object run() {
                NexusPrincipal principal = principal(request);
                return queryService.getDatabaseHealth(principal == null ? null : principal.getCompanyId());
            }
        });
    }

    @RequestMapping(value = "/reports/pkk2/pdf", method = RequestMethod.GET)
    @ResponseBody
    public void pkk2Pdf(HttpServletRequest request, HttpServletResponse response) throws Exception {
        proxyPdf(request, response, "nexus_report_pkk2_pdf", new PdfAction() {
            @Override
            public void run() throws Exception {
                pdfController.exportTableForSumReport2(request, response);
            }
        });
    }

    @RequestMapping(value = "/reports/pkk3/pdf", method = RequestMethod.GET)
    @ResponseBody
    public void pkk3Pdf(HttpServletRequest request, HttpServletResponse response) throws Exception {
        proxyPdf(request, response, "nexus_report_pkk3_pdf", new PdfAction() {
            @Override
            public void run() throws Exception {
                pdfController.exportTableForLog(request, response);
            }
        });
    }

    @RequestMapping(value = "/reports/pkk4/pdf", method = RequestMethod.GET)
    @ResponseBody
    public void pkk4Pdf(HttpServletRequest request, HttpServletResponse response) throws Exception {
        proxyPdf(request, response, "nexus_report_pkk4_pdf", new PdfAction() {
            @Override
            public void run() throws Exception {
                pdfController.exportTableForHistory(request, response);
            }
        });
    }

    @RequestMapping(value = "/reports/kpm/bundle", method = RequestMethod.GET)
    @ResponseBody
    public void kpmBundle(HttpServletRequest request, HttpServletResponse response) throws Exception {
        proxyPdf(request, response, "nexus_report_kpm_bundle", new PdfAction() {
            @Override
            public void run() throws Exception {
                pdfController.exportKpmBundle(request, response);
            }
        });
    }

    private ResponseEntity<Object> jsonEndpoint(HttpServletRequest request, String eventType, JsonAction action) {
        NexusPrincipal principal = principal(request);
        try {
            Object value = action.run();
            audit(request, eventType, principal, true, "success");
            return ResponseEntity.ok(value);
        }
        catch (IllegalArgumentException ex) {
            audit(request, eventType, principal, false, ex.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error("bad_request", ex.getMessage()));
        }
        catch (DataAccessException ex) {
            audit(request, eventType, principal, false, ex.getClass().getSimpleName());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error("database_error", rootMessage(ex)));
        }
        catch (Exception ex) {
            audit(request, eventType, principal, false, ex.getClass().getSimpleName());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error("server_error", ex.getMessage()));
        }
    }

    private void proxyPdf(HttpServletRequest request, HttpServletResponse response, String eventType, PdfAction action) throws Exception {
        NexusPrincipal principal = principal(request);
        try {
            action.run();
            audit(request, eventType, principal, true, "success");
        }
        catch (Exception ex) {
            audit(request, eventType, principal, false, ex.getClass().getSimpleName());
            if (!response.isCommitted()) {
                response.reset();
                response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"error\":\"server_error\",\"message\":\"" + jsonEscape(ex.getMessage()) + "\"}");
            }
            else {
                throw ex;
            }
        }
    }

    private NexusPrincipal principal(HttpServletRequest request) {
        Object value = request.getAttribute(JwtAuthenticationFilter.PRINCIPAL_ATTRIBUTE);
        if (value instanceof NexusPrincipal) {
            return (NexusPrincipal)value;
        }
        return null;
    }

    private Companys resolveCompany(String companyCode) {
        List companysList;
        if ("7.0".equals(this.softwareVersion) || "7.5".equals(this.softwareVersion) || "3.0".equals(this.softwareVersion)) {
            companysList = this.companysService.findAll();
            for (Object item : companysList) {
                Companys company = (Companys)item;
                if (company.getCompanycode() != null && company.getCompanycode().equalsIgnoreCase(companyCode)) {
                    return company;
                }
            }
            return companysList.isEmpty() ? null : (Companys)companysList.get(0);
        }
        if (companyCode.length() > 10) {
            companysList = this.companysService.findByCompanycodeOrContactPhone(companyCode, companyCode);
        }
        else {
            companysList = this.companysService.findByCompanycode(companyCode);
        }
        return companysList == null || companysList.isEmpty() ? null : (Companys)companysList.get(0);
    }

    private boolean isExpiredCompany(Companys company) {
        try {
            if (!"cloud".equals(this.softwareVersion) && !"M1.0".equals(this.softwareVersion)) {
                return false;
            }
            if (company.getSoftwareVersion() == 0) {
                return false;
            }
            String companyCode = company.getCompanycode() == null ? "" : company.getCompanycode().toLowerCase(Locale.ROOT);
            if ("syjwm_kfb".equals(companyCode) || "administrator".equals(companyCode) || "guest".equals(companyCode)) {
                return false;
            }
            String sysDate = new SimpleDateFormat("yyyy-MM-dd").format(new Date());
            String endDate = new SimpleDateFormat("yyyy-MM-dd").format(company.getEnddate());
            return Ut.CompareDate(sysDate, endDate) > 0;
        }
        catch (Exception ignored) {
            return false;
        }
    }

    private String decryptPassword(String password) {
        try {
            return Ut.aesDecrpyt(password);
        }
        catch (Exception ignored) {
            return password;
        }
    }

    private void audit(HttpServletRequest request, String eventType, NexusPrincipal principal, boolean success, String reason) {
        audit(request, eventType, principal == null ? null : principal.getCompanyCode(), principal == null ? null : principal.getUserName(), success, reason);
    }

    private void audit(HttpServletRequest request, String eventType, String companyCode, String userName, boolean success, String reason) {
        try {
            this.jdbcTemplate.update(
                "INSERT INTO enormity_audit_log (event_type, company_code, user_name, ip_address, success, reason, created_at) VALUES (?, ?, ?, ?, ?, ?, NOW())",
                eventType,
                companyCode,
                userName,
                clientIp(request),
                Integer.valueOf(success ? 1 : 0),
                trim(reason, 255));
        }
        catch (Exception ignored) {
        }
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            int comma = forwarded.indexOf(',');
            return comma >= 0 ? forwarded.substring(0, comma).trim() : forwarded.trim();
        }
        return request.getRemoteAddr();
    }

    private int parseLimit(String value) {
        return PatrolRequestValidator.validateLimit(value, DEFAULT_LIMIT);
    }

    private Integer resolveCompanyId(HttpServletRequest request) {
        NexusPrincipal current = principal(request);
        if (current != null && current.getCompanyId() != null) {
            return current.getCompanyId();
        }
        String companyId = request.getParameter("companyId");
        if (!StringUtils.hasText(companyId)) {
            return null;
        }
        int validatedCompanyId = PatrolRequestValidator.validateCompanyId(companyId);
        return validatedCompanyId <= 0 ? null : Integer.valueOf(validatedCompanyId);
    }

    private String validateDateOrDefault(String value) {
        if (!StringUtils.hasText(value)) {
            return new SimpleDateFormat("yyyy-MM-dd").format(new Date());
        }
        validateDate(value);
        return value;
    }

    private void validateDate(String value) {
        PatrolRequestValidator.validateDate(value);
    }

    private Map<String, Object> error(String code, String message) {
        Map<String, Object> error = new LinkedHashMap<String, Object>();
        error.put("error", code);
        error.put("message", message == null ? "" : message);
        return error;
    }

    private String rootMessage(Throwable ex) {
        Throwable cursor = ex;
        while (cursor.getCause() != null) {
            cursor = cursor.getCause();
        }
        return cursor.getMessage() == null ? ex.getMessage() : cursor.getMessage();
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private String bodyValue(Map<String, Object> body, String key) {
        if (body == null || !body.containsKey(key) || body.get(key) == null) {
            return null;
        }
        return String.valueOf(body.get(key));
    }

    private String trim(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private String jsonEscape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private interface JsonAction {
        Object run();
    }

    private interface PdfAction {
        void run() throws Exception;
    }
}
