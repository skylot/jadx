package jadx.api;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.Assertions.assertThat;

public class JadxArgsCopyTest {

	/**
	 * Fields without influence on code and resources
	 */
	private static final Set<String> NOT_CHANGING_CODE = Set.of(
			"codeCache", // checked in jadx-gui
			"pluginLoader", "filesGetter", "threadsCount",
			"outDir", "outDirSrc", "outDirRes", "skipFilesSave", "exportGradleType",
			"cfgOutput", "rawCFGOutput");

	static Stream<String> fields() {
		return Arrays.stream(JadxArgs.class.getDeclaredFields())
				.filter(f -> !Modifier.isStatic(f.getModifiers()) && !f.isSynthetic())
				.map(Field::getName);
	}

	@ParameterizedTest
	@MethodSource("fields")
	public void allCodeArgsCopied(String fieldName) throws Exception {
		JadxArgs args = new JadxArgs();
		List<Object> before = args.copyCodeArgs();
		assertThat(args.copyCodeArgs()).isEqualTo(before);

		changeField(args, JadxArgs.class.getDeclaredField(fieldName));
		if (NOT_CHANGING_CODE.contains(fieldName)) {
			assertThat(args.copyCodeArgs()).isEqualTo(before);
		} else {
			assertThat(args.copyCodeArgs()).isNotEqualTo(before);
		}
	}

	@SuppressWarnings("unchecked")
	private static void changeField(JadxArgs args, Field field) throws Exception {
		field.setAccessible(true);
		Class<?> type = field.getType();
		Object value = field.get(args);
		if (value instanceof Map) {
			((Map<Object, Object>) value).put("test", "test");
		} else if (field.getName().equals("renameFlags")) {
			((Collection<Object>) value).clear();
		} else if (field.getName().equals("deobfuscationWhitelist")) {
			field.set(args, List.of("test"));
		} else if (value instanceof Collection) {
			((Collection<Object>) value).add(field.getName().equals("inputFiles") ? new File("test") : "test");
		} else if (type == boolean.class) {
			field.set(args, !((boolean) value));
		} else if (type == int.class) {
			field.set(args, (int) value - 1);
		} else if (type == String.class) {
			field.set(args, "test");
		} else if (type == File.class) {
			field.set(args, new File("test"));
		} else if (type.isEnum()) {
			field.set(args, Arrays.stream(type.getEnumConstants()).filter(e -> e != value).findFirst().orElseThrow());
		} else {
			field.set(args, Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, (proxy, method, params) -> {
				switch (method.getName()) {
					case "equals":
						return proxy == params[0];
					case "hashCode":
						return 1;
					default:
						return null;
				}
			}));
		}
	}
}
