package patient.bitalino;
import ceu.biolab.BITalino;
import ceu.biolab.BITalinoException;
import ceu.biolab.Frame;

import java.util.Vector;


//For doing the part of measuring physiological signals with the bitalino
public class BitalinoManager {
    private final BITalino bitalino;
    /**
     * Creates a manager for the BITalino device. It creates the BITalino object that is used
     * to communicate with the device.
     */
    public BitalinoManager() {
        bitalino = new BITalino();
    }
    /**
     * Searches the serial ports that look like a BITalino device, prints them and returns them.
     *
     * @return vector with the names of the ports where a BITalino device has been found
     * @throws BITalinoException    if there is an error with the BITalino device
     * @throws InterruptedException if the search is interrupted
     */
    public Vector<String> findDevices() throws BITalinoException, InterruptedException  {

        Vector<String> ports = bitalino.findDevices();

        System.out.println("Discovered BITalino ports: " + ports);

        return ports;
    }
    /**
     * Connects to the BITalino device and starts the acquisition of the channels 0 and 1.
     * If no port is given, it searches the available devices and uses the first one found.
     *
     * Steps followed by the method:
     * 1. If the port is null, searches the available devices.
     * 2. If no device is found, throws an exception.
     * 3. Connects to the port with the given sampling rate.
     * 4. Starts the acquisition of the channels 0 and 1.
     *
     * @param port         port of the BITalino device, or null to use the first device found
     * @param samplingRate sampling rate in Hz (1, 10, 100 or 1000)
     * @throws Throwable if no device is found, the connection fails or the acquisition cannot be started
     */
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

    /**
     * Starts the streaming with automatic detection of the port. It calls
     * {@link #startStreaming(String, int)} with a null port, so the first BITalino device
     * found is used.
     *
     * @param samplingRate sampling rate in Hz (1, 10, 100 or 1000)
     * @throws Throwable if no device is found, the connection fails or the acquisition cannot be started
     */
    // NO QUITAR ESTE METODO AUNQUE SALGA EN GRIS Overloaded method for
    // automatic port detection, NO QUITAR AUNQUE SALGA EN GRIS de que no se usa,
    // esto sirve para que pueda funcionar en MAC tambien sin poner nada

    public void startStreaming(int samplingRate) throws Throwable {
        startStreaming(null, samplingRate);
    }
    /**
     * Reads a block of samples from the BITalino device and separates the ECG and the EMG signals.
     * It is assumed that the ECG is connected to the channel A1 (0) and the EMG to the channel A2 (1).
     *
     * Steps followed by the method:
     * 1. Reads a block of samples from the device.
     * 2. Extracts the values of the channel 0 (ECG).
     * 3. Extracts the values of the channel 1 (EMG).
     * 4. Returns both signals.
     *
     * @param blockSize number of samples to read
     * @return array with two signals: the first row is the ECG and the second row is the EMG
     * @throws Throwable if the samples cannot be read from the device
     */
    public double[][] streamSignals(int blockSize) throws Throwable {

        // Read one block from BITalino
        Frame[] frames = readSamples(blockSize);

        // Separate ECG and EMG
        double[] ecg = getChannelData(frames, 0); //Suponiendo que ECG por A1 y EMG por A2
        double[] emg = getChannelData(frames, 1);

        return new double[][]{ecg, emg};
    }
    /**
     * Stops the streaming from the BITalino device. It stops the acquisition and closes the
     * connection. The connection is always closed, even if stopping the acquisition fails.
     *
     * @throws BITalinoException if there is an error with the BITalino device
     */
    public void stopStreaming() throws BITalinoException {
        try {
            stopAcquisition();
        } finally {
            close();
        }
    }
    /**
     * Opens the connection with the BITalino device on the given port and sets the sampling rate.
     * When the connection is established, it prints the port on the console.
     *
     * @param port  port of the BITalino device (for example COM4)
     * @param samplingRate sampling rate in Hz (1, 10, 100 or 1000)
     * @throws BITalinoException if the connection cannot be opened or the sampling rate is not valid
     */

    public void connect(String port, int samplingRate) throws BITalinoException {

        bitalino.open(port, samplingRate);

        System.out.println("BITalino connected on port: " + port);
    }
    /**
     * Starts the acquisition of the BITalino device on the given analog channels. When the
     * acquisition starts, it prints a message on the console.
     *
     * @param channels analog channels to acquire, from 0 to 5 (for example {0, 1})
     * @throws Throwable if the channels are not valid or the acquisition cannot be started
     */
    public void startAcquisition(int[] channels) throws Throwable {

        bitalino.start(channels);

        System.out.println("BITalino acquisition started");
    }
    /**
     * Reads a block of samples from the BITalino device. The acquisition must have been
     * started before.
     *
     * @param blockSize number of samples to read
     * @return array with the {@link Frame} read, one for each sample
     * @throws Throwable if the samples cannot be read from the device
     */
    public Frame[] readSamples(int blockSize) throws Throwable {

        Frame[] frames = bitalino.read(blockSize);

        return frames;
    }
    /**
     * Extracts the values of one analog channel from the given frames.
     *
     * @param frames          samples read from the BITalino device
     * @param channelPosition position of the analog channel to extract (0 to 5)
     * @return array with the value of the channel in each frame
     */
    public double[] getChannelData(Frame[] frames, int channelPosition) {

        double[] data = new double[frames.length];

        for (int i = 0; i < frames.length; i++) {
            data[i] = frames[i].analog[channelPosition];
        }

        return data;
    }
    /**
     * Stops the acquisition of the BITalino device. When the acquisition stops, it prints a
     * message on the console. It does not close the connection.
     *
     * @throws BITalinoException if the stop command cannot be sent to the device
     */
    public void stopAcquisition() throws BITalinoException {

        bitalino.stop();

        System.out.println("BITalino acquisition stopped");
    }
    /**
     * Closes the connection with the BITalino device, if it exists, and prints a message
     * on the console.
     *
     * @throws BITalinoException if the connection cannot be closed
     */
    public void close() throws BITalinoException {

        if (bitalino != null) {
            bitalino.close();
        }

        System.out.println("BITalino connection closed");
    }
}
