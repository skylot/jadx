package jadx.tests.integration.inline;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestInlineEvaluationOrder extends IntegrationTest {

	@SuppressWarnings({ "unused", "UnnecessaryLocalVariable" })
	public static class TestCls {
		private static final String KEY = "key";
		private static int count;
		private int num;
		private final int[] arr = new int[1];
		private TestCls ref;
		private String log;
		private final StringBuilder text = new StringBuilder(8);

		private int inc() {
			num++;
			count++;
			ref = this;
			arr[0] = 5;
			return 1;
		}

		private static String join(int a, int b) {
			return a + ":" + b;
		}

		private String argument() {
			int value = inc();
			return join(num, value);
		}

		private static String staticField() {
			int before = count;
			int value = new TestCls().inc();
			return join(count - before, value);
		}

		private int inTry() {
			try {
				int value = inc();
				return num * 10 + value;
			} catch (RuntimeException e) {
				return -1;
			}
		}

		private String instanceBeforeValue() {
			int value = inc();
			ref.log = "v" + value;
			return log;
		}

		private int ternary() {
			int value = inc();
			return (num > 0 ? 100 : 200) + value;
		}

		private int arrayElement() {
			int value = inc();
			return arr[0] * 10 + value;
		}

		private int instanceAfterValue() {
			ref = new TestCls();
			TestCls old = ref;
			int value = inc();
			ref.num = value;
			return old.num * 10 + ref.num;
		}

		private String readBeforeCall() {
			int before = num;
			return join(before, inc()) + " " + join(inc(), before);
		}

		private String arrayReadBeforeCall() {
			int before = arr[0];
			return join(inc(), before);
		}

		private String constantBeforeCall() {
			return pair(KEY, inc());
		}

		private static String pair(String key, int value) {
			return key + ":" + value;
		}

		private int grow() {
			text.append('x');
			return 1;
		}

		private String builderReadAfterCall() {
			int value = grow();
			return join(text.length(), value);
		}

		private String appendObject() {
			int before = num;
			return new StringBuilder(32).append(this).append(before).toString();
		}

		@Override
		public String toString() {
			num++;
			return "t";
		}

		private String builder() {
			int value = inc();
			return new StringBuilder(32).append("v").append(value).toString();
		}

		public void check() {
			assertThat(new TestCls().argument()).isEqualTo("1:1");
			assertThat(staticField()).isEqualTo("1:1");
			assertThat(new TestCls().inTry()).isEqualTo(11);
			assertThat(new TestCls().instanceBeforeValue()).isEqualTo("v1");
			assertThat(new TestCls().ternary()).isEqualTo(101);
			assertThat(new TestCls().arrayElement()).isEqualTo(51);
			assertThat(new TestCls().instanceAfterValue()).isEqualTo(1);
			assertThat(new TestCls().readBeforeCall()).isEqualTo("0:1 1:0");
			assertThat(new TestCls().arrayReadBeforeCall()).isEqualTo("1:0");
			assertThat(new TestCls().constantBeforeCall()).isEqualTo("key:1");
			assertThat(new TestCls().builderReadAfterCall()).isEqualTo("1:1");
			assertThat(new TestCls().appendObject()).isEqualTo("t0");
			assertThat(new TestCls().builder()).isEqualTo("v1");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J8, TestProfile.D8_J11_DESUGAR, TestProfile.JAVA8 })
	public void test() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code()
				// a constant field can't be changed by the call
				.containsOne("return pair(KEY, inc());")
				// moving a value into a new StringBuilder is not observable
				.containsOne("return new StringBuilder(32).append(\"v\").append(inc()).toString();");
	}
}
