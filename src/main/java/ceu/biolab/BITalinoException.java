package ceu.biolab;

public class BITalinoException extends java.lang.Exception {
    /** Version identifier used for the serialization of the exception. */
    private static final long serialVersionUID = 1L;
    /**
     * Creates an exception from the given error type. The name of the error type is used as
     * the message of the exception and its value is stored in the code.
     *
     * @param errorType type of the error that has occurred
     */
    public BITalinoException(BITalinoErrorTypes errorType) {
        super(errorType.getName());
        code = errorType.getValue();
    }
    /** Numeric code of the error that caused the exception. */
    public int code;

}
