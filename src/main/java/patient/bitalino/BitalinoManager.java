package patient.bitalino;
import ceu.biolab.BITalino;
import ceu.biolab.BITalinoException;
import ceu.biolab.Frame;

import java.util.Vector;


//For doing the part of measuring physiological signals with the bitalino
public class BitalinoManager {
    private final BITalino bitalino;

    public BitalinoManager() {
        bitalino = new BITalino();
    }

    public Vector<String> findDevices() throws BITalinoException, InterruptedException  {

        Vector<String> ports = bitalino.findDevices();

        System.out.println("Discovered BITalino ports: " + ports);

        return ports;
    }

    public void startStreaming(String port, int samplingRate) throws Throwable {

        if (port == null) {
            Vector<String> devices = findDevices();

            if (devices.isEmpty()) {
                throw new Exception("No BITalino devices found");
            }

            port = devices.firstElement();
        }

        connect(port, samplingRate);
        startAcquisition(new int[]{0, 1});
    }

    // NO QUITAR ESTE METODO AUNQUE SALGA EN GRIS Overloaded method for automatic port detection, NO QUITAR AUNQUE SALGA EN GRIS de que no se usa, esto sirve para que pueda funcionar en MAC tambien sin poner nada
    public void startStreaming(int samplingRate) throws Throwable {
        startStreaming(null, samplingRate);
    }

    public double[][] streamSignals(int blockSize) throws Throwable {

        // Read one block from BITalino
        Frame[] frames = readSamples(blockSize);

        // Separate ECG and EMG
        double[] ecg = getChannelData(frames, 0); //Suponiendo que ECG por A1 y EMG por A2
        double[] emg = getChannelData(frames, 1);

        return new double[][]{ecg, emg};
    }

    public void stopStreaming() throws BITalinoException {
        try {
            stopAcquisition();
        } finally {
            close();
        }
    }


    public void connect(String port, int samplingRate) throws BITalinoException {

        bitalino.open(port, samplingRate);

        System.out.println("BITalino connected on port: " + port);
    }

    public void startAcquisition(int[] channels) throws Throwable {

        bitalino.start(channels);

        System.out.println("BITalino acquisition started");
    }

    public Frame[] readSamples(int blockSize) throws Throwable {

        Frame[] frames = bitalino.read(blockSize);

        return frames;
    }

    public double[] getChannelData(Frame[] frames, int channelPosition) {

        double[] data = new double[frames.length];

        for (int i = 0; i < frames.length; i++) {
            data[i] = frames[i].analog[channelPosition];
        }

        return data;
    }
    public void stopAcquisition() throws BITalinoException {

        bitalino.stop();

        System.out.println("BITalino acquisition stopped");
    }

    public void close() throws BITalinoException {

        if (bitalino != null) {
            bitalino.close();
        }

        System.out.println("BITalino connection closed");
    }
}
