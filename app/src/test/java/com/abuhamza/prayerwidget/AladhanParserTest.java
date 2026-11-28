package com.abuhamza.prayerwidget;

import static org.junit.Assert.*;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

public class AladhanParserTest {

    private static String day(String date, String fajr) {
        return ("{'timings':{'Fajr':'" + fajr + " (EET)','Sunrise':'06:20 (EET)','Dhuhr':'11:44 (EET)',"
                + "'Asr':'14:42 (EET)','Maghrib':'17:08 (EET)','Isha':'18:30 (EET)'},"
                + "'date':{'hijri':{'day':'16','month':{'en':'Jumada al-Akhirah'},'year':'1448'},"
                + "'gregorian':{'date':'" + date + "','day':'27','weekday':{'en':'Friday'},"
                + "'month':{'en':'November'}}}}").replace('\'', '"');
    }

    private static final String CALENDAR =
            "{\"data\":[" + day("27-11-2026", "04:51") + "," + day("28-11-2026", "04:52") + "]}";

    @Test
    public void splitCalendar_keysByDate() {
        Map<String, String> split = AladhanParser.splitCalendar(CALENDAR);
        assertEquals(2, split.size());
        assertTrue(split.containsKey("27-11-2026"));
        assertTrue(split.containsKey("28-11-2026"));
    }

    @Test
    public void splitEntry_parsesLikeSingleDayResponse() {
        String entry = AladhanParser.splitCalendar(CALENDAR).get("28-11-2026");
        HashMap<String, String> t = AladhanParser.parseDayResponse(entry);
        assertNotNull(t);
        assertEquals("04:52", t.get("Fajr"));
        assertEquals("06:20", t.get("Shurouk"));
        assertEquals("Friday, 27 November", t.get("GregorianDate"));
        assertEquals("16 Jumada al-Akhirah 1448 AH", t.get("HijriDate"));
    }

    @Test
    public void badJson_returnsNull() {
        assertNull(AladhanParser.parseDayResponse("not json"));
    }
}