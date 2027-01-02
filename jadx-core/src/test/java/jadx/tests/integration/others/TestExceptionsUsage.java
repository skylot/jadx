package jadx.tests.integration.others;

import jadx.core.dex.nodes.ClassNode;
import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Exception classes used only in 'throws' or 'catch' must be added to usage info
 */
public class TestExceptionsUsage extends IntegrationTest {

	@SuppressWarnings("unused")
	public static class TestCls {

		public static class ThrowsEx extends Exception {
		}

		public static class ThrowsEx2 extends Exception {
		}

		public static class CatchEx extends RuntimeException {
		}

		public static class MultiCatchEx1 extends RuntimeException {
		}

		public static class MultiCatchEx2 extends RuntimeException {
		}

		public static class UnusedEx extends RuntimeException {
		}

		public interface Api {
			void noCode() throws ThrowsEx;
		}

		public void withCode() throws ThrowsEx, ThrowsEx2 {
			System.out.println("code");
		}

		public void singleCatch(Runnable run) {
			try {
				run.run();
			} catch (CatchEx e) {
				System.out.println("catch");
			}
		}

		public void multiCatch(Runnable run) {
			try {
				run.run();
			} catch (MultiCatchEx1 | MultiCatchEx2 e) {
				System.out.println("multi-catch");
			} finally {
				System.out.println("finally");
			}
		}
	}

	@TestWithProfiles({ TestProfile.D8_J11, TestProfile.JAVA11 })
	public void testThrows() {
		ClassNode cls = getClassNode(TestCls.class);
		ClassNode api = searchCls(cls.getInnerClasses(), "Api");
		ClassNode throwsEx = searchCls(cls.getInnerClasses(), "ThrowsEx");
		ClassNode throwsEx2 = searchCls(cls.getInnerClasses(), "ThrowsEx2");

		assertThat(throwsEx.getUseIn()).contains(cls, api);
		assertThat(throwsEx.getUseInMth())
				.containsExactlyInAnyOrder(getMethod(api, "noCode"), getMethod(cls, "withCode"));

		assertThat(throwsEx2.getUseIn()).containsExactly(cls);
		assertThat(throwsEx2.getUseInMth()).containsExactly(getMethod(cls, "withCode"));
	}

	@TestWithProfiles({ TestProfile.D8_J11, TestProfile.JAVA11 })
	public void testCatch() {
		ClassNode cls = getClassNode(TestCls.class);

		ClassNode catchEx = searchCls(cls.getInnerClasses(), "CatchEx");
		assertThat(catchEx.getUseIn()).containsExactly(cls);
		assertThat(catchEx.getUseInMth()).containsExactly(getMethod(cls, "singleCatch"));

		for (String name : new String[] { "MultiCatchEx1", "MultiCatchEx2" }) {
			ClassNode multiCatchEx = searchCls(cls.getInnerClasses(), name);
			assertThat(multiCatchEx.getUseIn()).containsExactly(cls);
			assertThat(multiCatchEx.getUseInMth()).containsExactly(getMethod(cls, "multiCatch"));
		}
	}

	@TestWithProfiles({ TestProfile.D8_J11, TestProfile.JAVA11 })
	public void testNotUsed() {
		ClassNode cls = getClassNode(TestCls.class);
		ClassNode unusedEx = searchCls(cls.getInnerClasses(), "UnusedEx");
		assertThat(unusedEx.getUseIn()).isEmpty();
		assertThat(unusedEx.getUseInMth()).isEmpty();
	}
}
