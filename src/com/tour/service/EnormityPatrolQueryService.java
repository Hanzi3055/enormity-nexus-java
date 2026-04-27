package com.tour.service;

import com.tour.bean.ChartData;
import com.tour.dao.chart.FusionData;
import com.tour.dao.domain.CalendarData;
import com.tour.dao.domain.OmitDatas;
import com.tour.dao.domain.StaticData;
import com.tour.util.Ut;
import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Hashtable;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.persistence.Query;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class EnormityPatrolQueryService {
    private static final Logger log = LoggerFactory.getLogger(EnormityPatrolQueryService.class);

    @PersistenceContext
    private EntityManager em;

    public String queryStaticData(List<Integer> deptIds, List<Integer> guardIds, List<Integer> planIds, Date beginTime, Date endTime, Date localTime) {
        try {
            StringBuilder filterClause = new StringBuilder(" FROM Tourdatas t WHERE t.begintime >= :beginTime and t.tourdatasPK.endtime > :beginTime and t.tourdatasPK.endtime <= :endTime ");
            if (!deptIds.isEmpty()) {
                filterClause.append(" and t.deptid in :deptIds ");
            }
            if (!guardIds.isEmpty()) {
                filterClause.append(" and t.guardid in :guardIds ");
            }
            if (!planIds.isEmpty()) {
                filterClause.append(" and t.planid in :planIds ");
            }
            Query query1 = this.em.createQuery("SELECT SUM(t.arrivedcount) " + filterClause);
            Query query2 = this.em.createQuery("SELECT SUM(t.omitcount) " + filterClause + " and t.ltime <= :localTime");
            Query query3 = this.em.createQuery("SELECT SUM(t.omitcount) " + filterClause + " and t.ltime > :localTime");
            this.bindTourFilterParameters(query1, deptIds, guardIds, planIds, beginTime, endTime);
            this.bindTourFilterParameters(query2, deptIds, guardIds, planIds, beginTime, endTime);
            this.bindTourFilterParameters(query3, deptIds, guardIds, planIds, beginTime, endTime);
            query2.setParameter("localTime", (Object)localTime);
            query3.setParameter("localTime", (Object)localTime);
            int arrivedCount = this.toIntValue(query1.getSingleResult());
            int omitCount = this.toIntValue(query2.getSingleResult());
            int readyCount = this.toIntValue(query3.getSingleResult());
            return arrivedCount + "#" + omitCount + "#" + readyCount;
        }
        catch (Exception e) {
            log.error("[Enormity] queryStaticData failed: {}", e.getMessage(), e);
            return "0#0#0";
        }
    }

    public Hashtable<String, Serializable> queryStatisticsData(String selType, List<Integer> deptIdList, List<Integer> siteIdList, Date beginTime, Date endTime) {
        String querySelect;
        String groupBy;
        if ("0".equals(selType)) {
            querySelect = "select t.tourdetaildatasPK.id, t.deptname, (SUM(t.arrived) + SUM(t.omit)) AS PlanCount,SUM(t.arrived) AS ArrivedCount, SUM(t.omit) AS OmitCount,  t.deptid";
            groupBy = " GROUP BY t.deptname, t.deptid";
        } else if ("2".equals(selType)) {
            querySelect = "select t.tourdetaildatasPK.id, t.sitename, (SUM(t.arrived) + SUM(t.omit)) AS PlanCount, SUM(t.arrived) AS ArrivedCount, SUM(t.omit) AS OmitCount, t.siteid";
            groupBy = " GROUP BY t.siteid, t.sitename";
        } else if ("1".equals(selType)) {
            querySelect = "select t.tourdetaildatasPK.id, (case when t.guardname = '' then t.realguardname else t.guardname end) AS GuardName,(SUM(t.arrived) + SUM(t.omit)) AS PlanCount, SUM(t.arrived) AS ArrivedCount, SUM(t.omit) AS OmitCount, (case when t.guardid = 0 then t.realguardid else t.guardid end ) as guardid";
            groupBy = " GROUP BY (case when t.guardid = 0 then t.realguardid else t.guardid end ), (case when t.guardname = '' then t.realguardname else t.guardname end)";
        } else {
            querySelect = "select t.tourdetaildatasPK.id, t.planname, (SUM(t.arrived) + SUM(t.omit)) AS PlanCount,SUM(t.arrived) AS ArrivedCount, SUM(t.omit) AS OmitCount, t.planid";
            groupBy = " GROUP BY t.planname, t.planid";
        }
        StringBuilder queryStr = new StringBuilder(querySelect + " FROM Tourdetaildatas t where t.begintime >= :beginTime and t.tourdetaildatasPK.endtime > :beginTime and t.tourdetaildatasPK.endtime <= :endTime");
        if (!deptIdList.isEmpty()) {
            queryStr.append(" and t.deptid in :deptIds");
        }
        if (!siteIdList.isEmpty()) {
            queryStr.append(" and t.siteid in :siteIds");
        }
        queryStr.append(groupBy);
        Query query = this.em.createQuery(queryStr.toString());
        query.setParameter("beginTime", (Object)beginTime);
        query.setParameter("endTime", (Object)endTime);
        if (!deptIdList.isEmpty()) {
            query.setParameter("deptIds", deptIdList);
        }
        if (!siteIdList.isEmpty()) {
            query.setParameter("siteIds", siteIdList);
        }
        List list = query.getResultList();
        ArrayList<StaticData> sList = new ArrayList<StaticData>();
        for (Object row : list) {
            Object[] obj = (Object[])row;
            if (obj[0] == null) {
                continue;
            }
            StaticData sd = new StaticData();
            if ("0".equals(selType)) {
                sd.setDeptName(this.toSafeText(obj[1]));
                sd.setGuardName("");
                sd.setSiteName("");
                sd.setSelID(Integer.valueOf(this.toIntValue(obj[5])));
            } else if ("2".equals(selType)) {
                sd.setDeptName("");
                sd.setGuardName("");
                sd.setSiteName(this.toSafeText(obj[1]));
                sd.setSelID(Integer.valueOf(this.toIntValue(obj[5])));
            } else if ("1".equals(selType)) {
                sd.setDeptName("");
                sd.setGuardName(this.toSafeText(obj[1]));
                sd.setSiteName("");
                sd.setSelID(Integer.valueOf(this.toIntValue(obj[5])));
            } else if ("3".equals(selType)) {
                sd.setDeptName("");
                sd.setGuardName("");
                sd.setSiteName("");
                sd.setPlanName(this.toSafeText(obj[1]));
                sd.setSelID(Integer.valueOf(this.toIntValue(obj[5])));
            }
            int planCountInt = this.toIntValue(obj[2]);
            int arrivedCountInt = this.toIntValue(obj[3]);
            int omitCountInt = this.toIntValue(obj[4]);
            sd.setPlanCount(String.valueOf(planCountInt));
            sd.setArrivedCount(String.valueOf(arrivedCountInt));
            sd.setOmitCount(String.valueOf(omitCountInt));
            float planCount = planCountInt;
            if (planCount == 0.0f) {
                continue;
            }
            float arrivedCount = arrivedCountInt;
            float ar = arrivedCount / planCount * 100.0f;
            BigDecimal b = new BigDecimal(ar);
            float arriveRate = b.setScale(2, RoundingMode.HALF_UP).floatValue();
            float or = (planCount - arrivedCount) / planCount * 100.0f;
            b = new BigDecimal(or);
            float omitRate = b.setScale(2, RoundingMode.HALF_UP).floatValue();
            sd.setArrivedRate(arriveRate);
            sd.setOmitRate(omitRate);
            sList.add(sd);
        }
        Hashtable<String, Serializable> result = new Hashtable<String, Serializable>();
        result.put("data", sList);
        result.put("total", Integer.valueOf(sList.size()));
        ArrayList<FusionData> fusionDataList = new ArrayList<FusionData>();
        for (StaticData cht : sList) {
            FusionData fusionData = new FusionData();
            if ("0".equals(selType)) {
                fusionData.setLabel(cht.getDeptName());
            } else if ("1".equals(selType)) {
                fusionData.setLabel(cht.getGuardName());
            } else if ("2".equals(selType)) {
                fusionData.setLabel(cht.getSiteName());
            } else if ("3".equals(selType)) {
                fusionData.setLabel(cht.getPlanName());
            }
            fusionData.setName(Ut.GetPropertyValue("Search.ArrivedTimes"));
            fusionData.setTimes(this.toIntValue(cht.getArrivedCount()));
            fusionDataList.add(fusionData);
            fusionData = new FusionData();
            if ("0".equals(selType)) {
                fusionData.setLabel(cht.getDeptName());
            } else if ("1".equals(selType)) {
                fusionData.setLabel(cht.getGuardName());
            } else if ("2".equals(selType)) {
                fusionData.setLabel(cht.getSiteName());
            } else if ("3".equals(selType)) {
                fusionData.setLabel(cht.getPlanName());
            }
            fusionData.setName(Ut.GetPropertyValue("Search.OmitTimes"));
            fusionData.setTimes(this.toIntValue(cht.getOmitCount()));
            fusionDataList.add(fusionData);
        }
        result.put("chart", fusionDataList);
        return result;
    }

    public List<CalendarData> getSchedulerData(int year, int month, List<Integer> deptIdList, List<Integer> planIdList, List<Integer> guardIdList) throws Exception {
        SimpleDateFormat sdf1 = new SimpleDateFormat("yyyy-MM-dd 0:00:00");
        SimpleDateFormat sdf2 = new SimpleDateFormat("yyyy-MM-dd 23:59:59");
        ArrayList<CalendarData> calendarDataList = new ArrayList<CalendarData>();
        Date monthBegin = sdf1.parse(sdf1.format(this.getFirstDayOfMonth(year, month)));
        Date monthEnd = sdf2.parse(sdf2.format(this.getLastDayOfMonth(year, month)));
        if (deptIdList.isEmpty()) {
            return calendarDataList;
        }
        Date effectiveEnd = monthEnd.before(Ut.getCurrentTime()) ? monthEnd : Ut.getCurrentTime();
        if (monthBegin.after(effectiveEnd)) {
            return calendarDataList;
        }
        StringBuilder queryStr = new StringBuilder("select function('date', t.begintime), sum(t.plancount) as plancount, sum(t.arrivedcount) as arrivedcount, sum(t.omitcount) as omitcount from Tourdatas t where t.deptid in :deptIds and t.begintime >= :beginTime and (t.tourdatasPK.endtime > :beginTime and t.tourdatasPK.endtime <= :endTime) ");
        if (!planIdList.isEmpty()) {
            queryStr.append(" and t.planid in :planIds");
        }
        if (!guardIdList.isEmpty()) {
            queryStr.append(" and t.guardid in :guardIds");
        }
        queryStr.append(" group by function('date', t.begintime) order by function('date', t.begintime)");
        Query query = this.em.createQuery(queryStr.toString());
        query.setParameter("deptIds", deptIdList);
        if (!planIdList.isEmpty()) {
            query.setParameter("planIds", planIdList);
        }
        if (!guardIdList.isEmpty()) {
            query.setParameter("guardIds", guardIdList);
        }
        query.setParameter("beginTime", (Object)monthBegin);
        query.setParameter("endTime", (Object)effectiveEnd);
        List list = query.getResultList();
        Calendar cal = Calendar.getInstance();
        for (Object row : list) {
            Object[] obj = (Object[])row;
            if (obj[0] == null) {
                continue;
            }
            cal.setTime((Date)obj[0]);
            int dayOfMonth = cal.get(5);
            this.appendCalendarData(calendarDataList, month, dayOfMonth, "warning", Ut.GetPropertyValue("Search.PlanTimes"), obj[1]);
            this.appendCalendarData(calendarDataList, month, dayOfMonth, "success", Ut.GetPropertyValue("Search.ArrivedTimes"), obj[2]);
            this.appendCalendarData(calendarDataList, month, dayOfMonth, "error", Ut.GetPropertyValue("Search.OmitTimes"), obj[3]);
        }
        return calendarDataList;
    }

    public List<OmitDatas> getOmitDatas(Integer selID, String selType, List<Integer> siteIdList, Date beginTime, Date endTime) {
        StringBuilder queryStr = new StringBuilder("SELECT td.deptname, td.sitename, (case when td.guardname = '' then td.realguardname else td.guardname end) AS GuardName, td.readercode, td.planname, td.begintime, td.tourdetaildatasPK.endtime FROM Tourdetaildatas td WHERE td.arrived = 0 ");
        if ("0".equals(selType)) {
            queryStr.append(" and td.deptid = :selID");
        } else if ("1".equals(selType)) {
            queryStr.append(" and (td.realguardid = :selID or td.guardid = :selID)");
        } else if ("2".equals(selType)) {
            queryStr.append(" and td.siteid = :selID");
        } else if ("3".equals(selType)) {
            queryStr.append(" and td.planid = :selID");
        }
        if (!siteIdList.isEmpty() && !"2".equals(selType)) {
            queryStr.append(" and td.siteid in :siteIds");
        }
        queryStr.append(" and td.begintime >= :beginTime and td.tourdetaildatasPK.endtime > :beginTime and td.tourdetaildatasPK.endtime <= :endTime");
        Query query = this.em.createQuery(queryStr.toString());
        query.setParameter("selID", selID);
        if (!siteIdList.isEmpty() && !"2".equals(selType)) {
            query.setParameter("siteIds", siteIdList);
        }
        query.setParameter("beginTime", (Object)beginTime);
        query.setParameter("endTime", (Object)endTime);
        List list = query.getResultList();
        ArrayList<OmitDatas> sList = new ArrayList<OmitDatas>();
        for (Object row : list) {
            Object[] obj = (Object[])row;
            OmitDatas sd = new OmitDatas();
            sd.setDeptname(this.toSafeText(obj[0]));
            sd.setSitename(this.toSafeText(obj[1]));
            sd.setGuardname(this.toSafeText(obj[2]));
            sd.setReadercode(this.toSafeText(obj[3]));
            sd.setPlanname(this.toSafeText(obj[4]));
            sd.setBegintime(this.toSafeText(obj[5]));
            sd.setEndtime(this.toSafeText(obj[6]));
            sList.add(sd);
        }
        return sList;
    }

    private void appendCalendarData(List<CalendarData> calendarDataList, int month, int dayOfMonth, String type, String label, Object value) {
        if (value == null) {
            return;
        }
        CalendarData calendarData = new CalendarData();
        calendarData.setType(type);
        calendarData.setContent(label + ": " + value);
        calendarData.setDate(dayOfMonth);
        calendarData.setMonth(month - 1);
        calendarDataList.add(calendarData);
    }

    private void bindTourFilterParameters(Query query, List<Integer> deptIds, List<Integer> guardIds, List<Integer> planIds, Date beginTime, Date endTime) {
        query.setParameter("beginTime", (Object)beginTime);
        query.setParameter("endTime", (Object)endTime);
        if (!deptIds.isEmpty()) {
            query.setParameter("deptIds", deptIds);
        }
        if (!guardIds.isEmpty()) {
            query.setParameter("guardIds", guardIds);
        }
        if (!planIds.isEmpty()) {
            query.setParameter("planIds", planIds);
        }
    }

    private int toIntValue(Object value) {
        if (value == null) {
            return 0;
        }
        if (value instanceof Number) {
            return ((Number)value).intValue();
        }
        return Integer.parseInt(value.toString());
    }

    private String toSafeText(Object value) {
        return value == null ? "" : value.toString();
    }

    private Date getFirstDayOfMonth(int year, int month) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(year, month - 1, 1, 0, 0, 0);
        calendar.set(14, 0);
        return calendar.getTime();
    }

    private Date getLastDayOfMonth(int year, int month) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(year, month - 1, 1, 23, 59, 59);
        calendar.set(14, 999);
        calendar.set(5, calendar.getActualMaximum(5));
        return calendar.getTime();
    }
}
