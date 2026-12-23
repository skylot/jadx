package jadx.core.utils.files;

import java.io.File;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;

import static org.assertj.core.api.Assertions.assertThat;

class FileUtilsTest {

	@Test
	void customTempRootWithoutSystemTempDir(@TempDir Path dir) throws Exception {
		// The JVM caches java.io.tmpdir, and other tests may have already initialized FileUtils.
		Path invalidTmpDir = Files.createFile(dir.resolve("not-a-directory"));
		String classPath = String.join(File.pathSeparator, location(FileUtilsTest.class), location(FileUtils.class),
				location(LoggerFactory.class));
		Process process = new ProcessBuilder(
				Path.of(System.getProperty("java.home"), "bin", "java").toString(),
				"-Djava.io.tmpdir=" + invalidTmpDir, "-cp", classPath, FileUtilsTest.class.getName(), dir.toString())
						.redirectErrorStream(true).start();
		try {
			assertThat(process.waitFor(30, TimeUnit.SECONDS)).isTrue();
			String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
			assertThat(process.exitValue()).as("Child JVM output: %s", output).isZero();
		} finally {
			process.destroyForcibly();
		}
	}

	private static String location(Class<?> cls) throws URISyntaxException {
		return Path.of(cls.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
	}

	@SuppressWarnings("deprecation")
	public static void main(String[] args) {
		FileUtils.clearTempRootDir();
		Path root = FileUtils.updateTempRootDir(Path.of(args[0]));
		Path file = FileUtils.createTempFile(".txt");
		if (!file.getParent().equals(root)) {
			throw new AssertionError("Unexpected temp file location: " + file);
		}
	}
}
