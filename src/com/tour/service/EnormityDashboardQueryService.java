package com.tour.service;

import com.tour.bean.ChartData;
import com.tour.bean.SystemDeviceData;
import com.tour.bean.SystemGuardData;
import com.tour.bean.SystemPlanData;
import com.tour.bean.SystemSiteData;
import com.tour.util.PatrolRequestValidator;
import com.tour.util.Ut;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Date;
import java.util.Hashtable;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.persistence.Query;
import org.springframework.stereotype.Service;

@Service
public class EnormityDashboardQueryService {
    @PersistenceContext
    private EntityManager em;

    public String getDeptidsByUserid(Integer userid) {
        return this.joinIntegerList(this.getDeptIdListByUserid(userid));
    }

    public List<Integer> getDeptIdListByUserid(Integer userid) {
        Query query = this.em.createNativeQuery("select u.DEPTID from userdepts u where u.USERID = :userid");
        query.setParameter("userid", userid);
        List deptids = query.getResultList();
        ArrayList<Integer> deptid = new ArrayList<Integer>();
        for (Object row : deptids) {
            Integer d = Integer.valueOf(row.toString());
            if (deptid.contains(d)) {
                continue;
            }
            deptid.add(d);
        }
        return deptid;
    }

    public Hashtable<String, Object> queryBasicOverview(Integer userid, Integer companyId, String userTimezone) throws Exception {
        List<Integer> deptIds = this.getDeptIdListByUserid(userid);
        if (deptIds.isEmpty()) {
            return this.createEmptyOverview();
        }
        Query query = this.em.createNativeQuery("select count(1) from sites s where s.DEPTID in (:deptIds)");
        query.setParameter("deptIds", deptIds);
        SystemSiteData site = new SystemSiteData();
        site.setTotal(Integer.parseInt(query.getSingleResult().toString()));
        query = this.em.createNativeQuery("SELECT COUNT(DISTINCT(p.SITEID)) from plansites p WHERE p.SITEID IN (SELECT s.SITEID FROM sites s WHERE s.DEPTID IN (SELECT d.DEPTID FROM depts d WHERE d.deptid in (:deptIds)))");
        query.setParameter("deptIds", deptIds);
        site.setUsed(Integer.parseInt(query.getSingleResult().toString()));
        query = this.em.createNativeQuery("select count(1) from guards g where g.DEPTID in (:deptIds)");
        query.setParameter("deptIds", deptIds);
        SystemGuardData guard = new SystemGuardData();
        guard.setTotal(Integer.parseInt(query.getSingleResult().toString()));
        query = this.em.createNativeQuery("select count(1) from plans p where p.DEPTID in (:deptIds)");
        query.setParameter("deptIds", deptIds);
        SystemPlanData plan = new SystemPlanData();
        plan.setTotal(query.getSingleResult().toString());
        query = this.em.createNativeQuery("select count(1) from plans p where p.DEPTID in (:deptIds) and p.ENDDATE < :currentTime");
        query.setParameter("deptIds", deptIds);
        query.setParameter("currentTime", (Object)Ut.getSpecifiedTimeFromUTC(userTimezone));
        plan.setExpired(query.getSingleResult().toString());
        query = this.em.createNativeQuery("select count(1) from readers p where p.COMPANYID = :companyId");
        query.setParameter("companyId", companyId);
        SystemDeviceData device = new SystemDeviceData();
        device.setTotal(Integer.parseInt(query.getSingleResult().toString()));
        Hashtable<String, Object> hashtable = new Hashtable<String, Object>();
        hashtable.put("site", site);
        hashtable.put("guard", guard);
        hashtable.put("plan", plan);
        hashtable.put("device", device);
        return hashtable;
    }

    public List<ChartData> queryChartRank(Integer userid, String deptIds, String startDate, String endDate, String rankType) throws Exception {
        Date beginTime = PatrolRequestValidator.parseDateTimeParam(startDate, "startDate", false);
        Date endTimeValue = PatrolRequestValidator.parseDateTimeParam(endDate, "endDate", false);
        if (endTimeValue.before(beginTime)) {
            throw new IllegalArgumentException("endDate must be after startDate");
        }
        List<Integer> deptIdList = (deptIds == null || deptIds.equals("")) ? this.getDeptIdListByUserid(userid) : PatrolRequestValidator.parseIntegerList(deptIds, "deptItems", false);
        ArrayList<ChartData> rankList = new ArrayList<ChartData>();
        if (deptIdList.isEmpty()) {
            return rankList;
        }
        Query query = this.em.createQuery(this.buildChartRankQuery(rankType));
        query.setParameter("beginTime", (Object)beginTime);
        query.setParameter("endTime", (Object)endTimeValue);
        query.setParameter("deptIds", deptIdList);
        List mapDataList = query.getResultList();
        for (Object row : mapDataList) {
            Object[] mapData = (Object[])row;
            ChartData model = new ChartData();
            model.setLabel(mapData[0].toString());
            float planCount = Float.parseFloat(mapData[1].toString());
            if (planCount == 0.0f) {
                continue;
            }
            float arrivedCount = Float.parseFloat(mapData[2].toString());
            float ar = arrivedCount / planCount * 100.0f;
            BigDecimal b = new BigDecimal(ar);
            float arriveRate = b.setScale(2, RoundingMode.HALF_UP).floatValue();
            model.setValue(Float.valueOf(arriveRate));
            rankList.add(model);
        }
        return rankList;
    }

    private Hashtable<String, Object> createEmptyOverview() {
        SystemSiteData site = new SystemSiteData();
        site.setTotal(0);
        site.setUsed(0);
        SystemGuardData guard = new SystemGuardData();
        guard.setTotal(0);
        SystemPlanData plan = new SystemPlanData();
        plan.setTotal("0");
        plan.setExpired("0");
        SystemDeviceData device = new SystemDeviceData();
        device.setTotal(0);
        Hashtable<String, Object> hashtable = new Hashtable<String, Object>();
        hashtable.put("site", site);
        hashtable.put("guard", guard);
        hashtable.put("plan", plan);
        hashtable.put("device", device);
        return hashtable;
    }

    private String buildChartRankQuery(String rankType) {
        if ("deptName".equals(rankType)) {
            return "select t.deptname, sum(t.plancount) AS PlanCount, sum(t.arrivedcount) AS ArrivedCount, sum(t.omitcount) AS OmitCount, t.deptid "
                + "FROM Tourdatas t where t.begintime >= :beginTime and t.tourdatasPK.endtime > :beginTime and t.tourdatasPK.endtime <= :endTime "
                + "and t.deptid in :deptIds GROUP BY t.deptname";
        }
        if ("siteName".equals(rankType)) {
            return "SELECT t.sitename, (SUM(t.arrived) + SUM(t.omit)) AS PlanCount, SUM(t.arrived) AS ArrivedCount, SUM(t.omit) AS OmitCount, t.siteid "
                + "FROM Tourdetaildatas t where t.begintime >= :beginTime and t.tourdetaildatasPK.endtime > :beginTime and t.tourdetaildatasPK.endtime <= :endTime "
                + "and t.deptid in :deptIds GROUP BY t.siteid, t.sitename";
        }
        if ("realGuardName".equals(rankType)) {
            return "select (case when t.guardname = '' then t.realguardname else t.guardname end) AS GuardName, "
                + "(SUM(t.arrived) + SUM(t.omit)) AS PlanCount, SUM(t.arrived) AS ArrivedCount, SUM(t.omit) AS OmitCount, "
                + "(case when t.guardid = 0 then t.realguardid else t.guardid end) as guardid "
                + "FROM Tourdetaildatas t where t.begintime >= :beginTime and t.tourdetaildatasPK.endtime > :beginTime and t.tourdetaildatasPK.endtime <= :endTime "
                + "and t.deptid in :deptIds GROUP BY (case when t.guardid = 0 then t.realguardid else t.guardid end)";
        }
        if ("planName".equals(rankType)) {
            return "select t.planname, sum(t.plancount) AS PlanCount, sum(t.arrivedcount) AS ArrivedCount, sum(t.omitcount) AS OmitCount, t.planid "
                + "FROM Tourdatas t where t.begintime >= :beginTime and t.tourdatasPK.endtime > :beginTime and t.tourdatasPK.endtime <= :endTime "
                + "and t.deptid in :deptIds GROUP BY t.planname";
        }
        throw new IllegalArgumentException("rankType is invalid");
    }

    private String joinIntegerList(List<Integer> values) {
        StringBuilder result = new StringBuilder();
        for (Integer value : values) {
            if (result.length() > 0) {
                result.append(",");
            }
            result.append(value);
        }
        return result.toString();
    }
}
