package doctor.network;

/**
 * Exception thrown when the doctor client cannot communicate correctly with the hospital server,
 * for example because the connection fails, the server disconnects, the server answers with an
 * error or the data entered by the doctor are not valid.
 */
public class DoctorClientException extends Exception {

    /**
     * Creates the exception with a message that explains what has failed.
     *
     * @param message description of the problem
     */
    public DoctorClientException(String message) {
        super(message);
    }

    /**
     * Creates the exception with a message and the error that caused it.
     *
     * @param message description of the problem
     * @param cause   original error that caused the problem
     */
    public DoctorClientException(String message,Throwable cause) {
        super(message,cause);
    }
}
