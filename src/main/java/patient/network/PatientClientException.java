package patient.network;

public class PatientClientException extends Exception {
    /**
     * Creates a patient client exception with a message and the cause of the error.
     *
     * @param message message that describes the error
     * @param cause   original exception that caused the error
     */
    public PatientClientException(String message, Throwable cause) {
        super(message, cause);
    }
}