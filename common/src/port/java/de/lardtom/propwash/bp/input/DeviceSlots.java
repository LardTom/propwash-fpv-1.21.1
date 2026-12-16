package de.lardtom.propwash.bp.input;

import java.util.Arrays;

public final class DeviceSlots {
    private final int[] ids;
    private final String[] keys;
    private int next = 1;

    public DeviceSlots(int count) {
        this.ids = new int[count];
        this.keys = new String[count];
    }

    public int size() {
        return this.ids.length;
    }

    public int id(int slot, String guid, String name) {
        String key = guid + '\n' + name;
        if (!key.equals(this.keys[slot])) {
            this.keys[slot] = key;
            this.ids[slot] = this.next++;
        }
        return this.ids[slot];
    }

    public void absent(int slot) {
        this.keys[slot] = null;
        this.ids[slot] = 0;
    }

    public int slot(int id) {
        if (id <= 0) {
            return -1;
        }
        for (int i = 0; i < this.ids.length; i++) {
            if (this.ids[i] == id) {
                return i;
            }
        }
        return -1;
    }

    public void clear() {
        Arrays.fill(this.ids, 0);
        Arrays.fill(this.keys, null);
    }
}
