package patient.bitalino;

import org.junit.jupiter.api.Test;

import java.util.Vector;

public class BitalinoManagerTest {

    @Test
    public void testFindDevices() throws Throwable {

        BitalinoManager manager = new BitalinoManager();

        Vector<String> ports = manager.findDevices();

        System.out.println("BITalino devices found: " + ports);
    }
}