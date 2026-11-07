package patient.bitalino;

import ceu.biolab.Frame;
import java.util.Vector;

public class BitalinoConnectionMain {

    public static void main(String[] args) {
        String macAddress="XX:XX:XX:XX:XX:XX"; //Pon aquí la MAC de la pegatina del BITalino
        int samplingRate=100; //Valores disponibles en OpenSignals: 10, 100 o 1000 Hz
        int[] channels={0,1,2,3,4,5}; //No de las diapositivas: se leen los 6 canales analógicos para ver en cuál está cada sensor
        int blockSize=100;

        BitalinoManager manager=new BitalinoManager();

        try {
            Vector<String> devices=manager.findDevices();
            System.out.println("Devices found: "+devices);

            manager.connect(macAddress,samplingRate);
            manager.startAcquisition(channels);

            Frame[] frames=manager.readSamples(blockSize);
            System.out.println("Samples read: "+frames.length);

            for (int channel=0;channel<channels.length;channel++) {
                double[] data=manager.getChannelData(frames,channel);
                StringBuilder line=new StringBuilder("A"+(channel+1)+":");
                for (int i=0;i<5&&i<data.length;i++) {
                    line.append(" ").append(data[i]);
                }
                System.out.println(line);
            }

            manager.stopAcquisition();

        } catch (Throwable ex) {
            System.err.println("BITalino test failed: "+ex);
            ex.printStackTrace();
        } finally {
            try {
                manager.close();
            } catch (Throwable ex) {
                System.err.println("Close error: "+ex.getMessage());
            }
        }
    }
}