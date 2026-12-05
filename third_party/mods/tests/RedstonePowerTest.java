import org.valkyrienskies.clockwork.content.physicalities.gyro.RedstonePower;

/** Standalone Java-base-only regression for the AWT replacement, not a Minecraft/physics test. */
public final class RedstonePowerTest {
    public static void main(String[] args) {
        int checked = 0;
        for (int north = 0; north <= 15; north++) {
            for (int south = 0; south <= 15; south++) {
                for (int west = 0; west <= 15; west++) {
                    for (int east = 0; east <= 15; east++) {
                        RedstonePower power = new RedstonePower(north - south, west - east);
                        if (power.x != north - south || power.y != west - east) {
                            throw new AssertionError("Signal axes changed");
                        }
                        double pitch = (power.x / 15.0) * Math.PI / 2;
                        double roll = (power.y / 15.0) * Math.PI / 2;
                        if (pitch != ((north - south) / 15.0) * Math.PI / 2
                                || roll != ((west - east) / 15.0) * Math.PI / 2) {
                            throw new AssertionError("Gyro angle mapping changed");
                        }
                        checked++;
                    }
                }
            }
        }
        if (checked != 65536) throw new AssertionError("Incomplete test");
        RedstonePower power = new RedstonePower(Integer.MIN_VALUE, Integer.MAX_VALUE);
        if (power.x != Integer.MIN_VALUE || power.y != Integer.MAX_VALUE) {
            throw new AssertionError("Integer coordinates must not be truncated");
        }
        System.out.println("PASS: 65536 signal combinations and integer bounds; java.base only. Not a ship-physics test.");
    }
}
