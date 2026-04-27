package com.tour.service;

import com.tour.dao.Collsites;
import com.tour.dao.Companys;
import com.tour.dao.Depts;
import com.tour.dao.Logs;
import com.tour.dao.Mappatroldatas;
import com.tour.dao.Plans;
import com.tour.dao.Plansites;
import com.tour.dao.Sites;
import com.tour.dao.domain.PointData;
import com.tour.repository.MobiledatasRepository;
import com.tour.util.Help;
import com.tour.util.Ut;
import java.io.File;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import javax.annotation.Resource;
import javax.persistence.EntityManager;
import javax.persistence.ParameterMode;
import javax.persistence.PersistenceContext;
import javax.persistence.StoredProcedureQuery;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional
public class EnormitySiteCommandService {
    private static final Logger log = LoggerFactory.getLogger(EnormitySiteCommandService.class);

    @Autowired
    private SiteService siteService;
    @Autowired
    private EventService eventService;
    @Autowired
    private EmployeeService employeeService;
    @Autowired
    private DeptsService deptService;
    @Autowired
    private SitesounddownService sitesounddownService;
    @Autowired
    private CollSitesService collSitesService;
    @Autowired
    private MappatroldatasService mappatroldatasService;
    @Autowired
    private PlansiteService plansiteService;
    @Autowired
    private PlanService planService;
    @Autowired
    private LogService logService;
    @Resource
    private MobiledatasRepository mobiledatasRepository;
    @Value("${softwareVersion}")
    private String softwareVersion;
    @Value("${uploadDataType}")
    private String uploadDataType;
    @Value("${cloudVersion}")
    private String cloudVersion;
    @PersistenceContext
    private EntityManager em;
    private final Help help = new Help();

    public String saveData(Companys companys, Integer deptId, String siteType, String siteName, String siteCode, String longitude, String latitude, String errorSpan) throws Exception {
        if ("guest".equals(companys.getCompanycode())) {
            return this.siteService.SaveMockData(deptId.intValue(), siteName, siteCode);
        }
        return this.siteService.SaveData(deptId.intValue(), siteType, siteName, siteCode, longitude, latitude, errorSpan);
    }

    public String saveDataUpdate(Companys companys, Integer deptId, Integer siteId, String siteName, String siteCode, String longitude, String latitude, String errorSpan) throws Exception {
        if ("guest".equals(companys.getCompanycode())) {
            return this.siteService.SaveMockData_U(String.valueOf(siteId), siteName, siteCode);
        }
        return this.siteService.SaveData_U(deptId.intValue(), siteId.intValue(), siteName, siteCode, longitude, latitude, errorSpan);
    }

    public void deleteData(Companys companys, List<Integer> siteIdList) throws Exception {
        if ("guest".equals(companys.getCompanycode())) {
            StringBuilder idsBuilder = new StringBuilder();
            for (Integer siteId : siteIdList) {
                if (idsBuilder.length() > 0) {
                    idsBuilder.append(",");
                }
                idsBuilder.append(siteId);
            }
            this.siteService.DeleteMockData(idsBuilder.toString());
            return;
        }
        this.siteService.DeleteData(this.toStringArray(siteIdList));
    }

    public String moveSite(Companys companys, Integer siteId, Integer flag) {
        if ("guest".equals(companys.getCompanycode())) {
            return Ut.GetPropertyValue("Guest.msg");
        }
        this.siteService.MoveSite(siteId, flag);
        return "success";
    }

    public String saveBatchData(Companys companys, Integer deptId, String fileName, String deviceType, String readerCode, String base64String) throws Exception {
        String filepath;
        String countryCode = Ut.GetCountryCode();
        if (!(deviceType.equals("7168") || deviceType.equals("7169") || deviceType.equals("7170"))) {
            if (!this.help.IsRegvDevice(deviceType, countryCode)) {
                return "info" + Ut.GetPropertyValue("Reader.UnRegv");
            }
            if (this.softwareVersion.equals("cloud") || this.softwareVersion.equals("M1.0")) {
                String res = this.help.IsRegvReaderCode(deviceType, readerCode);
                if (res.charAt(0) == '0') {
                    return "info" + Ut.GetPropertyValue("Reader.Undefine");
                }
                this.help.updateLastContent(Ut.GetPropertyValue("Event.BatchRead") + " " + Ut.GetPropertyValue("Site.Title"), res.substring(1));
            }
        }
        String companyCode = companys.getConutryCode();
        int readDataType = companys.getExportfunc();
        if (readDataType == 1 || this.uploadDataType.equals("1")) {
            filepath = Ut.HandleBase64Data(fileName, base64String);
            if (!filepath.startsWith("OK")) {
                return "info" + Ut.GetPropertyValue("Sys.UploadDataFiled");
            }
            filepath = filepath.substring(2);
        } else {
            File file = new File(Ut.getResourcePath() + "UploadDatas", fileName);
            filepath = file.getPath();
        }
        List<String> records = deviceType.equals("6148") || deviceType.equals("6149") || deviceType.equals("6150") || deviceType.equals("6151") || deviceType.equals("5121") || deviceType.equals("5122") || deviceType.equals("5129") || deviceType.equals("7168") || deviceType.equals("7169") || deviceType.equals("7170") ? Ut.handleCollData(filepath, "Batch", deviceType) : (companyCode.equals("86") && this.softwareVersion.equals("cloud") && !this.cloudVersion.equals("Overseas") ? Ut.handleCloudData(filepath, "Batch") : Ut.handleData(filepath, "Batch", deviceType));
        if (records == null) {
            return "info" + Ut.GetPropertyValue("Reader.CommFailed");
        }
        if (records.isEmpty()) {
            return "info" + Ut.GetPropertyValue("Reader.NoData");
        }
        if ("error".equals(records.get(0))) {
            return "info" + Ut.GetPropertyValue("Sys.BatchReadFailed");
        }
        ArrayList<String> codeList = new ArrayList<String>();
        for (String str : records) {
            if (!codeList.contains(str)) {
                codeList.add(str);
            }
        }
        return this.siteService.SaveBanchData(deptId.intValue(), codeList, fileName.substring(0, 13).toUpperCase());
    }

    public String importDataFromExcel(Companys companys, Integer deptId, MultipartFile file) throws Exception {
        InputStream inputStream = file.getInputStream();
        org.apache.poi.ss.usermodel.Workbook wb = null;
        try {
            String siteName;
            String siteCode;
            org.apache.poi.ss.usermodel.Row hssfRow;
            int rowNum;
            wb = Ut.CreateWorkBbook(inputStream);
            org.apache.poi.ss.usermodel.Sheet sheet = wb.getSheetAt(0);
            List<Depts> deptsList = this.deptService.findByDeptid(deptId.intValue());
            if (deptsList.isEmpty()) {
                throw new IllegalArgumentException("deptid is invalid");
            }
            ArrayList<String> siteCodeList = new ArrayList<String>();
            ArrayList<String> siteNameList = new ArrayList<String>();
            int totalRecord = sheet.getLastRowNum();
            if (totalRecord > 1000) {
                return Ut.GetPropertyValue("Site.ImportCount");
            }
            for (rowNum = 1; rowNum <= totalRecord; ++rowNum) {
                hssfRow = sheet.getRow(rowNum);
                if (hssfRow == null) {
                    continue;
                }
                siteCode = Ut.convertLetter(hssfRow.getCell(0));
                siteName = Ut.formatCell(hssfRow.getCell(1));
                if (!siteCode.equals("") && siteCodeList.contains(siteCode) && hssfRow.getCell(2) == null) {
                    return Ut.GetPropertyValue("Site.SiteCode") + " [" + siteCode + "]" + Ut.GetPropertyValue("Excel.RepeatCode");
                }
                if (!Ut.verify10Dex(siteCode).booleanValue() && !deptsList.get(0).getCompanyid().getDevicetype().equals("5000Mobile")) {
                    return Ut.GetPropertyValue("Sys.WrongCode") + " [" + siteCode + "]";
                }
                if (siteNameList.contains(siteName)) {
                    return Ut.GetPropertyValue("Site.SiteName") + " [" + siteName + "]" + Ut.GetPropertyValue("Excel.RepeatCode");
                }
                siteCodeList.add(siteCode);
                siteNameList.add(siteName);
                if (siteCode.equals("")) {
                    return Ut.GetPropertyValue("Excel.ExitBlankCode");
                }
                if (siteName.equals("")) {
                    return Ut.GetPropertyValue("Excel.ExitBlankName");
                }
                if (siteName.startsWith("@")) {
                    return Ut.GetPropertyValue("Site.SiteName") + " [" + siteName + "]" + Ut.GetPropertyValue("Excel.NameBegin");
                }
                if (siteName.length() > 50) {
                    return Ut.GetPropertyValue("Site.SiteName") + " [" + siteName + "]" + Ut.GetPropertyValue("Excel.MaxNameLength");
                }
                boolean gpsCheckpoint = false;
                if (hssfRow.getCell(5) != null && "GPS".equals(hssfRow.getCell(5).getStringCellValue())) {
                    gpsCheckpoint = true;
                }
                if (!(this.employeeService.findByGuardcode(siteCode).size() <= 0 && this.eventService.findByEventcode(siteCode).size() <= 0 && this.siteService.findBySitecode(siteCode).size() <= 0 || gpsCheckpoint)) {
                    return Ut.GetPropertyValue("Site.SiteCode") + " [" + siteCode + "]" + Ut.GetPropertyValue("Excel.ExitInSystem");
                }
                if (this.siteService.findByDeptidAndSitename(deptsList.get(0), siteName).size() > 0) {
                    return Ut.GetPropertyValue("Site.SiteName") + " [" + siteName + "]" + Ut.GetPropertyValue("Excel.ExitInSystem");
                }
            }
            for (rowNum = 1; rowNum <= totalRecord; ++rowNum) {
                hssfRow = sheet.getRow(rowNum);
                if (hssfRow == null) {
                    continue;
                }
                siteCode = Ut.convertLetter(hssfRow.getCell(0));
                siteName = Ut.formatCell(hssfRow.getCell(1));
                String longitude = "0";
                String latitude = "0";
                int errorSpan = 0;
                int siteType = 0;
                if (hssfRow.getCell(2) != null) {
                    longitude = hssfRow.getCell(2).toString();
                }
                if (hssfRow.getCell(3) != null) {
                    latitude = hssfRow.getCell(3).toString();
                }
                if (hssfRow.getCell(4) != null) {
                    try {
                        String errSpan = hssfRow.getCell(4).toString();
                        if (errSpan.contains(".")) {
                            errorSpan = Integer.parseInt(errSpan.substring(0, errSpan.indexOf(".")));
                        } else if (!errSpan.trim().equals("")) {
                            errorSpan = Integer.parseInt(errSpan);
                        }
                    }
                    catch (NumberFormatException e) {
                        log.error("[Enormity] importDataFromExcel invalid ErrorSpan: {}", e.getMessage(), e);
                        return Ut.GetPropertyValue("Plan.WrongDigital");
                    }
                }
                if (hssfRow.getCell(5) != null) {
                    String selSiteType = hssfRow.getCell(5).getStringCellValue();
                    if (selSiteType.equals("GPS")) {
                        siteType = this.softwareVersion.equals("3.0") ? 1 : 3;
                    } else if (selSiteType.equals(Ut.GetPropertyValue("Site.QR"))) {
                        siteType = this.softwareVersion.equals("3.0") ? 0 : 2;
                    } else if (selSiteType.equals(Ut.GetPropertyValue("Site.Bluetooth"))) {
                        siteType = this.softwareVersion.equals("3.0") ? 2 : 4;
                    } else if (selSiteType.equals("NFC")) {
                        siteType = this.softwareVersion.equals("3.0") ? 3 : 5;
                    } else if (selSiteType.equals(Ut.GetPropertyValue("Site.EM"))) {
                        siteType = 0;
                    } else {
                        return Ut.GetPropertyValue("Site.ImportErr") + " " + selSiteType;
                    }
                }
                this.siteService.ImportData(deptsList.get(0), siteName, this.getMaxSN(deptsList), siteCode, siteType, longitude, latitude, errorSpan, this.help.getDeviceTypes(companys));
            }
            return "success" + totalRecord;
        }
        finally {
            inputStream.close();
            if (wb != null) {
                wb.close();
            }
        }
    }

    public String transferSites(Companys companys, List<Integer> siteIdList, Integer deptId) {
        if ("guest".equals(companys.getCompanycode())) {
            return Ut.GetPropertyValue("Guest.msg");
        }
        return this.siteService.TransferSites(this.toIntegerArray(siteIdList), deptId.intValue());
    }

    public String saveSiteVoices(String readerCode, String[] downSites, Companys companys) {
        return this.siteService.SaveSiteVoices(readerCode, downSites, companys);
    }

    public void updateSiteVoices(String[] siteCodes) {
        this.sitesounddownService.updateBySitecode(siteCodes);
    }

    public void updateAllSiteVoices(String readerCode) {
        this.sitesounddownService.updateAllBySitecode(readerCode);
    }

    public List<Collsites> loadCollSites(Companys companys) {
        return this.collSitesService.findByDeptidAndCompanyid(0, companys);
    }

    public String saveCollSites(List<Integer> siteIdList, int deptId) {
        return this.siteService.saveCollSites(this.toStringArray(siteIdList), deptId);
    }

    public void deleteCollSites(List<Integer> siteIdList) {
        this.collSitesService.DeleteData(this.toStringArray(siteIdList));
    }

    public void moveSitePlace(Integer siteId, String longitude, String latitude) {
        BigDecimal lon = new BigDecimal(longitude);
        BigDecimal lat = new BigDecimal(latitude);
        PointData pd = new PointData(lon.doubleValue(), lat.doubleValue());
        PointData bdData = Ut.Gcj02ToBD09(pd);
        BigDecimal bdLon = BigDecimal.valueOf(bdData.getX()).setScale(6, RoundingMode.HALF_UP);
        BigDecimal bdLat = BigDecimal.valueOf(bdData.getY()).setScale(6, RoundingMode.HALF_UP);
        PointData wData = Ut.GCJ02ToWGS84(pd);
        BigDecimal wsLon = BigDecimal.valueOf(wData.getX());
        BigDecimal wsLat = BigDecimal.valueOf(wData.getY());
        BigDecimal gcjLon = lon.setScale(6, RoundingMode.HALF_UP);
        BigDecimal gcjLat = lat.setScale(6, RoundingMode.HALF_UP);
        this.siteService.moveGpsSite(siteId, wsLon, wsLat, gcjLon, gcjLat, bdLon, bdLat);
        this.mappatroldatasService.UpdateSiteBySiteID(siteId, gcjLon, gcjLat);
    }

    public void saveCoordinate(Integer siteId, String longitude, String latitude, String coorType, Integer companyId, String countryCode, Companys companys) {
        List<Sites> list = this.siteService.findBySiteid(siteId);
        if (list.isEmpty()) {
            throw new IllegalArgumentException("SiteID is invalid");
        }
        Sites sites = list.get(0);
        BigDecimal lng = new BigDecimal(longitude).setScale(6, RoundingMode.HALF_UP);
        BigDecimal lat = new BigDecimal(latitude).setScale(6, RoundingMode.HALF_UP);
        if ("G".equals(coorType)) {
            if ("86".equals(countryCode)) {
                PointData gsj02Data = new PointData(lng.doubleValue(), lat.doubleValue());
                PointData wgs84Data = Ut.GCJ02ToWGS84(gsj02Data);
                BigDecimal wgs84Lng = BigDecimal.valueOf(wgs84Data.getX());
                BigDecimal wgs84Lat = BigDecimal.valueOf(wgs84Data.getY());
                PointData bdData = Ut.Gcj02ToBD09(wgs84Data);
                BigDecimal bdLng = BigDecimal.valueOf(bdData.getX());
                BigDecimal bdLat = BigDecimal.valueOf(bdData.getY());
                this.siteService.updateMapData(wgs84Lng, wgs84Lat, lng, lat, bdLng, bdLat, siteId);
                this.genMapSite(siteId, companyId, lng, lat);
            } else {
                this.siteService.updateMapData(lng, lat, lng, lat, lng, lat, siteId);
                this.genMapSite(siteId, companyId, lng, lat);
            }
            this.saveSiteCoordinateLog(companys, Ut.GetPropertyValue("Site.AddSite"), sites.getSitename(), lng, lat, 1);
            return;
        }
        if ("B".equals(coorType)) {
            PointData bdyData = new PointData(lng.doubleValue(), lat.doubleValue());
            BigDecimal bdyLng = BigDecimal.valueOf(bdyData.getX());
            BigDecimal bdyLat = BigDecimal.valueOf(bdyData.getY());
            PointData gcjData = Ut.BD09ToGcj02(bdyData);
            BigDecimal gcjLng = BigDecimal.valueOf(gcjData.getX());
            BigDecimal gcjLat = BigDecimal.valueOf(gcjData.getY());
            PointData wgsData = Ut.GCJ02ToWGS84(gcjData);
            BigDecimal wsgLng = BigDecimal.valueOf(wgsData.getX());
            BigDecimal wsgLat = BigDecimal.valueOf(wgsData.getY());
            this.siteService.updateMapData(wsgLng, wsgLat, gcjLng, gcjLat, bdyLng, bdyLat, siteId);
            this.genMapSite(siteId, companyId, bdyLng, bdyLat);
            this.saveSiteCoordinateLog(companys, Ut.GetPropertyValue("Site.AddSite"), sites.getSitename(), bdyLng, bdyLat, 1);
            return;
        }
        if ("S".equals(coorType)) {
            PointData rawData = new PointData(lng.doubleValue(), lat.doubleValue());
            BigDecimal rawLng = BigDecimal.valueOf(rawData.getX());
            BigDecimal rawLat = BigDecimal.valueOf(rawData.getY());
            this.siteService.updateMapData(rawLng, rawLat, rawLng, rawLat, rawLng, rawLat, siteId);
            this.genMapSite(siteId, companyId, rawLng, rawLat);
            this.saveSiteCoordinateLog(companys, Ut.GetPropertyValue("Site.AddSite"), sites.getSitename(), rawLng, rawLat, 1);
            return;
        }
        if ("D".equals(coorType)) {
            this.siteService.deleteMapSite(siteId);
            List<Mappatroldatas> mpList = this.mappatroldatasService.findBySiteid(siteId);
            if (!mpList.isEmpty()) {
                this.mappatroldatasService.deleteInBanch(mpList);
            }
            this.saveSiteCoordinateLog(companys, Ut.GetPropertyValue("Site.DelSite"), sites.getSitename(), lng, lat, 4);
            return;
        }
        throw new IllegalArgumentException("CoorType is invalid");
    }

    public void saveRandomMapDatas(Integer planId, String lng, String lat) {
        List<Plansites> plansitesList = this.plansiteService.findByPlanidOrderBySitesnAsc((Plans)this.planService.find(planId));
        if (plansitesList.isEmpty()) {
            return;
        }
        for (Plansites site : plansitesList) {
            Integer siteid = site.getSiteid().getSiteid();
            Sites sites = (Sites)this.siteService.find(siteid);
            if (sites.getGlng().compareTo(BigDecimal.ZERO) != 0) {
                continue;
            }
            sites.setSiteid(siteid);
            String[] location = EnormitySiteCommandService.getLocation(Double.parseDouble(lng), Double.parseDouble(lat)).split(":");
            BigDecimal gLng = new BigDecimal(location[0]).setScale(6, RoundingMode.HALF_UP);
            BigDecimal gLat = new BigDecimal(location[1]).setScale(6, RoundingMode.HALF_UP);
            sites.setGlng(gLng);
            sites.setGlat(gLat);
            PointData pd = new PointData(gLng.doubleValue(), gLat.doubleValue());
            PointData rawData = Ut.GCJ02ToWGS84(pd);
            sites.setLongitude(BigDecimal.valueOf(rawData.getX()).setScale(6, RoundingMode.HALF_UP));
            sites.setLatitude(BigDecimal.valueOf(rawData.getY()).setScale(6, RoundingMode.HALF_UP));
            PointData bdData = Ut.Gcj02ToBD09(pd);
            sites.setBlng(BigDecimal.valueOf(bdData.getX()).setScale(6, RoundingMode.HALF_UP));
            sites.setBlat(BigDecimal.valueOf(bdData.getY()).setScale(6, RoundingMode.HALF_UP));
            sites.setErrorspan(Integer.valueOf(20));
            this.siteService.save(sites);
            this.genMapSite(siteid, sites.getDeptid().getCompanyid().getCompanyid(), sites.getGlng(), sites.getGlat());
            this.mobiledatasRepository.refreshPlanOperationTime(site.getPlanid().getPlanid());
        }
    }

    public void deleteRandomMapDatas(Integer planId, Companys companys) {
        List<Plansites> plansitesList = this.plansiteService.findByPlanidOrderBySitesnAsc((Plans)this.planService.find(planId));
        if (plansitesList.isEmpty()) {
            return;
        }
        for (Plansites site : plansitesList) {
            Integer siteid = site.getSiteid().getSiteid();
            Sites sites = (Sites)this.siteService.find(siteid);
            if (Objects.equals(sites.getGlng(), BigDecimal.ZERO)) {
                continue;
            }
            sites.setSiteid(siteid);
            sites.setLongitude(BigDecimal.ZERO);
            sites.setLatitude(BigDecimal.ZERO);
            sites.setBlng(BigDecimal.ZERO);
            sites.setBlat(BigDecimal.ZERO);
            sites.setGlng(BigDecimal.ZERO);
            sites.setGlat(BigDecimal.ZERO);
            sites.setErrorspan(Integer.valueOf(0));
            this.siteService.save(sites);
            List<Mappatroldatas> mappatroldatas = this.mappatroldatasService.findBySiteid(sites.getSiteid());
            if (!mappatroldatas.isEmpty()) {
                this.mappatroldatasService.deleteInBanch(mappatroldatas);
            }
            this.mobiledatasRepository.refreshPlanOperationTime(site.getPlanid().getPlanid());
        }
        if (companys != null) {
            try {
                Logs auditLog = Ut.SaveLog(companys, Ut.GetPropertyValue("Menu.Site"), Ut.GetPropertyValue("Site.DelAll"), (Integer)4, "");
                this.logService.save(auditLog);
            }
            catch (Exception e) {
                log.error("[Enormity] deleteRandomMapDatas audit logging failed: {}", e.getMessage(), e);
            }
        } else {
            log.warn("[Enormity] deleteRandomMapDatas completed without company context");
        }
    }

    private void genMapSite(Integer siteid, Integer companyID, BigDecimal longitude, BigDecimal latitude) {
        StoredProcedureQuery storedProcedure = this.em.createStoredProcedureQuery("Pr_GenerateMapdatas");
        storedProcedure.registerStoredProcedureParameter("aSiteID", Integer.class, ParameterMode.IN);
        storedProcedure.registerStoredProcedureParameter("aCompanyID", Integer.class, ParameterMode.IN);
        storedProcedure.registerStoredProcedureParameter("aLongitude", BigDecimal.class, ParameterMode.IN);
        storedProcedure.registerStoredProcedureParameter("aLatitude", BigDecimal.class, ParameterMode.IN);
        storedProcedure.setParameter("aSiteID", (Object)siteid);
        storedProcedure.setParameter("aCompanyID", (Object)companyID);
        storedProcedure.setParameter("aLongitude", (Object)longitude);
        storedProcedure.setParameter("aLatitude", (Object)latitude);
        storedProcedure.execute();
    }

    private void saveSiteCoordinateLog(Companys companys, String action, String siteName, BigDecimal lng, BigDecimal lat, int level) {
        try {
            if (companys != null) {
                this.logService.save(Ut.SaveLog(companys, Ut.GetPropertyValue("Menu.RealMonitor"), action + " -- " + siteName + "; " + Ut.GetPropertyValue("Site.Longitude") + " -- " + lng + "; " + Ut.GetPropertyValue("Site.Latitude") + " -- " + lat, Integer.valueOf(level), ""));
            }
        }
        catch (Exception e) {
            log.error("[Enormity] saveSiteCoordinateLog failed: {}", e.getMessage(), e);
        }
    }

    private String[] toStringArray(List<Integer> values) {
        String[] result = new String[values.size()];
        for (int i = 0; i < values.size(); ++i) {
            result[i] = String.valueOf(values.get(i));
        }
        return result;
    }

    private Integer[] toIntegerArray(List<Integer> values) {
        return values.toArray(new Integer[0]);
    }

    private Integer getMaxSN(List<Depts> deptsList) {
        List<Sites> list = this.siteService.findByDeptidOrderBySitesnDesc(deptsList.get(0));
        if (list.size() > 0) {
            return list.get(0).getSitesn() + 1;
        }
        return 1;
    }

    private static String getLocation(double x0, double y0) {
        Random random = new Random();
        double radiusInDegrees = 0.008108108304440975;
        double u = random.nextDouble();
        double v = random.nextDouble();
        double w = radiusInDegrees * Math.sqrt(u);
        double t = Math.PI * 2 * v;
        double x = w * Math.cos(t);
        double y = w * Math.sin(t);
        double foundLongitude = x + x0;
        double foundLatitude = y + y0;
        return foundLongitude + ":" + foundLatitude;
    }
}
