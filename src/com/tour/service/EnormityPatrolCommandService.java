package com.tour.service;

import com.tour.dao.Companys;
import com.tour.dao.Logs;
import com.tour.dao.Tourdatas;
import com.tour.util.Ut;
import java.util.Date;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class EnormityPatrolCommandService {
    @Autowired
    private TourDataService tourDataService;
    @Autowired
    private TourdetaildatasService tourdetaildatasService;
    @Autowired
    private LogService logService;

    public boolean existPlanData(Integer planId, Date currentDate) {
        return this.tourDataService.ExistPlanData(planId, currentDate);
    }

    public int deletePlanData(Companys companys, List<Integer> tourIdList) throws Exception {
        Integer[] ids = tourIdList.toArray(new Integer[0]);
        List<Tourdatas> tourdatases = this.tourDataService.findByIdIn(ids);
        if (tourdatases.isEmpty()) {
            return 0;
        }
        this.tourDataService.deleteInBanch(tourdatases);
        for (Tourdatas td : tourdatases) {
            this.tourdetaildatasService.delDataByDataID(td.getTourdatasPK().getId());
            Logs log = Ut.SaveLog(companys, Ut.GetPropertyValue("Menu.Report"), Ut.GetPropertyValue("Search.DelReportData") + " -- " + Ut.GetPropertyValue("Dept.DeptName") + " -- " + td.getDeptname() + "; " + Ut.GetPropertyValue("Search.PlanGuard") + " -- " + td.getGuardname() + "; " + Ut.GetPropertyValue("Plan.Reader") + " -- " + td.getReaderinfo() + "; " + Ut.GetPropertyValue("Search.StartTime") + " -- " + td.getBegintime() + "; " + Ut.GetPropertyValue("Search.EndTime") + " -- " + td.getTourdatasPK().getEndtime() + "; " + Ut.GetPropertyValue("Plan.PlanName") + " -- " + td.getPlanname() + "; " + Ut.GetPropertyValue("Search.PlanTimes") + " -- " + td.getPlancount() + "; " + Ut.GetPropertyValue("Search.ArrivedTimes") + " -- " + td.getArrivedcount() + "; " + Ut.GetPropertyValue("Search.OmitTimes") + " -- " + td.getOmitcount(), Integer.valueOf(4), tourdatases.get(0).getReaderinfo());
            this.logService.save(log);
        }
        return tourdatases.size();
    }
}
