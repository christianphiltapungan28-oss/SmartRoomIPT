package com.example.smartroomv2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import com.google.firebase.database.ServerValue;
import java.util.Map;
import org.junit.Test;

public class RoomSessionTest {
    @Test public void headcountAcceptsZeroAndEnforcesCapacity() {
        assertEquals(0, RoomSession.parseHeadcount("0", 42));
        assertEquals(42, RoomSession.parseHeadcount("42", 42));
        assertEquals(55, RoomSession.parseHeadcount("55", null));
        assertThrows(NumberFormatException.class, () -> RoomSession.parseHeadcount("-1", 42));
        assertThrows(NumberFormatException.class, () -> RoomSession.parseHeadcount("43", 42));
        assertThrows(NumberFormatException.class, () -> RoomSession.parseHeadcount("3.5", 42));
    }

    @Test public void occupiedAndVacantUseOneTimestampedSession() {
        Map<String, Object> occupied = RoomSession.update(true, 28, "  Prof. Test  ", " ADV 101 ", 540, 630);
        assertEquals("occupied", occupied.get("status"));
        assertEquals(28, occupied.get("headcount"));
        assertEquals("Prof. Test", occupied.get("professor"));
        assertEquals("ADV 101", occupied.get("subject"));
        assertEquals(540, occupied.get("startMinute"));
        assertEquals(630, occupied.get("endMinute"));
        assertEquals(ServerValue.TIMESTAMP, occupied.get("updatedAt"));

        Map<String, Object> vacant = RoomSession.update(false, 28, "Prof. Test", "ADV 101", 540, 630);
        assertEquals("vacant", vacant.get("status"));
        assertEquals(0, vacant.get("headcount"));
        assertEquals("", vacant.get("professor"));
        assertFalse(vacant.containsKey("subject"));
        assertFalse(vacant.containsKey("startMinute"));
        assertFalse(vacant.containsKey("endMinute"));
        assertEquals(ServerValue.TIMESTAMP, vacant.get("updatedAt"));
    }

    @Test public void occupiedSessionRequiresSubjectAndSameDayTimeRange() {
        assertTrue(RoomSession.validTimeRange(0, 1439));
        assertFalse(RoomSession.validTimeRange(540, 540));
        assertFalse(RoomSession.validTimeRange(630, 540));
        assertFalse(RoomSession.validTimeRange(-1, 540));
        assertFalse(RoomSession.validTimeRange(540, 1440));
        assertThrows(IllegalArgumentException.class, () -> RoomSession.update(true, 1, "", "  ", 540, 630));
        assertThrows(IllegalArgumentException.class, () -> RoomSession.update(true, 1, "", "ADV 101", 540, -1));
    }

    @Test public void absentSessionDefaultsToVacant() {
        RoomSession session = RoomSession.vacant();
        assertFalse(session.isOccupied());
        assertTrue(session.isVacant());
        assertNull(session.headcount);
        assertNull(session.updatedAt);
    }
}
