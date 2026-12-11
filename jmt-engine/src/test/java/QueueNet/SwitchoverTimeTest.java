package QueueNet;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Issue #90: a FCFS station with class-to-class switchover times (SourceForge bugs #148). */
@Tag("simulation")
class SwitchoverTimeTest {

	@TempDir
	Path dir;

	@Test
	void switchoverModelRunsAndServiceFollowsTheSwitchover() throws Exception {
		// Arrival rate 0.2 per class instead of 0.5, so the station is stable (service rate 1).
		NetFixtures.writeVariant(dir, "switchover_2class", "m",
				"<value>0.5</value>", "<value>0.2</value>",
				"<value>0.5</value>", "<value>0.2</value>");
		// Before the fix the run aborted with "past event detected": a job served before had service time -1
		// after a switchover.
		NetFixtures.Run r = NetFixtures.runInDir(dir, "m", 1L);
		assertTrue(r.sim.hasFinished());

		String out = new String(Files.readAllBytes(r.output.toPath()), "ISO-8859-1");
		Matcher m = Pattern.compile("meanValue=\"([^\"]+)\"").matcher(out);
		assertTrue(m.find(), "no System Response Time result");
		double responseTime = Double.parseDouble(m.group(1));
		// Each job is served for mean 1.0, plus a switchover (mean 0.5 or 0.25) when the class changes,
		// plus queueing: the response time must exceed the bare service time.
		assertTrue(responseTime > 1.0, "response time " + responseTime);
	}
}
