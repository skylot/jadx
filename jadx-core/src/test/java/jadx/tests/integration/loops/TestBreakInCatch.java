package jadx.tests.integration.loops;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestBreakInCatch extends IntegrationTest {

	public static class TestCls {
		private int calls;

		public int whileLoop(String str) {
			int count = 0;
			while (count < 5) {
				try {
					call(str, count);
				} catch (NumberFormatException e) {
					break;
				}
				count++;
			}
			return count;
		}

		public int doWhileLoop(String str) {
			int count = 0;
			do {
				try {
					call(str, count);
				} catch (NumberFormatException e) {
					count += 100;
					break;
				}
				count++;
			} while (count < 5);
			return count * 2;
		}

		public int nestedLoop(String str) {
			int sum = 0;
			for (int i = 0; i < 3; i++) {
				int k = 0;
				while (k < 5) {
					try {
						call(str, k);
					} catch (NumberFormatException e) {
						sum += 100;
						break;
					}
					k++;
				}
				sum += k;
			}
			return sum;
		}

		public int breakOuterLoop(String str) {
			int sum = 0;
			outer: for (int i = 0; i < 3; i++) {
				int k = 0;
				while (k < 5) {
					try {
						call(str, k);
					} catch (NumberFormatException e) {
						sum += 100;
						break outer;
					}
					k++;
				}
				sum += k;
			}
			return sum * 2;
		}

		public int switchInLoop(String str, int mode) {
			int count = 0;
			loop: while (count < 5) {
				switch (mode) {
					case 1:
						try {
							call(str, count);
						} catch (NumberFormatException e) {
							count += 100;
							break loop;
						}
						break;
					case 2:
						count++;
						break;
				}
				count++;
			}
			return count * 2;
		}

		public int loopInSwitch(String str, int mode) {
			int count = 0;
			switch (mode) {
				case 1:
					count = 50;
					break;
				case 2:
					while (count < 5) {
						try {
							call(str, count);
						} catch (NumberFormatException e) {
							count += 100;
							break;
						}
						count++;
					}
					break;
			}
			return count + 1;
		}

		private void call(String str, int pos) {
			if (calls++ > 100) {
				throw new IllegalStateException("Endless loop");
			}
			if (pos == 2) {
				Integer.parseInt(str);
			}
		}

		public void check() {
			assertThat(whileLoop("1")).isEqualTo(5);
			assertThat(whileLoop("a")).isEqualTo(2);
			assertThat(doWhileLoop("1")).isEqualTo(10);
			assertThat(doWhileLoop("a")).isEqualTo(204);
			assertThat(nestedLoop("1")).isEqualTo(15);
			assertThat(nestedLoop("a")).isEqualTo(306);
			assertThat(breakOuterLoop("1")).isEqualTo(30);
			assertThat(breakOuterLoop("a")).isEqualTo(200);
			assertThat(switchInLoop("1", 1)).isEqualTo(10);
			assertThat(switchInLoop("a", 1)).isEqualTo(204);
			assertThat(switchInLoop("a", 2)).isEqualTo(12);
			assertThat(loopInSwitch("1", 2)).isEqualTo(6);
			assertThat(loopInSwitch("a", 2)).isEqualTo(103);
			assertThat(loopInSwitch("a", 1)).isEqualTo(51);
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA11 })
	public void test() {
		allowWarnInCode(); // order of cases in switch
		assertThat(getClassNode(TestCls.class))
				.code()
				.countString(2, "break loop");
	}
}
