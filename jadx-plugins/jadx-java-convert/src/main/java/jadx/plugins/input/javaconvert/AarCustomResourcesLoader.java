package jadx.plugins.input.javaconvert;

import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jadx.api.ResourceFile;
import jadx.api.ResourcesLoader;
import jadx.api.plugins.CustomResourcesLoader;
import jadx.api.plugins.utils.CommonFileUtils;
import jadx.zip.IZipEntry;
import jadx.zip.ZipContent;
import jadx.zip.ZipReader;

/**
 * Loads standard AAR entries and also exposes META-INF files from JARs embedded inside the AAR.
 */
public class AarCustomResourcesLoader implements CustomResourcesLoader {
	private static final Logger LOG = LoggerFactory.getLogger(AarCustomResourcesLoader.class);

	private final ZipReader zipReader;
	private final List<ZipContent> openZips = new ArrayList<>();
	private final List<File> tmpFiles = new ArrayList<>();

	public AarCustomResourcesLoader(ZipReader zipReader) {
		this.zipReader = zipReader;
	}

	@Override
	public boolean load(ResourcesLoader loader, List<ResourceFile> list, File file) {
		if (!file.getName().toLowerCase(Locale.ROOT).endsWith(".aar")) {
			return false;
		}
		loader.defaultLoadFile(list, file, "");
		zipReader.visitEntries(file, entry -> {
			if (!entry.isDirectory() && entry.getName().toLowerCase(Locale.ROOT).endsWith(".jar")) {
				loadJarMetaInf(loader, list, entry);
			}
			return null;
		});
		return true;
	}

	private void loadJarMetaInf(ResourcesLoader loader, List<ResourceFile> list, IZipEntry jarEntry) {
		try {
			File tmpJar;
			try (InputStream is = jarEntry.getInputStream()) {
				tmpJar = CommonFileUtils.saveToTempFile(is, ".jar").toFile();
			}
			tmpFiles.add(tmpJar);
			ZipContent jarContent = zipReader.open(tmpJar);
			openZips.add(jarContent);
			String subDir = jarEntry.getName() + "/";
			for (IZipEntry entry : jarContent.getEntries()) {
				if (!entry.isDirectory() && entry.getName().startsWith("META-INF/")) {
					loader.addEntry(list, tmpJar, entry, subDir);
				}
			}
		} catch (Exception e) {
			LOG.warn("Failed to load META-INF entries from embedded jar: {}", jarEntry.getName(), e);
		}
	}

	@Override
	public void close() {
		for (ZipContent zipContent : openZips) {
			try {
				zipContent.close();
			} catch (Exception e) {
				LOG.warn("Failed to close embedded jar zip content", e);
			}
		}
		openZips.clear();
		for (File tmpFile : tmpFiles) {
			CommonFileUtils.safeDeleteFile(tmpFile);
		}
		tmpFiles.clear();
	}
}
