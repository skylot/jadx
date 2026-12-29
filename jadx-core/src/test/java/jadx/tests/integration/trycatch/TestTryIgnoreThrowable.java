package jadx.tests.integration.trycatch;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Empty 'catch (Throwable)' without 'throw' of the caught exception is not an implicit handler
 */
public class TestTryIgnoreThrowable extends IntegrationTest {

	public static class TestCls {
		private String log = "";

		public void testLoop(List<String> names) {
			for (String name : names) {
				try {
					delete(name);
				} catch (Throwable ignore) {
					// ignore
				}
			}
		}

		public String testReturn(String first, String second) {
			String result = null;
			try {
				delete("a");
				if (second != null) {
					result = find(first);
					return result;
				}
			} catch (Throwable ignore) {
				// ignore
			}
			try {
				delete("b");
				result = find(second);
				return result;
			} catch (Throwable ignore) {
				// ignore
			}
			return result;
		}

		public void testInCatch(int num) throws IOException {
			try {
				try {
					run(num);
				} catch (IllegalStateException e) {
					try {
						delete("fail");
					} catch (Throwable ignore) {
						// ignore
					}
					throw e;
				}
				run(0);
			} catch (IOException e) {
				throw new IOException("wrap", e);
			}
		}

		private void run(int num) throws IOException {
			if (num == 1) {
				throw new IllegalStateException("run");
			}
			if (num == 2) {
				throw new IOException("run");
			}
		}

		private void delete(String name) {
			log += name + ',';
			if (name.equals("fail")) {
				throw new IllegalArgumentException("delete");
			}
		}

		private String find(String name) {
			delete(name);
			return name;
		}

		public void check() throws IOException {
			testLoop(Arrays.asList("fail", "c"));
			assertThat(testReturn("fail", "d")).isEqualTo("d");
			assertThat(log).isEqualTo("fail,c,a,fail,b,d,");
			testInCatch(0);
			assertThatThrownBy(() -> testInCatch(1)).isInstanceOf(IllegalStateException.class).hasMessage("run");
			assertThatThrownBy(() -> testInCatch(2)).isInstanceOf(IOException.class).hasMessage("wrap");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.countString(4, "catch (Throwable ");
	}
}
