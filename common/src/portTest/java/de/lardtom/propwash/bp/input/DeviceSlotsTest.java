package de.lardtom.propwash.bp.input;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeviceSlotsTest {
    private static final String RADIO = "0300000009120000544f000000000000";
    private static final String PAD = "030000004c050000e60c000000010000";

    @Test
    void sameDeviceKeepsItsId() {
        DeviceSlots slots = new DeviceSlots(16);
        int id = slots.id(0, RADIO, "TX16S");
        assertTrue(id > 0);
        assertEquals(id, slots.id(0, RADIO, "TX16S"));
        assertEquals(0, slots.slot(id));
    }

    @Test
    void replugGetsNewId() {
        DeviceSlots slots = new DeviceSlots(16);
        int first = slots.id(0, RADIO, "TX16S");
        slots.absent(0);
        assertEquals(-1, slots.slot(first));
        int second = slots.id(0, RADIO, "TX16S");
        assertNotEquals(first, second);
        assertEquals(0, slots.slot(second));
    }

    @Test
    void otherDeviceInSameSlotGetsNewId() {
        DeviceSlots slots = new DeviceSlots(16);
        int radio = slots.id(0, RADIO, "TX16S");
        int pad = slots.id(0, PAD, "DualSense");
        assertNotEquals(radio, pad);
        assertEquals(-1, slots.slot(radio));
        assertEquals(0, slots.slot(pad));
    }

    @Test
    void idsAreUniqueAcrossSlots() {
        DeviceSlots slots = new DeviceSlots(16);
        int a = slots.id(0, RADIO, "TX16S");
        int b = slots.id(1, RADIO, "TX16S");
        assertNotEquals(a, b);
        assertEquals(1, slots.slot(b));
        assertEquals(-1, slots.slot(0));
        assertEquals(-1, slots.slot(-5));
        slots.clear();
        assertEquals(-1, slots.slot(a));
    }
}
