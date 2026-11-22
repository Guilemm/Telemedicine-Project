package ceu.biolab;

import com.fazecast.jSerialComm.SerialPort;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Vector;
import java.util.regex.Pattern;

/// The %BITalino device class (serial-port version; no BlueCove required).
public class BITalino {

    /// Array with the list of analog inputs to be acquired from the device (auxiliary variable)
    private int[] analogChannels;

    /// Number of bytes expected for a frame sent by the device (auxiliary variable)
    private int number_bytes;

    /// Serial port handle (replaces StreamConnection)
    private SerialPort serialPort;

    /// Data streams (replace DataInputStream/DataOutputStream)
    private InputStream iStream;
    private OutputStream oStream;

    private static final Pattern BITALINO_TTY = Pattern.compile("^(\\/dev\\/)?(tty|cu)\\.BITalino.*");

    public BITalino() {
        number_bytes = 0;
        analogChannels = null;
        serialPort = null;
        iStream = null;
        oStream = null;
    }

    /**
     * Searches available serial ports and returns those that look like BITalino.
     * NOTE: Return type Vector<String> with POSIX port paths.
     *
     * @return a vector of names of the tty serial connections like bitalino
     */
    public Vector<String> findDevices() throws InterruptedException {
        Vector<String> ports = new Vector<>();
        for (SerialPort p : SerialPort.getCommPorts()) {
            String sys = p.getSystemPortName();       // e.g., /dev/cu.BITalino-XX-XX-DevB or tty.BITalino-XX-XX
            String desc = p.getDescriptivePortName(); // may include "BITalino"
            boolean looksLikeBitalino =
                    (sys != null && BITALINO_TTY.matcher(sys).matches()) &&
                            (desc != null && desc.toLowerCase().contains("bitalino"));
            if (looksLikeBitalino) {
                ports.add(sys);
            }
        }
        return ports;
    }

    /**
     * Default sampling rate to 100 to open the connection to Bitalino
     * @param arg
     * @throws Throwable
     */
    public void open(String arg) throws Throwable {
        open(arg, 100);
    }

    /**
     * Opens a serial connection to BITalino at the requested sampling rate.
     * On macOS, pass the serial device path (e.g., /dev/cu.BITalino-XX-XX-DevB).
     * For backward compatibility, if a MAC string is provided, we pick the first discovered BITalino port.
     * If no devide is found in arg, it tries to discover the devices and use the first one listed as bitalino
     * in serial communications.
     *
     * @throws BITalinoException if arg is null and it does not find any device.
     */
    public void open(String arg, int samplingRate) throws BITalinoException {
        // Decide whether arg is a path or a legacy MAC-like string
        String portPath;
        if (arg!=null&&(arg.contains("/")||arg.toUpperCase().startsWith("COM"))) { //No de las diapositivas: acepta puertos COM de Windows
            portPath = arg;
        } else {
            // legacy MAC flow: we cannot map MAC->port on macOS; choose the first matching port
            Vector<String> candidates;
            try {
                candidates = this.findDevices();
            } catch (InterruptedException e) {
                throw new BITalinoException(BITalinoErrorTypes.BT_DEVICE_NOT_CONNECTED);
            }
            if (candidates.isEmpty()) {
                throw new BITalinoException(BITalinoErrorTypes.BT_DEVICE_NOT_CONNECTED);
            }
            portPath = candidates.firstElement();
        }

        try {
            serialPort = SerialPort.getCommPort(portPath);
            serialPort.setComPortParameters(115200, 8, SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY);
            serialPort.setComPortTimeouts(SerialPort.TIMEOUT_READ_BLOCKING, 2000, 0);

            if (!serialPort.openPort()) {
                throw new IOException("Failed to open port: " + portPath);
            }
            iStream = serialPort.getInputStream();
            oStream = serialPort.getOutputStream();

            // Allow device to settle, similar to your original 2s pause
            try {
                Thread.sleep(2000);
            } catch (InterruptedException ignored) {
            }

        } catch (Exception e) {
            try {
                close();
            } catch (Exception ignored) {
            }
            throw new BITalinoException(BITalinoErrorTypes.BT_DEVICE_NOT_CONNECTED);
        }

        // Configure sampling rate (same mapping as original)
        try {
            int variableToSend;
            switch (samplingRate) {
                case 1000:
                    variableToSend = 0x3;
                    break;
                case 100:
                    variableToSend = 0x2;
                    break;
                case 10:
                    variableToSend = 0x1;
                    break;
                case 1:
                    variableToSend = 0x0;
                    break;
                default:
                    close();
                    throw new BITalinoException(BITalinoErrorTypes.SAMPLING_RATE_NOT_DEFINED);
            }
            variableToSend = (variableToSend << 6) | 0x03;
            this.write(variableToSend);
        } catch (BITalinoException e) {
            throw e;
        } catch (Exception e) {
            throw new BITalinoException(BITalinoErrorTypes.SAMPLING_RATE_NOT_DEFINED);
        }
    }

    /**
     * @param anChannels channels to capture from 0 to 5 since bitalino only has 6 analogic inputs
     * @throws Throwable
     */
    public void start(int[] anChannels) throws Throwable {
        analogChannels = anChannels;
        if (analogChannels.length > 6 | analogChannels.length == 0) {
            throw new BITalinoException(BITalinoErrorTypes.ANALOG_CHANNELS_NOT_VALID);
        } else {
            int bit = 1;
            for (int i : anChannels) {
                if (i < 0 | i > 5) {
                    throw new BITalinoException(BITalinoErrorTypes.ANALOG_CHANNELS_NOT_VALID);
                } else {
                    bit = bit | 1 << (2 + i);
                }
            }
            int nChannels = analogChannels.length;
            if (nChannels <= 4) {
                number_bytes = (int) Math.ceil(((float) 12 + (float) 10 * nChannels) / 8);
            } else {
                number_bytes = (int) Math.ceil(((float) 52 + (float) 6 * (nChannels - 4)) / 8);
            }
            try {
                this.write(bit);
            } catch (Exception e) {
                throw new BITalinoException(BITalinoErrorTypes.BT_DEVICE_NOT_CONNECTED);
            }
        }
    }

    /**
     * @throws BITalinoException
     * Write a 0 to send the command to stop the connection
     */
    public void stop() throws BITalinoException {
        try {
            this.write(0);
        } catch (Exception e) {
            throw new BITalinoException(BITalinoErrorTypes.BT_DEVICE_NOT_CONNECTED);
        }
    }
    /**
     * Closes the connection with the BITalino device. It closes the output and input streams
     * and the serial port, and sets them to null so they can no longer be used.
     *
     * @throws BITalinoException (BT_DEVICE_NOT_CONNECTED) if something fails while closing
     */
    public void close() throws BITalinoException {
        try {
            if (oStream != null) {
                try {
                    oStream.close();
                } catch (Exception ignored) {
                }
            }
            if (iStream != null) {
                try {
                    iStream.close();
                } catch (Exception ignored) {
                }
            }
            if (serialPort != null && serialPort.isOpen()) {
                serialPort.closePort();
            }
            serialPort = null;
            iStream = null;
            oStream = null;
        } catch (Exception e) {
            throw new BITalinoException(BITalinoErrorTypes.BT_DEVICE_NOT_CONNECTED);
        }
    }
    /**
     * Sends one byte (a command) to the BITalino device. It flushes the output stream
     * and waits 1 second (1000ms)to give the device time to process the command.
     *
     * @param data command (one byte) to send to the device
     * @throws BITalinoException (LOST_COMMUNICATION) if the port is not open or the writing fails
     */
    public void write(int data) throws BITalinoException {
        try {
            if (oStream == null) throw new IOException("port not open");
            oStream.write(data);
            oStream.flush();
            try {
                Thread.sleep(1000);
            } catch (InterruptedException ignored) {
            }
        } catch (Exception e) {
            throw new BITalinoException(BITalinoErrorTypes.LOST_COMMUNICATION);
        }
    }
    /**
     * Sets the low battery threshold of the BITalino device. The value is shifted two
     * bits to the left (<< 2)so it fits in the command and then it is sent to the device.
     *
     * @param value battery threshold, from 0 to 63
     * @throws BITalinoException (THRESHOLD_NOT_VALID) if the value is outside the range 0-63,
     *                           or (LOST_COMMUNICATION) if the command cannot be sent
     */
    public void battery(int value) throws BITalinoException {
        int Mode;
        if (value >= 0 && value <= 63) {
            Mode = value << 2;
            this.write(Mode);
        } else {
            throw new BITalinoException(BITalinoErrorTypes.THRESHOLD_NOT_VALID);
        }
    }
    /**
     * Sets the state of the 4 digital outputs of the BITalino device. Each value is placed
     * in its position of the command and then the command is sent to the device.
     *
     * @param digitalArray array of 4 values (0 or 1), one for each digital output
     * @throws BITalinoException (DIGITAL_CHANNELS_NOT_VALID) if the array does not have 4 elements
     *                           or any value is not 0 or 1, or (LOST_COMMUNICATION) if the command
     *                           cannot be sent
     */
    public void trigger(int[] digitalArray) throws BITalinoException {
        if (digitalArray.length != 4) {
            throw new BITalinoException(BITalinoErrorTypes.DIGITAL_CHANNELS_NOT_VALID);
        } else {
            int data = 3;
            for (int i = 0; i < digitalArray.length; i++) {
                if (digitalArray[i] < 0 | digitalArray[i] > 1) {
                    throw new BITalinoException(BITalinoErrorTypes.DIGITAL_CHANNELS_NOT_VALID);
                } else {
                    data = data | digitalArray[i] << (2 + i);
                }
            }
            this.write(data);
        }
    }
    /**
     * We can use this method to check if the connection is working and to know its firmware
     * Asks the BITalino device for its firmware version. It sends the version command and
     * reads the answer character by character until the end of the line.
     *
     * @return the version of the device as text (without the line break)
     * @throws BITalinoException (LOST_COMMUNICATION) if the command cannot be sent or the answer cannot be read
     * @throws IOException       if there is an input/output error
     */
    public String version() throws BITalinoException, IOException {
        try {
            this.write(7);
            byte[] version = new byte[30];
            String test;
            int i = 0;
            while (true) {
                int r = iStream.read(version, i, 1);
                if (r < 0) throw new IOException("EOF");
                i++;
                test = new String(new byte[]{version[i - 1]});
                if (test.equals("\n")) {
                    break;
                }
                if (i >= version.length) break; // safety
            }
            return new String(version, 0, Math.max(i - 1, 0));
        } catch (Exception e) {
            throw new BITalinoException(BITalinoErrorTypes.LOST_COMMUNICATION);
        }
    }
    /**
     * Decodes the bytes received from the BITalino device into a frame.
     * Steps followed by the method:
     *   Reads the CRC sent by the device from the last byte of the buffer.
     *   Calculates the CRC of the whole buffer, bit by bit, to detect transmission errors.
     *   Compares both CRCs. If they are different, it returns a frame with the sequence
     *       number set to -1.
     *   If they match, it creates a new {@link Frame} and extracts the sequence number
     *       and the 4 digital inputs.
     *   Extracts the value of each analog channel that was started, according to the
     *       number of channels, and stores it in the frame.
     *   Returns the frame.
     *
     *
     * @param buffer bytes of one frame received from the device
     * @return array with a single {@link Frame}; its sequence number is -1 if the CRC check fails
     * @throws IOException       if there is an input/output error
     * @throws BITalinoException (INCORRECT_DECODE) if the buffer cannot be decoded
     */
    private Frame[] decode(byte[] buffer) throws IOException, BITalinoException {
        try {
            Frame[] frames = new Frame[1];
            int j = (number_bytes - 1), i = 0, CRC = 0, x0 = 0, x1 = 0, x2 = 0, x3 = 0, out = 0, inp = 0;
            CRC = (buffer[j - 0] & 0x0F) & 0xFF;
            // check CRC
            for (int bytes = 0; bytes < number_bytes; bytes++) {
                for (int bit = 7; bit > -1; bit--) {
                    inp = (buffer[bytes]) >> bit & 0x01;
                    if (bytes == (number_bytes - 1) && bit < 4) {
                        inp = 0;
                    }
                    out = x3;
                    x3 = x2;
                    x2 = x1;
                    x1 = out ^ x0;
                    x0 = inp ^ out;
                }
            }
            // if the message was correctly received, decode
            if (CRC == ((x3 << 3) | (x2 << 2) | (x1 << 1) | x0)) {
                frames[i] = new Frame();
                frames[i].seq = (short) ((buffer[j - 0] & 0xF0) >> 4) & 0xf;
                frames[i].digital[0] = (short) ((buffer[j - 1] >> 7) & 0x01);
                frames[i].digital[1] = (short) ((buffer[j - 1] >> 6) & 0x01);
                frames[i].digital[2] = (short) ((buffer[j - 1] >> 5) & 0x01);
                frames[i].digital[3] = (short) ((buffer[j - 1] >> 4) & 0x01);

                switch (analogChannels.length - 1) {
                    case 5:
                        frames[i].analog[5] = (short) ((buffer[j - 7] & 0x3F));
                    case 4:
                        frames[i].analog[4] = (short) ((((buffer[j - 6] & 0x0F) << 2) | ((buffer[j - 7] & 0xc0) >> 6)) & 0x3f);
                    case 3:
                        frames[i].analog[3] = (short) ((((buffer[j - 5] & 0x3F) << 4) | ((buffer[j - 6] & 0xf0) >> 4)) & 0x3ff);
                    case 2:
                        frames[i].analog[2] = (short) ((((buffer[j - 4] & 0xff) << 2) | (((buffer[j - 5] & 0xc0) >> 6))) & 0x3ff);
                    case 1:
                        frames[i].analog[1] = (short) ((((buffer[j - 2] & 0x3) << 8) | (buffer[j - 3]) & 0xff) & 0x3ff);
                    case 0:
                        frames[i].analog[0] = (short) ((((buffer[j - 1] & 0xF) << 6) | ((buffer[j - 2] & 0XFC) >> 2)) & 0x3ff);
                }
            } else {
                frames[i] = new Frame();
                frames[i].seq = -1;
            }
            return frames;
        } catch (Exception e) {
            throw new BITalinoException(BITalinoErrorTypes.INCORRECT_DECODE);
        }
    }
    /**
     * Reads the requested number of samples from the BITalino device.
     *
     * Steps followed by the method:
     * 1. Creates the array of frames and a buffer with the size of one frame.
     * 2. For each sample, reads from the device until the buffer is full.
     * 3. Decodes the buffer with {@link #decode(byte[])}.
     * 4. If the CRC is wrong (sequence number -1), it reads one more byte, shifts the buffer
     *    and decodes again, until it finds a valid frame.
     * 5. Stores the valid frame in the array.
     * 6. Returns the array when all the samples have been read.
     *
     * @param nSamples number of samples (frames) to read
     * @return array with the {@link Frame} read, one for each sample
     * @throws BITalinoException (LOST_COMMUNICATION) if the end of the stream is reached or the reading fails
     */
    public Frame[] read(int nSamples) throws BITalinoException {
        try {
            Frame[] frames = new Frame[nSamples];
            byte[] buffer = new byte[number_bytes];
            byte[] bTemp = new byte[1];
            int i = 0;
            while (i < nSamples) {
                int read = 0;
                while (read < number_bytes) {
                    int r = iStream.read(buffer, read, number_bytes - read);
                    if (r < 0) throw new IOException("EOF");
                    read += r;
                }
                Frame[] f = decode(buffer);
                if (f[0].seq == -1) {
                    while (f[0].seq == -1) {
                        int r = iStream.read(bTemp, 0, 1);
                        if (r < 0) throw new IOException("EOF");
                        for (int j = number_bytes - 2; j >= 0; j--) {
                            buffer[j + 1] = buffer[j];
                        }
                        buffer[0] = bTemp[0];
                        f = decode(buffer);
                    }
                    frames[i] = f[0];
                } else {
                    frames[i] = f[0];
                }
                i++;
            }
            return frames;
        } catch (Exception e) {
            throw new BITalinoException(BITalinoErrorTypes.LOST_COMMUNICATION);
        }
    }
}
