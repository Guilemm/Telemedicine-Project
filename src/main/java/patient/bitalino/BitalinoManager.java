package patient.bitalino;
import ceu.biolab.BITalino;
import ceu.biolab.BITalinoException;
import ceu.biolab.Frame;

import java.util.Vector;


//For doing the part of measuring physiological signals with the bitalino
public class BitalinoManager {
    private BITalino bitalino;

    public Vector<String> findDevices() throws BITalinoException, InterruptedException  {

        bitalino = new BITalino();

        Vector<String> ports = bitalino.findDevices();

        System.out.println("Discovered BITalino ports: " + ports);

        return ports;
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
