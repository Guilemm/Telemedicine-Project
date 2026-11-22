package doctor;

import doctor.network.DoctorClient;
import doctor.network.DoctorClientException;

import java.util.List;
import java.util.Scanner;

//No de las diapositivas: la aplicación del doctor es la extensión opcional del enunciado; su estructura es diseño propio.
/**
 * Console application of the doctor. It connects to the hospital server and lets a simulated
 * healthcare professional log in, select a patient, review the symptoms, the previous monitoring
 * sessions and the recorded signals, and read and add clinical notes. It is independent from the
 * patient application and the server, and it communicates with the server through the network.
 */
public class DoctorApp {

    private static final String DEFAULT_IP="localhost";
    private static final int DEFAULT_PORT=8081;
    private static final int MAX_LOGIN_ATTEMPTS=3;

    /**
     * Main method of the doctor application. It connects to the server, asks the doctor to log
     * in and shows the menu of patients. The IP and the port of the server can be given as
     * arguments; if they are not, localhost and port 8081 are used.
     *
     * Steps followed by the method:
     * 1. Reads the IP and the port of the server from the arguments, or uses the default ones.
     * 2. Connects to the server. If it fails, shows the error and finishes.
     * 3. Asks the doctor for the credentials. If the login fails too many times, finishes.
     * 4. Shows the menu of patients until the doctor exits.
     * 5. Always disconnects from the server at the end.
     *
     * @param args command line arguments: optionally the IP and the port of the server
     */
    public static void main(String[] args) {

        String ip=args.length>0?args[0]:DEFAULT_IP;
        int port=DEFAULT_PORT;

        if (args.length>1) {
            try {
                port=Integer.parseInt(args[1]);
            } catch (NumberFormatException ex) {
                System.out.println("Invalid port. Using "+DEFAULT_PORT+".");
            }
        }

        Scanner scanner=new Scanner(System.in);
        DoctorClient client=new DoctorClient();

        try {
            client.connect(ip,port);
            System.out.println("Connected to the hospital server.");

            if (askLogin(client,scanner)) {
                showPatientMenu(client,scanner);
            }

        } catch (DoctorClientException ex) {
            System.out.println("Error: "+ex.getMessage());
        } finally {
            try {
                client.disconnect();
            } catch (DoctorClientException ex) {
                System.out.println("Error: "+ex.getMessage());
            }
        }
    }

    /**
     * Asks the doctor for the username and the password until the login is correct or the
     * maximum number of attempts is reached.
     *
     * Steps followed by the method:
     * 1. Asks for the username and the password.
     * 2. Sends them to the server through the client.
     * 3. If the server accepts them, returns true.
     * 4. If not, shows a message and asks again, up to the maximum number of attempts.
     *
     * @param client  client connected to the server
     * @param scanner scanner used to read the console
     * @return true if the doctor has logged in, false if the attempts have run out
     * @throws DoctorClientException if there is an error communicating with the server
     */
    private static boolean askLogin(DoctorClient client,Scanner scanner) throws DoctorClientException {

        for (int attempt=1;attempt<=MAX_LOGIN_ATTEMPTS;attempt++) {

            System.out.print("Doctor username: ");
            String username=scanner.nextLine();

            System.out.print("Doctor password: ");
            String password=scanner.nextLine();

            try {
                if (client.login(username,password)) {
                    System.out.println("Welcome, "+username+".");
                    return true;
                }

                System.out.println("Incorrect username or password.");

            } catch (DoctorClientException ex) {
                if (ex.getCause()!=null) {
                    throw ex;
                }
                System.out.println(ex.getMessage());
            }
        }

        System.out.println("Too many incorrect attempts.");
        return false;
    }

    /**
     * Shows the list of patients and lets the doctor select one. When a patient is selected, it
     * shows the menu of that patient. It repeats until the doctor chooses to exit.
     *
     * Steps followed by the method:
     * 1. Gets the list of patients from the server.
     * 2. Shows them numbered, with the option 0 to exit.
     * 3. Reads the option of the doctor.
     * 4. If the option is a patient, shows the menu of that patient and then the list again.
     *
     * @param client  client connected to the server
     * @param scanner scanner used to read the console
     * @throws DoctorClientException if there is an error communicating with the server
     */
    private static void showPatientMenu(DoctorClient client,Scanner scanner) throws DoctorClientException {

        while (true) {

            List<String> patients=client.listPatients();

            System.out.println();
            System.out.println("=== Patients ===");

            for (int i=0;i<patients.size();i++) {
                System.out.println((i+1)+". "+patients.get(i));
            }

            System.out.println("0. Exit");

            int option=readNumber(scanner,"Select a patient: ");

            if (option==0) {
                return;
            }

            if (option<1||option>patients.size()) {
                System.out.println("Invalid option.");
            } else {
                showDoctorMenu(client,scanner,patients.get(option-1));
            }
        }
    }

    /**
     * Shows the menu of operations that the doctor can do with the selected patient and runs the
     * chosen one. It repeats until the doctor goes back to the list of patients. If an operation
     * fails, it shows the reason and shows the menu again.
     *
     * @param client  client connected to the server
     * @param scanner scanner used to read the console
     * @param patient username of the selected patient
     */
    private static void showDoctorMenu(DoctorClient client,Scanner scanner,String patient) {

        while (true) {

            System.out.println();
            System.out.println("=== Patient: "+patient+" ===");
            System.out.println("1. View symptoms");
            System.out.println("2. View monitoring sessions");
            System.out.println("3. View the signal of a session");
            System.out.println("4. View notes");
            System.out.println("5. Add a note");
            System.out.println("0. Back");

            int option=readNumber(scanner,"Option: ");

            try {
                switch (option) {
                    case 0:
                        return;
                    case 1:
                        showSymptoms(client,patient);
                        break;
                    case 2:
                        showAcquisitions(client,patient);
                        break;
                    case 3:
                        showSignal(client,scanner,patient);
                        break;
                    case 4:
                        showNotes(client,patient);
                        break;
                    case 5:
                        addNote(client,scanner,patient);
                        break;
                    default:
                        System.out.println("Invalid option.");
                }

            } catch (DoctorClientException ex) {
                System.out.println("Error: "+ex.getMessage());
            }
        }
    }

    /**
     * Reads a whole number from the console. If the doctor does not enter a number, it returns
     * -1, which is not a valid option in the menus.
     *
     * @param scanner scanner used to read the console
     * @param message text shown to ask for the number
     * @return the number entered, or -1 if it is not a number
     */
    private static int readNumber(Scanner scanner,String message) {

        System.out.print(message);

        try {
            return Integer.parseInt(scanner.nextLine().trim());
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    /**
     * Shows the symptoms that the patient has reported, one report per line, with its date and time.
     *
     * @param client  client connected to the server
     * @param patient username of the patient
     * @throws DoctorClientException if there is an error communicating with the server
     */
    private static void showSymptoms(DoctorClient client,String patient) throws DoctorClientException {

        List<String[]> symptoms=client.getSymptoms(patient);

        if (symptoms.isEmpty()) {
            System.out.println("This patient has not reported symptoms.");
            return;
        }

        System.out.println("Date | Daytime sleepiness | Morning headache | Nighttime awakenings | Non restorative sleep");

        for (String[] report:symptoms) {
            System.out.println(DoctorClient.formatDateTime(report[0])+" | "
                    +toYesNo(report[1])+" | "+toYesNo(report[2])+" | "
                    +toYesNo(report[3])+" | "+toYesNo(report[4]));
        }
    }

    /**
     * Converts the text "true" into "yes" and any other text into "no", to show a symptom.
     *
     * @param value text "true" or "false" sent by the server
     * @return "yes" or "no"
     */
    private static String toYesNo(String value) {
        return "true".equals(value)?"yes":"no";
    }

    /**
     * Shows the previous monitoring sessions of the patient, one per line, with the identifier,
     * the start and end date and time and the status.
     *
     * @param client  client connected to the server
     * @param patient username of the patient
     * @throws DoctorClientException if there is an error communicating with the server
     */
    private static void showAcquisitions(DoctorClient client,String patient) throws DoctorClientException {

        List<String[]> acquisitions=client.getAcquisitions(patient);

        if (acquisitions.isEmpty()) {
            System.out.println("This patient has no monitoring sessions.");
            return;
        }

        System.out.println("ID | Start | End | Status");

        for (String[] acquisition:acquisitions) {
            String end=acquisition[2].isEmpty()?"-":DoctorClient.formatDateTime(acquisition[2]);

            System.out.println(acquisition[0]+" | "+DoctorClient.formatDateTime(acquisition[1])
                    +" | "+end+" | "+acquisition[3]);
        }
    }

    /**
     * Shows the recorded signal of one monitoring session. It asks for the identifier of the
     * session, shows the information of the header of the file and a summary of the ECG and the
     * EMG: number of samples, minimum, maximum and mean.
     *
     * Steps followed by the method:
     * 1. Asks for the identifier of the session.
     * 2. Gets the lines of the recording file from the server.
     * 3. Shows the lines that are not samples, like the patient, the start and the end.
     * 4. Shows the summary of the ECG and of the EMG.
     *
     * @param client  client connected to the server
     * @param scanner scanner used to read the console
     * @param patient username of the patient
     * @throws DoctorClientException if there is an error communicating with the server
     */
    private static void showSignal(DoctorClient client,Scanner scanner,String patient) throws DoctorClientException {

        int acquisitionId=readNumber(scanner,"Session ID: ");

        if (acquisitionId<0) {
            System.out.println("Invalid session ID.");
            return;
        }

        List<String> lines=client.getSignal(patient,acquisitionId);

        for (String line:lines) {
            if (!line.startsWith("ECG|")&&!line.startsWith("EMG|")) {
                System.out.println(line);
            }
        }

        showSummary("ECG",DoctorClient.extractSamples(lines,"ECG"));
        showSummary("EMG",DoctorClient.extractSamples(lines,"EMG"));
    }

    /**
     * Shows a summary of a signal: the number of samples, the minimum, the maximum and the mean.
     * If the signal has no samples, it only says so.
     *
     * @param name    name of the signal, ECG or EMG
     * @param samples values of the signal
     */
    private static void showSummary(String name,List<Double> samples) {

        if (samples.isEmpty()) {
            System.out.println(name+": no samples");
            return;
        }

        double minimum=samples.get(0);
        double maximum=samples.get(0);
        double sum=0;

        for (double value:samples) {
            minimum=Math.min(minimum,value);
            maximum=Math.max(maximum,value);
            sum+=value;
        }

        System.out.printf("%s: %d samples, min %.1f, max %.1f, mean %.1f%n",
                name,samples.size(),minimum,maximum,sum/samples.size());
    }

    /**
     * Shows the notes written about the patient, one per line, with the date and time and the
     * doctor who wrote each one.
     *
     * @param client  client connected to the server
     * @param patient username of the patient
     * @throws DoctorClientException if there is an error communicating with the server
     */
    private static void showNotes(DoctorClient client,String patient) throws DoctorClientException {

        List<String[]> notes=client.getNotes(patient);

        if (notes.isEmpty()) {
            System.out.println("There are no notes about this patient.");
            return;
        }

        for (String[] note:notes) {
            System.out.println(DoctorClient.formatDateTime(note[0])+" | "+note[1]+" | "+note[2]);
        }
    }

    /**
     * Asks the doctor for the text of a note and adds it to the patient. The original data of the
     * patient are not modified, because the note is stored apart.
     *
     * @param client  client connected to the server
     * @param scanner scanner used to read the console
     * @param patient username of the patient
     * @throws DoctorClientException if the note is not valid or there is an error communicating with the server
     */
    private static void addNote(DoctorClient client,Scanner scanner,String patient) throws DoctorClientException {

        System.out.print("Note (max "+DoctorClient.MAX_NOTE_LENGTH+" characters): ");
        String text=scanner.nextLine();

        client.addNote(patient,text);

        System.out.println("Note added.");
    }
}
