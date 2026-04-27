package com.tour.util;

import com.tour.bean.Menu;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Enormity-owned backend menu customization layer.
 *
 * This changes visible menu labels returned by the Java backend while preserving
 * OEM route paths, permission module codes, and access-control behavior.
 */
public final class EnormityMenuCustomizer {
    private static final Map<String, String> LABELS = new HashMap<String, String>();
    private static final Map<String, Integer> ORDER = new HashMap<String, Integer>();

    static {
        put("Patrol Setup", "Nexus Configuration");
        put("Persediaan Rondaan", "Nexus Configuration");
        put("\u5de1\u68c0\u8bbe\u7f6e", "Nexus Configuration");
        put("Setup", "Nexus Configuration");
        put("Operations Setup", "Nexus Configuration");
        put("Basic Operation", "Field Operations");
        put("Basic Operations", "Field Operations");
        put("Operasi Asas", "Field Operations");
        put("\u57fa\u7840\u64cd\u4f5c", "Field Operations");
        put("Basic Data", "Field Operations");
        put("Basic", "Field Operations");
        put("Operations Records", "Field Operations");
        put("Data Maintenance", "System Registry");
        put("Penyelenggaraan Data", "System Registry");
        put("\u6570\u636e\u7ef4\u62a4", "System Registry");
        put("Platform Data", "System Registry");
        put("Data", "System Registry");
        put("Patrol History", "Clocking Report (PKK 4)");
        put("History Data", "Clocking Report (PKK 4)");
        put("History", "Clocking Report (PKK 4)");
        put("Data Sejarah", "Clocking Report (PKK 4)");
        put("\u5386\u53f2\u6570\u636e", "Clocking Report (PKK 4)");
        put("Real Time Map", "Live Device Map");
        put("Real-Time Map", "Live Device Map");
        put("Monitoring", "Live Operations");
        put("Monitor", "Live Operations");
        put("Dashboard", "Nexus Command Center");
        put("Company", "Tenant Management");
        put("Company Setup", "Tenant Management");
        put("Dept", "Zone Management");
        put("Department", "Zone Management");
        put("Guard", "Guard Roster");
        put("Guard Setup", "Guard Roster");
        put("Device", "Device Fleet");
        put("Reader", "Device Fleet");
        put("Site", "Patrol Sites");
        put("Plan", "Patrol Route Plans");
        put("Detail", "Patrol Site Detail");
        put("Detail Data", "Patrol Site Detail");
        put("Book", "Contact Directory");
        put("Books", "Contact Directory");
        put("Receipt", "Receipt Control");
        put("Attendance", "Guard Attendance (PKK 2/3)");
        put("Guard Attendance", "Guard Attendance (PKK 2/3)");
        put("Attendance data", "Guard Attendance (PKK 2/3)");
        put("Data kehadiran", "Guard Attendance (PKK 2/3)");
        put("\u8003\u52e4\u6570\u636e", "Guard Attendance (PKK 2/3)");
        put("Report", "KPM Reports");
        put("Alarm", "Incident Alerts");
        put("Log", "Audit Trail");
        put("User", "Operator Accounts");
        put("Role", "Access Roles");
        put("System", "Platform Admin");

        order("Nexus Command", 10);
        order("Nexus Command Center", 20);
        order("Executive Intelligence", 30);
        order("Live Operations", 40);
        order("Live Device Map", 50);
        order("Field Operations", 60);
        order("Clocking Report (PKK 4)", 70);
        order("Patrol Site Detail", 80);
        order("Incident Alerts", 90);
        order("Guard Attendance (PKK 2/3)", 100);
        order("KPM Reports", 110);
        order("Nexus Configuration", 120);
        order("Tenant Management", 130);
        order("Zone Management", 140);
        order("Guard Roster", 150);
        order("Device Fleet", 160);
        order("Patrol Sites", 170);
        order("Patrol Route Plans", 180);
        order("System Registry", 190);
        order("Operator Accounts", 200);
        order("Access Roles", 210);
        order("Platform Admin", 220);
    }

    private EnormityMenuCustomizer() {
    }

    public static List<Menu> apply(List<Menu> menus) {
        if (menus == null || menus.isEmpty()) {
            return menus;
        }
        for (Menu menu : menus) {
            customize(menu);
        }
        Collections.sort(menus, new Comparator<Menu>() {
            public int compare(Menu left, Menu right) {
                return menuOrder(left) - menuOrder(right);
            }
        });
        return menus;
    }

    private static void customize(Menu menu) {
        if (menu == null) {
            return;
        }
        menu.setTitle(label(menu.getTitle()));
        menu.setName(label(menu.getName()));
        apply(menu.getRoutes());
    }

    public static String label(String source) {
        if (source == null) {
            return null;
        }
        String label = LABELS.get(source.trim());
        return label == null ? source : label;
    }

    private static void put(String from, String to) {
        LABELS.put(from, to);
    }

    private static void order(String label, int value) {
        ORDER.put(label, value);
    }

    private static int menuOrder(Menu menu) {
        if (menu == null) {
            return 9999;
        }
        Integer titleOrder = ORDER.get(menu.getTitle());
        if (titleOrder != null) {
            return titleOrder.intValue();
        }
        Integer nameOrder = ORDER.get(menu.getName());
        if (nameOrder != null) {
            return nameOrder.intValue();
        }
        return 5000;
    }
}
