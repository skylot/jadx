package jadx.tests.integration.invoke;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Call of default method from super interface must be qualified with interface name
 */
public class TestInterfaceSuperCall extends IntegrationTest {

	public static class TestCls {
		interface A<T> {
			default String call(T t) {
				return "A" + t;
			}
		}

		interface B extends A<String> {
			@Override
			default String call(String s) {
				return "B" + A.super.call(s);
			}
		}

		static class Base {
			public String call(String s) {
				return "Base" + s;
			}
		}

		static class Impl extends Base implements B, Iterator<String> {
			@Override
			public String call(String s) {
				return B.super.call(s) + super.call(s);
			}

			@Override
			public boolean hasNext() {
				return false;
			}

			@Override
			public String next() {
				return null;
			}

			@Override
			public void forEachRemaining(Consumer<? super String> action) {
				action.accept("first");
				Iterator.super.forEachRemaining(action);
			}
		}

		public void check() {
			assertThat(new Impl().call("x")).isEqualTo("BAxBasex");
			List<String> list = new ArrayList<>();
			new Impl().forEachRemaining(s -> list.add(s));
			assertThat(list).containsExactly("first");
		}
	}

	@TestWithProfiles({ TestProfile.D8_J11, TestProfile.JAVA8 })
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("return \"B\" + A.super.call(")
				.containsOne("return B.super.call(s) + super.call(s);")
				.containsOne("Iterator.super.forEachRemaining(action);");
	}
}
