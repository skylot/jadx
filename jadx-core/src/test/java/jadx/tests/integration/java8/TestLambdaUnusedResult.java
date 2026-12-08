package jadx.tests.integration.java8;

import java.util.function.Function;

import org.junit.jupiter.api.Test;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Issues #1856 and #2013: lambda assigned to unused variable
 */
public class TestLambdaUnusedResult extends IntegrationTest {

	@SuppressWarnings("unused")
	public static class TestCls {
		interface I1 {
			Void apply();
		}

		public static class T1 {
			public Integer i;
		}

		public void test1() {
			final T1 t1 = new T1();
			I1 i1 = () -> {
				Integer i = t1.i;
				return null;
			};
		}

		public void test2() {
			Function<Long, Boolean> bif = a -> {
				return false;
			};
		}
	}

	@TestWithProfiles({ TestProfile.D8_J11, TestProfile.JAVA11 })
	public void test() {
		checkCode();
	}

	@TestWithProfiles(TestProfile.D8_J11_DESUGAR)
	public void testDesugar() {
		getClassNode(TestCls.class);
	}

	@Test
	public void testNoDebug() {
		noDebugInfo();
		checkCode();
	}

	@Test
	public void testJavaNoDebug() {
		useJavaInput();
		noDebugInfo();
		checkCode();
	}

	private void checkCode() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("I1 i1 = () -> {")
				.containsOne("Function function = ");
	}
}
