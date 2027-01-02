package jadx.core.plugins.input;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jadx.api.plugins.input.files.IInputDir;
import jadx.api.plugins.input.files.IInputFile;
import jadx.api.plugins.input.files.IInputFileTree;
import jadx.api.plugins.input.files.IInputNode;
import jadx.zip.IZipEntry;
import jadx.zip.ZipContent;
import jadx.zip.ZipReader;

/**
 * Builds a lazy {@link IInputFileTree} from input files, opening each ZIP archive at most once
 * and deferring entry decompression until a plugin actually reads the entry stream.
 */
public final class InputFileTreeBuilder {
	private static final Logger LOG = LoggerFactory.getLogger(InputFileTreeBuilder.class);
	private static final Set<String> ZIP_EXTENSIONS = Set.of(".zip", ".apk", ".jar", ".aar", ".xapk", ".apkm", ".apks");

	private InputFileTreeBuilder() {
	}

	public static InputFileTree build(List<Path> inputFiles, ZipReader zipReader) {
		List<ZipContent> openZips = new ArrayList<>();
		List<IInputNode> roots = new ArrayList<>(inputFiles.size());
		for (Path path : inputFiles) {
			if (path == null) {
				continue;
			}
			String name = path.getFileName() != null ? path.getFileName().toString() : path.toString();
			if (Files.isRegularFile(path) && isZipFileName(name)) {
				InputDir archiveRoot = buildZipRoot(path, name, zipReader, openZips);
				if (archiveRoot != null) {
					roots.add(archiveRoot);
					continue;
				}
			}
			roots.add(new PathInputFile(path, name));
		}
		return new InputFileTree(roots, openZips);
	}

	private static boolean isZipFileName(String name) {
		String lower = name.toLowerCase(Locale.ROOT);
		for (String ext : ZIP_EXTENSIONS) {
			if (lower.endsWith(ext)) {
				return true;
			}
		}
		return false;
	}

	private static @Nullable InputDir buildZipRoot(Path path, String name, ZipReader zipReader, List<ZipContent> openZips) {
		File file = path.toFile();
		try {
			ZipContent zipContent = zipReader.open(file);
			openZips.add(zipContent);
			InputDir root = new InputDir(name, name, path);
			for (IZipEntry entry : zipContent.getEntries()) {
				String entryName = entry.getName();
				if (entry.isDirectory() || entryName == null || entryName.isEmpty()) {
					continue;
				}
				String[] parts = entryName.split("/");
				InputDir dir = root;
				boolean conflict = false;
				StringBuilder pathBuilder = new StringBuilder(name);
				for (int i = 0; i < parts.length - 1; i++) {
					String part = parts[i];
					if (part.isEmpty()) {
						continue;
					}
					pathBuilder.append('/').append(part);
					IInputNode existing = dir.getChild(part);
					if (existing instanceof InputDir) {
						dir = (InputDir) existing;
					} else if (existing != null) {
						LOG.warn("Zip entry '{}' conflicts with existing file '{}' in {}", entryName, existing.getFullPath(), name);
						conflict = true;
						break;
					} else {
						InputDir nextDir = new InputDir(part, pathBuilder.toString(), null);
						dir.addChild(nextDir);
						dir = nextDir;
					}
				}
				if (conflict) {
					continue;
				}
				String fileName = parts[parts.length - 1];
				if (!fileName.isEmpty()) {
					if (dir.getChild(fileName) != null) {
						LOG.warn("Duplicate or conflicting zip entry skipped: '{}' in {}", entryName, name);
						continue;
					}
					String fullPath = name + '/' + entryName;
					dir.addChild(new ZipEntryInputFile(fileName, fullPath, entry));
				}
			}
			return root;
		} catch (Exception e) {
			LOG.debug("Failed to index archive as zip: {}", path, e);
			return null;
		}
	}

	public static final class InputFileTree implements IInputFileTree, Closeable {
		private final List<IInputNode> roots;
		private final List<ZipContent> openZips;

		InputFileTree(List<IInputNode> roots, List<ZipContent> openZips) {
			this.roots = roots;
			this.openZips = openZips;
		}

		@Override
		public List<IInputNode> getRoots() {
			return Collections.unmodifiableList(roots);
		}

		@Override
		public void addRoot(IInputNode root) {
			roots.add(Objects.requireNonNull(root, "root must not be null"));
		}

		@Override
		public boolean replaceRoot(IInputNode oldRoot, IInputNode newRoot) {
			int idx = roots.indexOf(oldRoot);
			if (idx < 0) {
				return false;
			}
			roots.set(idx, Objects.requireNonNull(newRoot, "newRoot must not be null"));
			return true;
		}

		@Override
		public void visitFiles(Consumer<IInputFile> visitor) {
			for (IInputNode root : roots) {
				visitNode(root, visitor);
			}
		}

		private static void visitNode(IInputNode node, Consumer<IInputFile> visitor) {
			if (node instanceof IInputFile) {
				visitor.accept((IInputFile) node);
				return;
			}
			for (IInputNode child : node.getChildren()) {
				visitNode(child, visitor);
			}
		}

		@Override
		public void close() {
			for (ZipContent zip : openZips) {
				try {
					zip.close();
				} catch (IOException e) {
					LOG.debug("Failed to close zip content", e);
				}
			}
			openZips.clear();
		}
	}

	public static final class InputDir implements IInputDir {
		private final String name;
		private final String fullPath;
		private final @Nullable Path sourcePath;
		private final Map<String, IInputNode> children = new LinkedHashMap<>();

		public InputDir(String name, String fullPath, @Nullable Path sourcePath) {
			this.name = name;
			this.fullPath = fullPath;
			this.sourcePath = sourcePath;
		}

		@Override
		public String getName() {
			return name;
		}

		@Override
		public String getFullPath() {
			return fullPath;
		}

		@Override
		public @Nullable Path getSourcePath() {
			return sourcePath;
		}

		@Override
		public List<IInputNode> getChildren() {
			return new ArrayList<>(children.values());
		}

		@Override
		public @Nullable IInputNode getChild(String childName) {
			return children.get(childName);
		}

		@Override
		public void addChild(IInputNode node) {
			children.put(node.getName(), node);
		}

		@Override
		public void replaceChild(String childName, IInputNode replacement) {
			children.put(childName, Objects.requireNonNull(replacement, "replacement must not be null"));
		}

		@Override
		public boolean removeChild(String childName) {
			return children.remove(childName) != null;
		}
	}

	private static final class PathInputFile implements IInputFile {
		private final Path path;
		private final String name;

		PathInputFile(Path path, String name) {
			this.path = path;
			this.name = name;
		}

		@Override
		public String getName() {
			return name;
		}

		@Override
		public String getFullPath() {
			return path.toString();
		}

		@Override
		public long getSize() {
			try {
				return Files.size(path);
			} catch (IOException e) {
				return -1;
			}
		}

		@Override
		public Path getSourcePath() {
			return path;
		}

		@Override
		public InputStream openStream() throws IOException {
			return Files.newInputStream(path);
		}
	}

	private static final class ZipEntryInputFile implements IInputFile {
		private final String name;
		private final String fullPath;
		private final IZipEntry entry;

		ZipEntryInputFile(String name, String fullPath, IZipEntry entry) {
			this.name = name;
			this.fullPath = fullPath;
			this.entry = entry;
		}

		@Override
		public String getName() {
			return name;
		}

		@Override
		public String getFullPath() {
			return fullPath;
		}

		@Override
		public long getSize() {
			return entry.getUncompressedSize();
		}

		@Override
		public byte[] readBytes() throws IOException {
			if (entry.preferBytes()) {
				return entry.getBytes();
			}
			return IInputFile.super.readBytes();
		}

		@Override
		public @Nullable Path getSourcePath() {
			return null;
		}

		@Override
		public InputStream openStream() throws IOException {
			return entry.getInputStream();
		}
	}
}
