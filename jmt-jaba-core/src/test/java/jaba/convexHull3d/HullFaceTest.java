package jaba.convexHull3d;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class HullFaceTest {

	private static HullFace faceWithCoplanarVertices(int n) {
		HullFace f = new HullFace(new HullVertex(0, 0, 0, 0, "a"), new HullVertex(1, 0, 0, 1, "b"), new HullVertex(0, 1, 0, 2, "c"), null, new ConvexHull3D());
		f.setNumCoplanarVertices(n);
		return f;
	}

	@Test
	void rgbValuesMatchTheOldColours() {
		assertEquals(0x808080, HullFace.RGB_ERROR);
		assertEquals(0x808080, faceWithCoplanarVertices(0).getRgb());
		assertEquals(0xFFC800, faceWithCoplanarVertices(1).getRgb());
		assertEquals(0xFF964B, faceWithCoplanarVertices(2).getRgb());
		assertEquals(0xC00000, faceWithCoplanarVertices(3).getRgb());
	}
}
