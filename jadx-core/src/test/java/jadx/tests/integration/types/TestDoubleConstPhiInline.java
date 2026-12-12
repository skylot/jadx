package jadx.tests.integration.types;

import org.junit.jupiter.api.Test;

import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Same wide const moved to a new register in both branches of a ternary and used after the merge.
 * SSATransform inlines such PHI (all args are moves of the same var) and replace all usages with
 * one arg.
 * Sharing of the same RegisterArg instance between instructions leads to the removal of still used
 * const
 * in ConstInlineVisitor and then to NPE in type inference ('Types fix failed').
 * <br>
 * Smali code taken from {@code com.android.internal.graphics.ColorUtils.RGBToXYZ} in Android
 * framework.jar.
 * Methods {@code check} and {@code verify} added to run decompiled code and compare results
 * with values calculated by the original Java code.
 */
public class TestDoubleConstPhiInline extends SmaliTest {
	// @formatter:off
	/*
		public static void RGBToXYZ(int r, int g, int b, double[] outXyz) {
			if (outXyz.length != 3) {
				throw new IllegalArgumentException("outXyz must have a length of 3.");
			}
			double sr = r / 255.0;
			sr = sr < 0.04045 ? sr / 12.92 : Math.pow((sr + 0.055) / 1.055, 2.4);
			double sg = g / 255.0;
			sg = sg < 0.04045 ? sg / 12.92 : Math.pow((sg + 0.055) / 1.055, 2.4);
			double sb = b / 255.0;
			sb = sb < 0.04045 ? sb / 12.92 : Math.pow((sb + 0.055) / 1.055, 2.4);

			outXyz[0] = 100 * (sr * 0.4124 + sg * 0.3576 + sb * 0.1805);
			outXyz[1] = 100 * (sr * 0.2126 + sg * 0.7152 + sb * 0.0722);
			outXyz[2] = 100 * (sr * 0.0193 + sg * 0.1192 + sb * 0.9505);
		}
	*/
	// @formatter:on

	@Test
	public void test() {
		forceDecompiledCheck();
		assertThat(getClassNodeFromSmali())
				.code()
				.containsOne("double sr = ((double) r) / 255.0d;")
				.containsOne("double sg = ((double) g) / 255.0d;")
				.containsOne("double sb = ((double) b) / 255.0d;")
				.countString(3, " < 0.04045d ? ")
				.doesNotContain("4585990280393462802") // 0.04045d as long bits
				.doesNotContain("4643176031446892544"); // 255.0d as long bits
	}

	@Test
	public void testNoDebug() {
		noDebugInfo();
		forceDecompiledCheck();
		assertThat(getClassNodeFromSmali())
				.code()
				.countString(3, ") / 255.0d;")
				.countString(3, " < 0.04045d ? ")
				.doesNotContain("4585990280393462802")
				.doesNotContain("4643176031446892544");
	}
}
