package jadx.tests.integration.generics;

import org.junit.jupiter.api.Test;

import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Issue 1844
 */
public class TestNullCastFieldPut extends IntegrationTest {

	@SuppressWarnings({ "unused", "RedundantCast" })
	public static class TestCls {
		static class T1<H extends Boolean> {
		}

		static class T2<Q extends Boolean> {
			public T1<Q> t;

			public T2(T1<Q> t1) {
				this.t = t1;
			}
		}

		public void test() {
			T2<Boolean> t2 = new T2<Boolean>((T1<Boolean>) null);
			t2.t = (T1<Boolean>) null;
			System.out.println(t2);
		}
	}

	@Test
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.doesNotContain("(T1) 0")
				.containsOne("t2.t = (T1) null;");
	}
}
