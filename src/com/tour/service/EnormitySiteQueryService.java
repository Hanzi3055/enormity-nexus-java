package com.tour.service;

import com.tour.dao.domain.SoundSiteData;
import com.tour.util.Ut;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.persistence.Query;
import org.springframework.stereotype.Service;

@Service
public class EnormitySiteQueryService {
    @PersistenceContext
    private EntityManager em;

    public List<SoundSiteData> loadAllSoundSiteData(List<Integer> userDeptIds) {
        if (userDeptIds == null || userDeptIds.isEmpty()) {
            return new ArrayList<SoundSiteData>();
        }
        Query query = this.em.createNativeQuery("SELECT s.SITEID, s.SITENAME, d.DEPTID, d.DEPTNAME, s.sitecode, s.sitetype,s.longitude, s.latitude FROM sitesound p INNER JOIN sites s ON p.SITEID = s.SITEID INNER JOIN depts d ON s.DEPTID = d.DEPTID where d.DEPTID in (:deptIds) GROUP BY p.SITEID ORDER BY d.DEPTID");
        query.setParameter("deptIds", userDeptIds);
        return this.mapSoundSiteRows(query.getResultList(), false);
    }

    public List<SoundSiteData> loadAllSoundSiteAndGpsData(List<Integer> userDeptIds) {
        if (userDeptIds == null || userDeptIds.isEmpty()) {
            return new ArrayList<SoundSiteData>();
        }
        Query query = this.em.createNativeQuery("SELECT s.SITEID, s.SITENAME, d.DEPTID, d.DEPTNAME, s.sitecode, s.sitetype, s.longitude, s.latitude, s.ERRORSPAN FROM sitesound p INNER JOIN sites s ON p.SITEID = s.SITEID INNER JOIN depts d ON s.DEPTID = d.DEPTID where d.DEPTID in (:deptIds) and s.sitetype = 0 GROUP BY p.SITEID ORDER BY d.DEPTID");
        query.setParameter("deptIds", userDeptIds);
        Query gpsQuery = this.em.createNativeQuery("SELECT s.SITEID, s.SITENAME, d.DEPTID, d.DEPTNAME, s.sitecode, s.sitetype, s.longitude, s.latitude, s.ERRORSPAN FROM sites s INNER JOIN depts d ON s.DEPTID = d.DEPTID where d.DEPTID in (:deptIds) and s.sitetype = 1 ORDER BY d.DEPTID");
        gpsQuery.setParameter("deptIds", userDeptIds);
        List list = query.getResultList();
        list.addAll(gpsQuery.getResultList());
        return this.mapSoundSiteRows(list, true);
    }

    public List<SoundSiteData> loadAllGpsSiteData(List<Integer> userDeptIds) {
        if (userDeptIds == null || userDeptIds.isEmpty()) {
            return new ArrayList<SoundSiteData>();
        }
        Query query = this.em.createNativeQuery("SELECT s.SITEID, s.SITENAME, d.DEPTID, d.DEPTNAME, s.sitecode, s.sitetype, s.longitude, s.latitude, s.ERRORSPAN FROM sites s INNER JOIN depts d ON s.DEPTID = d.DEPTID where d.DEPTID in (:deptIds) and s.sitetype = 1 ORDER BY d.DEPTID");
        query.setParameter("deptIds", userDeptIds);
        return this.mapSoundSiteRows(query.getResultList(), true);
    }

    private List<SoundSiteData> mapSoundSiteRows(List rows, boolean includeLocation) {
        ArrayList<SoundSiteData> siteDataList = new ArrayList<SoundSiteData>();
        if (rows == null || rows.isEmpty()) {
            return siteDataList;
        }
        for (Object row : rows) {
            Object[] obj = (Object[])row;
            SoundSiteData data = new SoundSiteData();
            data.setSiteid(Integer.valueOf(Integer.parseInt(obj[0].toString())));
            data.setSitename(obj[1].toString());
            data.setDeptid(Integer.valueOf(Integer.parseInt(obj[2].toString())));
            data.setDeptname(obj[3].toString());
            data.setSitecode(obj[4].toString());
            data.setSitetype(Integer.valueOf(Integer.parseInt(obj[5].toString())));
            data.setSitetypename("0".equals(obj[5].toString()) ? Ut.GetPropertyValue("Site.EM") : Ut.GetPropertyValue("Search.GPSdata"));
            if (includeLocation) {
                data.setLongitude(this.toBigDecimal(obj[6]));
                data.setLatitude(this.toBigDecimal(obj[7]));
                data.setErrorspan(Integer.valueOf(Integer.parseInt(obj[8].toString())));
            } else {
                data.setLongitude(BigDecimal.ZERO);
                data.setLatitude(BigDecimal.ZERO);
                data.setErrorspan(Integer.valueOf(0));
            }
            siteDataList.add(data);
        }
        return siteDataList;
    }

    private BigDecimal toBigDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        return new BigDecimal(value.toString());
    }
}
