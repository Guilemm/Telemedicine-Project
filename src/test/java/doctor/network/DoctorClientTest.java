package doctor.network;

import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class DoctorClientTest {

    @Test
    public void loginSuccessAndFailure() throws Exception {
        try (ServerSocket serverSocket = new ServerSocket(0)) {
            int port = serverSocket.getLocalPort();

            Thread serverThread = new Thread(() -> {
                try (Socket socket = serverSocket.accept();
                     BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                     PrintWriter out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true)) {

                    String first = in.readLine();
                    if ("DOCTOR_LOGIN|drsmith|pass123".equals(first)) {
                        out.println("DOCTOR_LOGIN_OK");
                    } else {
                        out.println("DOCTOR_LOGIN_ERROR");
                    }

                    String second = in.readLine();
                    if ("DOCTOR_LOGIN|drsmith|wrong".equals(second)) {
                        out.println("DOCTOR_LOGIN_ERROR");
                    }
                } catch (Exception ignored) {
                }
            });
            serverThread.start();

            DoctorClient client = new DoctorClient();
            client.connect("localhost", port);

            assertTrue(client.login("drsmith", "pass123"));
            assertFalse(client.login("drsmith", "wrong"));

            client.disconnect();
            serverThread.join(3000);
        }
    }

    @Test
    public void listPatientsAndReviewClinicalData() throws Exception {
        try (ServerSocket serverSocket = new ServerSocket(0)) {
            int port = serverSocket.getLocalPort();

            Thread serverThread = new Thread(() -> {
                try (Socket socket = serverSocket.accept();
                     BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                     PrintWriter out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true)) {

                    String line;
                    while ((line = in.readLine()) != null) {
                        if (line.equals("LIST_PATIENTS")) {
                            out.println("PATIENTS|manuela;laura");
                        } else if (line.equals("GET_SYMPTOMS|manuela")) {
                            out.println("SYMPTOMS_LIST|2026-11-22T13:36:03.306510700,true,false,true,true");
                        } else if (line.equals("GET_ACQUISITIONS|manuela")) {
                            out.println("ACQUISITIONS_LIST|1,2026-11-22T10:00:00,2026-11-22T10:05:00,COMPLETED");
                        } else if (line.equals("GET_SIGNAL|manuela|1")) {
                            out.println("SIGNAL_FILE|4");
                            out.println("Patient: manuela");
                            out.println("Channels: ECG, EMG");
                            out.println("ECG|100.0,200.5,300.0");
                            out.println("EMG|10.0,20.0");
                        } else if (line.equals("DISCONNECT")) {
                            break;
                        }
                    }
                } catch (Exception ignored) {
                }
            });
            serverThread.start();

            DoctorClient client = new DoctorClient();
            client.connect("localhost", port);

            // 1. Patients list
            List<String> patients = client.listPatients();
            assertEquals(List.of("manuela", "laura"), patients);

            // 2. Symptoms
            List<String[]> symptoms = client.getSymptoms("manuela");
            assertEquals(1, symptoms.size());
            assertEquals("2026-11-22 13:36:03", DoctorClient.formatDateTime(symptoms.get(0)[0]));
            assertEquals("true", symptoms.get(0)[1]);
            assertEquals("false", symptoms.get(0)[2]);

            // 3. Monitoring sessions
            List<String[]> acquisitions = client.getAcquisitions("manuela");
            assertEquals(1, acquisitions.size());
            assertEquals("1", acquisitions.get(0)[0]);
            assertEquals("COMPLETED", acquisitions.get(0)[3]);

            // 4. Signal lines & sample extraction
            List<String> signalLines = client.getSignal("manuela", 1);
            assertEquals(4, signalLines.size());
            assertEquals(List.of(100.0, 200.5, 300.0), DoctorClient.extractSamples(signalLines, "ECG"));
            assertEquals(List.of(10.0, 20.0), DoctorClient.extractSamples(signalLines, "EMG"));

            client.disconnect();
            serverThread.join(3000);
        }
    }

    @Test
    public void addAndGetClinicalNotesWithValidation() throws Exception {
        try (ServerSocket serverSocket = new ServerSocket(0)) {
            int port = serverSocket.getLocalPort();

            Thread serverThread = new Thread(() -> {
                try (Socket socket = serverSocket.accept();
                     BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                     PrintWriter out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true)) {

                    String line;
                    while ((line = in.readLine()) != null) {
                        if (line.equals("ADD_NOTE|manuela|Normal sinus rhythm, mild apnea events")) {
                            out.println("ADD_NOTE_OK");
                        } else if (line.equals("GET_NOTES|manuela")) {
                            out.println("NOTES_LIST|2026-11-22T22:15:00,drsmith,Normal sinus rhythm, mild apnea events");
                        } else if (line.equals("DISCONNECT")) {
                            break;
                        }
                    }
                } catch (Exception ignored) {
                }
            });
            serverThread.start();

            DoctorClient client = new DoctorClient();
            client.connect("localhost", port);

            // Valid note (contains comma, must stay intact in one note)
            client.addNote("manuela", "Normal sinus rhythm, mild apnea events");

            List<String[]> notes = client.getNotes("manuela");
            assertEquals(1, notes.size());
            assertEquals("drsmith", notes.get(0)[1]);
            assertEquals("Normal sinus rhythm, mild apnea events", notes.get(0)[2]);

            // Invalid notes rejected before sending
            assertThrows(DoctorClientException.class, () -> client.addNote("manuela", "   "));
            assertThrows(DoctorClientException.class, () -> client.addNote("manuela", "bad;note"));
            assertThrows(DoctorClientException.class, () -> client.addNote("manuela", "bad|note"));
            assertThrows(DoctorClientException.class, () -> client.addNote("manuela", "a".repeat(DoctorClient.MAX_NOTE_LENGTH + 1)));

            client.disconnect();
            serverThread.join(3000);
        }
    }

    @Test
    public void handlesServerUnavailableAndDisconnect() {
        DoctorClient client = new DoctorClient();

        // Not connected yet
        assertThrows(DoctorClientException.class, client::listPatients);

        // Closed / unavailable port
        assertThrows(DoctorClientException.class, () -> client.connect("localhost", 59999));
    }
}

