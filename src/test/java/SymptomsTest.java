import org.junit.jupiter.api.Test;
import patient.symptoms.Symptoms;

import static org.junit.jupiter.api.Assertions.*;

public class SymptomsTest {

    @Test
    public void testSymptomsValues() {

        Symptoms symptoms = new Symptoms(true, false, true, false);

        assertTrue(symptoms.isDaytimeSleepiness());
        assertFalse(symptoms.isMorningHeadache());
        assertTrue(symptoms.isNighttimeAwakenings());
        assertFalse(symptoms.isNonRestorativeSleep());
    }
    @Test
    public void testProtocolMessage() {

        Symptoms symptoms = new Symptoms(true, false, true, false);

        String message = symptoms.toProtocolMessage("Sofia");

        assertEquals(
                "SYMPTOMS|Sofia|daytimeSleepiness=true|morningHeadache=false|nighttimeAwakenings=true|nonRestorativeSleep=false",
                message
        );
    }
}