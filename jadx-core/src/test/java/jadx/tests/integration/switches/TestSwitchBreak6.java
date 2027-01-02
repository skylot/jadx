package jadx.tests.integration.switches;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * 'break' in one branch must not be replaced with a common 'break' if other branches go to the next
 * code of this case
 */
public class TestSwitchBreak6 extends IntegrationTest {

	@SuppressWarnings("fallthrough")
	public static class TestCls {
		private String log = "";
		private String failAt = "";

		public void nestedIf(int num, int k) {
			switch (num) {
				case 1:
					if (k > 0) {
						call("a");
						if (k > 1) {
							call("b");
							break;
						}
					} else {
						call("c");
					}
					call("after");
					break;
				default:
					call("other");
					break;
			}
			call("end");
		}

		public void nestedIfInLoop(int num, int k) {
			for (int i = 0; i < 2; i++) {
				switch (num) {
					case 1:
						if (k > 0) {
							call("a");
							if (k > 1) {
								call("b");
								break;
							}
							call("d");
						} else {
							call("c");
						}
						call("after");
						break;
					default:
						call("other");
						break;
				}
				call("next");
			}
		}

		public void twoCatches(int num) {
			switch (num) {
				case 1:
					try {
						call("a");
					} catch (IllegalStateException e) {
						call("b");
						break;
					} catch (IllegalArgumentException e) {
						call("c");
					}
					call("after");
					break;
				default:
					call("other");
					break;
			}
			call("end");
		}

		public void twoCatchesInLoop(int num) {
			for (int i = 0; i < 2; i++) {
				switch (num) {
					case 1:
						try {
							call("a");
						} catch (IllegalStateException e) {
							call("b");
							break;
						} catch (IllegalArgumentException e) {
							call("c");
						}
						call("after");
						break;
					default:
						call("other");
						break;
				}
				call("next");
			}
		}

		public void fallThrough(int num, int k) {
			switch (num) {
				case 1:
					if (k > 0) {
						call("a");
						if (k > 1) {
							call("b");
							if (k > 2) {
								call("c");
								break;
							}
						} else {
							call("d");
						}
					}
				case 2:
					call("two");
					break;
				default:
					call("other");
					break;
			}
			call("end");
		}

		public void codeAfterSwitchInBranch(int num, int k) {
			for (int i = 0; i < 2; i++) {
				switch (num) {
					case 1:
						if (k > 0) {
							if (k == 2) {
								call("a");
								break;
							}
							if (k == 3) {
								call("b");
								break;
							}
						}
						call("after");
						continue;
					default:
						call("other");
						break;
				}
				call("next");
			}
		}

		public void nextIterationInBranch(int num, int k) {
			int i = 0;
			while (i < 2) {
				switch (num) {
					case 1:
						if (k > 0) {
							if (k == 2) {
								i = next("a", i);
								continue;
							}
							if (k == 3) {
								i = next("b", i);
								continue;
							}
						}
						call("after");
						break;
					default:
						call("other");
						break;
				}
				i = next("next", i);
			}
		}

		public void branchesWithDifferentNextCode(int num, int k) {
			int i = 0;
			while (i < 2) {
				switch (num) {
					case 1:
						if (k > 0) {
							if (k == 1) {
								call("a");
							} else {
								i = next("b", i);
								continue;
							}
						} else {
							call("c");
						}
						call("after");
						break;
					default:
						call("other");
						break;
				}
				i = next("next", i);
			}
		}

		public void breakWithoutBranch(int num, int k) {
			int i = 0;
			while (i < 2) {
				switch (num) {
					case 1:
						if (k > 0) {
							try {
								call("a");
								if (k == 1) {
									call("b");
								} else {
									i++;
									continue;
								}
							} catch (IllegalStateException e) {
								i = next("state", i);
								continue;
							}
							call("c");
						}
						call("after");
						break;
					default:
						call("other");
						break;
				}
				i = next("next", i);
			}
		}

		public void emptyCatch(int num, int k) {
			switch (num) {
				case 1:
					if (k > 0) {
						call("a");
						try {
							call("b");
						} catch (IllegalStateException e) {
							// ignore
						}
					} else {
						call("c");
					}
					call("after");
					break;
				default:
					call("other");
					break;
			}
			call("end");
		}

		private int next(String name, int i) {
			call(name);
			return i + 1;
		}

		public void switchAtMethodEnd(int num, int k) {
			switch (num) {
				case 1:
					if (k > 0) {
						if (k == 2) {
							call("a");
							break;
						}
						if (k == 3) {
							call("b");
							break;
						}
					}
					call("after");
					break;
				default:
					call("other");
					break;
			}
		}

		private void call(String name) {
			log += name + ' ';
			if (failAt.equals(name)) {
				throw new IllegalStateException(name);
			}
			if (failAt.equals("arg-" + name)) {
				throw new IllegalArgumentException(name);
			}
		}

		private String run(Runnable method, String failure) {
			log = "";
			failAt = failure;
			method.run();
			return log;
		}

		public void check() {
			assertThat(run(() -> nestedIf(1, 2), "")).isEqualTo("a b end ");
			assertThat(run(() -> nestedIf(1, 1), "")).isEqualTo("a after end ");
			assertThat(run(() -> nestedIf(1, 0), "")).isEqualTo("c after end ");
			assertThat(run(() -> nestedIf(2, 0), "")).isEqualTo("other end ");

			assertThat(run(() -> nestedIfInLoop(1, 2), "")).isEqualTo("a b next a b next ");
			assertThat(run(() -> nestedIfInLoop(1, 1), "")).isEqualTo("a d after next a d after next ");
			assertThat(run(() -> nestedIfInLoop(1, 0), "")).isEqualTo("c after next c after next ");

			assertThat(run(() -> twoCatches(1), "")).isEqualTo("a after end ");
			assertThat(run(() -> twoCatches(1), "a")).isEqualTo("a b end ");
			assertThat(run(() -> twoCatches(1), "arg-a")).isEqualTo("a c after end ");

			assertThat(run(() -> twoCatchesInLoop(1), "")).isEqualTo("a after next a after next ");
			assertThat(run(() -> twoCatchesInLoop(1), "a")).isEqualTo("a b next a b next ");
			assertThat(run(() -> twoCatchesInLoop(1), "arg-a")).isEqualTo("a c after next a c after next ");

			assertThat(run(() -> fallThrough(1, 3), "")).isEqualTo("a b c end ");
			assertThat(run(() -> fallThrough(1, 2), "")).isEqualTo("a b two end ");
			assertThat(run(() -> fallThrough(1, 1), "")).isEqualTo("a d two end ");
			assertThat(run(() -> fallThrough(1, 0), "")).isEqualTo("two end ");

			assertThat(run(() -> codeAfterSwitchInBranch(1, 3), "")).isEqualTo("b next b next ");
			assertThat(run(() -> codeAfterSwitchInBranch(1, 2), "")).isEqualTo("a next a next ");
			assertThat(run(() -> codeAfterSwitchInBranch(1, 0), "")).isEqualTo("after after ");

			assertThat(run(() -> nextIterationInBranch(1, 3), "")).isEqualTo("b b ");
			assertThat(run(() -> nextIterationInBranch(1, 2), "")).isEqualTo("a a ");
			assertThat(run(() -> nextIterationInBranch(1, 1), "")).isEqualTo("after next after next ");
			assertThat(run(() -> nextIterationInBranch(1, 0), "")).isEqualTo("after next after next ");

			assertThat(run(() -> branchesWithDifferentNextCode(1, 2), "")).isEqualTo("b b ");
			assertThat(run(() -> branchesWithDifferentNextCode(1, 1), "")).isEqualTo("a after next a after next ");
			assertThat(run(() -> branchesWithDifferentNextCode(1, 0), "")).isEqualTo("c after next c after next ");

			assertThat(run(() -> breakWithoutBranch(1, 1), "")).isEqualTo("a b c after next a b c after next ");
			assertThat(run(() -> breakWithoutBranch(1, 2), "")).isEqualTo("a a ");
			assertThat(run(() -> breakWithoutBranch(1, 0), "")).isEqualTo("after next after next ");
			assertThat(run(() -> breakWithoutBranch(1, 1), "a")).isEqualTo("a state a state ");

			assertThat(run(() -> emptyCatch(1, 1), "")).isEqualTo("a b after end ");
			assertThat(run(() -> emptyCatch(1, 1), "b")).isEqualTo("a b after end ");
			assertThat(run(() -> emptyCatch(1, 0), "")).isEqualTo("c after end ");

			assertThat(run(() -> switchAtMethodEnd(1, 3), "")).isEqualTo("b ");
			assertThat(run(() -> switchAtMethodEnd(1, 2), "")).isEqualTo("a ");
			assertThat(run(() -> switchAtMethodEnd(1, 1), "")).isEqualTo("after ");
			assertThat(run(() -> switchAtMethodEnd(1, 0), "")).isEqualTo("after ");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		assertThat(getClassNode(TestCls.class)).code();
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void testNoDebug() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class)).code();
	}
}
