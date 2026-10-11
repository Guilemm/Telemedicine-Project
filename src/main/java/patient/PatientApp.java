package patient;

import patient.network.PatientClient;
import patient.network.PatientClientException;

//Este es el main del patient
public class PatientApp {

    public static void main(String[] args) {
        System.out.println("Patient application started.");
        PatientClient patientClient=new PatientClient();
        try {
            patientClient.connect("localhost", 9009);
            patientClient.sendMessage("Hola servidor, soy el paciente");
            patientClient.disconnect();
        } catch (PatientClientException ex) {
            System.out.println(ex.getMessage());
        }
    }

}