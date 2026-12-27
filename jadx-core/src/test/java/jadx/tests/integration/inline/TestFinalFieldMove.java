package jadx.tests.integration.inline;

import org.junit.jupiter.api.Test;

import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestFinalFieldMove extends IntegrationTest {

	@SuppressWarnings("FieldCanBeLocal")
	public static class TestCls {
		private final int aFld;
		private int bFld;

		TestCls(int v) {
			this.aFld = v;
		}

		public int test(int x) {
			int p = this.aFld;
			bFld = x;
			return p + bFld;
		}
	}

	@Test
	public void test() {
		// No debug info: the temp holding the field read stays unnamed, so the shrink pass
		// considers inlining it. Reading a final field is side-effect free (the field is
		// never modified after initialization), so the read can be moved across the bFld
		// write and inlined into the returning expression instead of staying in a temp.
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("return this.aFld + this.bFld;");
	}
}
