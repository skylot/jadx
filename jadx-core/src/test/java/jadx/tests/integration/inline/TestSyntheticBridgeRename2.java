package jadx.tests.integration.inline;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

import jadx.core.dex.nodes.ClassNode;
import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Bridge method renamed to avoid collision with the real method, but later merged with it:
 * real method and all methods from override hierarchy should keep the name
 */
public class TestSyntheticBridgeRename2 extends IntegrationTest {

	@SuppressWarnings("unused")
	public static class TestCls {
		public interface Filterable<T> {
			T copy(List<String> keys);

			T find(String name);
		}

		public abstract static class Playlist implements Filterable<Playlist> {
		}

		public static class MediaPlaylist extends Playlist {
			@Override
			public MediaPlaylist copy(List<String> keys) {
				System.out.println(keys);
				return this;
			}

			@Override
			public MediaPlaylist find(String name) {
				System.out.println(name);
				return this;
			}
		}

		public interface Getter<T> {
			T get(String str);
		}

		public abstract static class NumberGetter implements Getter<Serializable> {
			@Override
			public abstract Number get(String str);
		}

		public static class ShortGetter extends NumberGetter {
			// two bridge methods, in dex both are placed before this method
			@Override
			public Short get(String str) {
				return Short.valueOf(str);
			}
		}

		public Playlist test(MediaPlaylist playlist) {
			playlist.find("a");
			return playlist.copy(Collections.singletonList("b"));
		}

		public <T> T testGeneric(Filterable<T> filterable) {
			filterable.find("c");
			return filterable.copy(Collections.singletonList("d"));
		}

		public Object testTwoBridges(ShortGetter getter) {
			return getter.get("7");
		}

		public void check() {
			MediaPlaylist playlist = new MediaPlaylist();
			assertThat(test(playlist)).isSameAs(playlist);
			assertThat(testGeneric(playlist)).isSameAs(playlist);
			assertThat(testTwoBridges(new ShortGetter())).isEqualTo((short) 7);
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA11 })
	public void test() {
		noDebugInfo();
		ClassNode cls = getClassNode(TestCls.class);
		assertThat(searchCls(cls.getInnerClasses(), "ShortGetter").getMethods())
				.filteredOn(mth -> mth.getName().equals("get"))
				.as("two bridge methods and the real one have the same name")
				.hasSize(3)
				.allMatch(mth -> mth.getAlias().equals("get"));
		assertThat(cls)
				.code()
				.doesNotContain("copy2")
				.doesNotContain("find2")
				.doesNotContain("get2")
				.doesNotContain("renamed from")
				.countString(2, "copy(List<String> ")
				.countString(2, "find(String ")
				.containsOne("mediaPlaylist.find(\"a\");")
				.containsOne("mediaPlaylist.copy(Collections.singletonList(\"b\"));")
				.containsOne("filterable.find(\"c\");")
				.containsOne("shortGetter.get(\"7\");");
	}
}
