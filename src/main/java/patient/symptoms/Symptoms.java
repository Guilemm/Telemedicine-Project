package patient.symptoms;

public class Symptoms {
    private boolean daytimeSleepiness;
    private boolean morningHeadache;
    private boolean nighttimeAwakenings;
    private boolean nonRestorativeSleep;

    public Symptoms(boolean daytimeSleepiness, boolean morningHeadache,
                    boolean nighttimeAwakenings, boolean nonRestorativeSleep) {

        this.daytimeSleepiness = daytimeSleepiness;
        this.morningHeadache = morningHeadache;
        this.nighttimeAwakenings = nighttimeAwakenings;
        this.nonRestorativeSleep = nonRestorativeSleep;
    }
    public boolean isDaytimeSleepiness() {
        return daytimeSleepiness;
    }

    public boolean isMorningHeadache() {
        return morningHeadache;
    }

    public boolean isNighttimeAwakenings() {
        return nighttimeAwakenings;
    }

    public boolean isNonRestorativeSleep() {
        return nonRestorativeSleep;
    }

    public String toProtocolMessage(String patientName) {
        return "SYMPTOMS|" + patientName
                + "|daytimeSleepiness=" + daytimeSleepiness
                + "|morningHeadache=" + morningHeadache
                + "|nighttimeAwakenings=" + nighttimeAwakenings
                + "|nonRestorativeSleep=" + nonRestorativeSleep;
    }
}
