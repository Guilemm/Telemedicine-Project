package patient.bitalino;

import ceu.biolab.Frame;
import java.util.Vector;
/**
 * Test program to check the connection with the BITalino device. It connects to the device,
 * reads a block of samples from the 6 analog channels and prints the minimum, maximum and
 * average of each channel, to see which channel each sensor is connected to.
 */
public class BitalinoConnectionMain {
    /**
     * Connects to the BITalino device, reads a block of samples and prints the minimum, maximum
     * and average value of each analog channel. The connection is always closed at the end.
     * Steps followed by the method:
     * 1. Sets the port, the sampling rate, the channels and the number of samples.
     * 2. Searches the available devices and connects to the given port.
     * 3. Starts the acquisition and reads the samples.
     * 4. Calculates and prints the minimum, maximum and average of each channel.
     * 5. Stops the acquisition and closes the connection.
     *
     * @param args command line arguments (not used)
     */
    public static void main(String[] args) {
        String macAddress="COM4"; //Pon aquí el puerto COM del BITalino en Windows (p. ej. COM3, ver Bluetooth > Más opciones > Puertos COM) o la ruta del puerto en Mac, en mac lo llama macaddress, pero en mi caso es el port en realidad
        int samplingRate=100; //Valores disponibles en OpenSignals: 10, 100 o 1000 Hz
        int[] channels={0,1,2,3,4,5}; //No de las diapositivas: se leen los 6 canales analógicos para ver en cuál está cada sensor
        int blockSize=500;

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
                double min=data[0];
                double max=data[0];
                double sum=0;
                for (double value:data) {
                    min=Math.min(min,value);
                    max=Math.max(max,value);
                    sum+=value;
                }
                System.out.println("A"+(channel+1)+" min="+min+" max="+max+" avg="+sum/data.length);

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