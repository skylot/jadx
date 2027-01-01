package jadx.tests.integration.generics;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Issue #1975
 */
public class TestTypeVarsFromLibrarySuperClass extends IntegrationTest {

	@SuppressWarnings("UnnecessaryLocalVariable")
	public static class TestCls {
		public static class Item {
			public List<String> names() {
				return Arrays.asList("a", "b");
			}
		}

		private final List<Item> items = new ArrayList<>();
		private final Map<String, Item> map = new HashMap<>();
		private final Properties props = new Properties();

		public List<String> testList() {
			List<String> result = new ArrayList<>();
			Iterable<Item> iterable = this.items;
			Iterator<Item> it = iterable.iterator();
			while (it.hasNext()) {
				result.addAll(it.next().names());
			}
			return result;
		}

		public int testMap() {
			Iterator<Item> it = this.map.values().iterator();
			int count = 0;
			while (it.hasNext()) {
				count += it.next().names().size();
			}
			return count;
		}

		public int testNotGenericClass() {
			Map<Object, Object> m = this.props;
			Iterator<Map.Entry<Object, Object>> it = m.entrySet().iterator();
			int sum = 0;
			while (it.hasNext()) {
				sum += it.next().getKey().hashCode();
			}
			return sum;
		}

		public void check() {
			items.add(new Item());
			assertThat(testList()).containsExactly("a", "b");
			map.put("k", new Item());
			assertThat(testMap()).isEqualTo(2);
			props.put("p", "v");
			assertThat(testNotGenericClass()).isEqualTo("p".hashCode());
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA11 })
	public void testNoDebug() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code()
				.doesNotContain("Iterator<T>")
				.containsOne("Iterator<Item> it = this.items.iterator();")
				.containsOne("Iterator<Map.Entry<Object, Object>> it = this.props.entrySet().iterator();");
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA11 })
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.doesNotContain("Iterator<T>");
	}
}
