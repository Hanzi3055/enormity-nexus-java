package com.tour.service;

import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.persistence.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class EnormityGuardQueryService {
    @PersistenceContext
    private EntityManager em;

    public List getLeaderboard(Integer companyId, int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 100);
        StringBuilder sql = new StringBuilder("SELECT companyId, guardId, guardName, scansToday AS totalScans, currentStreak AS activeDays, CASE WHEN currentStreak > 0 THEN ROUND(scans30Days / currentStreak, 2) ELSE scans30Days END AS avgScansPerDay, status AS topSite FROM v_guard_leaderboard");
        if (companyId != null) {
            sql.append(" WHERE companyId = :cid");
        }
        sql.append(" ORDER BY totalScans DESC LIMIT ").append(safeLimit);
        Query query = this.em.createNativeQuery(sql.toString());
        if (companyId != null) {
            query.setParameter("cid", companyId);
        }
        return query.getResultList();
    }

    public List getStreakLeaderboard(Integer companyId, int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 100);
        StringBuilder sql = new StringBuilder("SELECT * FROM enormity_guard_streaks");
        if (companyId != null) {
            sql.append(" WHERE companyid = :cid");
        }
        sql.append(" ORDER BY current_streak DESC, longest_streak DESC LIMIT ").append(safeLimit);
        Query query = this.em.createNativeQuery(sql.toString());
        if (companyId != null) {
            query.setParameter("cid", companyId);
        }
        return query.getResultList();
    }

    public List getGuardHistory(Integer guardId, int days) {
        int safeDays = Math.min(Math.max(days, 1), 90);
        String sql = "SELECT DATE(HAPPENTIME) AS patrolDate, COUNT(*) AS scans " +
            "FROM historydatas WHERE GUARDID = :gid " +
            "AND HAPPENTIME >= DATE_SUB(CURDATE(), INTERVAL " + safeDays + " DAY) " +
            "GROUP BY DATE(HAPPENTIME) ORDER BY patrolDate DESC";
        return this.em.createNativeQuery(sql).setParameter("gid", guardId).getResultList();
    }

    public List getIdleGuards(Integer companyId) {
        StringBuilder sql = new StringBuilder(
            "SELECT g.GUARDID, g.GUARDNAME, g.COMPANYID, g.DEPTID " +
                "FROM guards g WHERE g.DELETED = 0 " +
                "AND g.GUARDID NOT IN (SELECT DISTINCT GUARDID FROM historydatas WHERE DATE(HAPPENTIME) = CURDATE())");
        if (companyId != null) {
            sql.append(" AND g.COMPANYID = :cid");
        }
        Query query = this.em.createNativeQuery(sql.toString());
        if (companyId != null) {
            query.setParameter("cid", companyId);
        }
        return query.getResultList();
    }
}
