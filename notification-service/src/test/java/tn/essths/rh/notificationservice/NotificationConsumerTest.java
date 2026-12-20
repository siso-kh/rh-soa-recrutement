package tn.essths.rh.notificationservice;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.Test;
import static org.junit.Assert.*;

public class NotificationConsumerTest {

    @Test
    public void handlesConfirmedCancelledAndUnknownEvents() throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream orig = System.out;
        System.setOut(new PrintStream(buffer, true, "UTF-8"));
        try {
            NotificationConsumer consumer = new NotificationConsumer();
            consumer.onEvent(new OnboardingEvent("OnboardingConfirme", "C-1", "a@rh.tn", "ok"));
            consumer.onEvent(new OnboardingEvent("OnboardingAnnule", "C-2", "b@rh.tn", "rollback"));
            consumer.onEvent(new OnboardingEvent("OtherEvent", "C-3", "c@rh.tn", "noop"));
        } finally {
            System.setOut(orig);
        }
        String out = buffer.toString(StandardCharsets.UTF_8.name());
        assertTrue(out.contains("EMAIL SENT"));
        assertTrue(out.contains("ROLLBACK ALERT"));
        assertTrue(out.contains("IGNORED EVENT"));
    }
}