package common;

import static org.junit.Assert.assertEquals;

import java.io.DataInputStream;

import org.junit.Test;

public class JavaTargetTest {

	@Test
	public void classesAreBuiltForJava21() throws Exception {
		try (DataInputStream in = new DataInputStream(
				JavaTargetTest.class.getResourceAsStream("/common/startScreen/GraphStartScreen.class"))) {
			in.readInt(); // magic
			in.readUnsignedShort(); // minor
			assertEquals(65, in.readUnsignedShort()); // 65 = Java 21
		}
	}
}
