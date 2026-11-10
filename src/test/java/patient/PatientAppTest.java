package patient;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PatientAppTest {

    @Test
    void validCredentialsReturnNull() {
        assertNull(PatientApp.validateCredentials("pacientePrueba1","Clave1"));
    }

    @Test
    void emptyUsernameIsRejected() {
        assertEquals("Username cannot be empty",PatientApp.validateCredentials("","Clave1"));
    }

    @Test
    void whitespaceOnlyUsernameIsRejected() {
        assertEquals("Username cannot be empty",PatientApp.validateCredentials("   ","Clave1"));
    }

    @Test
    void emptyPasswordIsRejected() {
        assertEquals("Password cannot be empty",PatientApp.validateCredentials("pacientePrueba1",""));
    }

    @Test
    void pipeInUsernameIsRejected() {
        assertEquals("Username and password cannot contain the character: |",PatientApp.validateCredentials("ana|lopez","Clave1"));
    }

    @Test
    void pipeInPasswordIsRejected() {
        assertEquals("Username and password cannot contain the character: |",PatientApp.validateCredentials("ana","Cla|ve1"));
    }

    @Test
    void usernameIsCheckedBeforePassword() {
        assertEquals("Username cannot be empty",PatientApp.validateCredentials("",""));
    }
}