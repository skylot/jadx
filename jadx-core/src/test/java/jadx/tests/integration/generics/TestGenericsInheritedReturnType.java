package jadx.tests.integration.generics;

import org.junit.jupiter.api.Test;

import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Issue 2002
 */
public class TestGenericsInheritedReturnType extends IntegrationTest {

	@SuppressWarnings("unused")
	public static class TestCls {
		static class Base<H, R extends Integer> {
			public final H foo(R r) {
				return null;
			}
		}

		static class Child<N> extends Base<Character, Integer> {
			public Character test() {
				return new Child<Integer>().foo(1);
			}
		}

		public double test2() {
			return new Child<String>().foo(2) + 1.0;
		}
	}

	@Test
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("return new Child<>().foo(1);")
				.containsOne("new Child<>().foo(2).charValue()");
	}
}
