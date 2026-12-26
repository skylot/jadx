package jadx.cli.commands;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.beust.jcommander.JCommander;
import com.beust.jcommander.Parameter;
import com.beust.jcommander.Parameters;

import jadx.api.plugins.JadxPluginInfo;
import jadx.cli.JCommanderWrapper;
import jadx.cli.LogHelper;
import jadx.core.utils.StringUtils;
import jadx.plugins.tools.JadxPluginsList;
import jadx.plugins.tools.JadxPluginsTools;
import jadx.plugins.tools.data.JadxPluginListEntry;
import jadx.plugins.tools.data.JadxPluginMetadata;
import jadx.plugins.tools.data.JadxPluginUpdate;

@Parameters(commandDescription = "manage jadx plugins")
public class CommandPlugins implements ICommand {
	private static final Logger LOG = LoggerFactory.getLogger(CommandPlugins.class);

	private static final String INSTALL_WARNING = "Only install plugins you trust. Missing plugins they depend on are installed too.";

	@Parameter(names = { "-i", "--install" }, description = "install plugin with locationId", defaultValueDescription = "<locationId>")
	protected String install;

	@Parameter(names = { "-j", "--install-jar" }, description = "install plugin from jar file", defaultValueDescription = "<path-to.jar>")
	protected String installJar;

	@Parameter(names = { "-l", "--list" }, description = "list installed plugins")
	protected boolean list;

	@Parameter(names = { "-a", "--available" }, description = "list available plugins from jadx-plugins-list (aka marketplace)")
	protected boolean available;

	@Parameter(names = { "-u", "--update" }, description = "update installed plugins")
	protected boolean update;

	@Parameter(names = { "--uninstall" }, description = "uninstall plugin with pluginId", defaultValueDescription = "<pluginId>")
	protected String uninstall;

	@Parameter(names = { "--disable" }, description = "disable plugin with pluginId", defaultValueDescription = "<pluginId>")
	protected String disable;

	@Parameter(names = { "--enable" }, description = "enable plugin with pluginId", defaultValueDescription = "<pluginId>")
	protected String enable;

	@Parameter(names = { "--list-all" }, description = "list all plugins including bundled and dropins")
	protected boolean listAll;

	@Parameter(
			names = { "--list-versions" },
			description = "fetch latest versions of plugin from locationId (will download all artefacts, limited to 10)",
			defaultValueDescription = "<locationId>"
	)
	protected String listVersions;

	@Parameter(names = { "-y", "--yes" }, description = "answer yes to confirmation questions")
	protected boolean yes;

	@Parameter(names = { "-h", "--help" }, description = "print this help", help = true)
	protected boolean printHelp = false;

	private final Supplier<JadxPluginsTools> pluginsTools;
	private final InputStream input;

	public CommandPlugins() {
		this(JadxPluginsTools::getInstance, System.in);
	}

	CommandPlugins(Supplier<JadxPluginsTools> pluginsTools, InputStream input) {
		this.pluginsTools = pluginsTools;
		this.input = input;
	}

	@Override
	public String name() {
		return "plugins";
	}

	@SuppressWarnings("UnnecessaryReturnStatement")
	@Override
	public void process(JCommanderWrapper jcw, JCommander subCommander) {
		if (printHelp) {
			jcw.printUsage(subCommander);
			return;
		}
		Set<String> unknownOptions = new HashSet<>(subCommander.getUnknownOptions());
		boolean verbose = unknownOptions.remove("-v") || unknownOptions.remove("--verbose");
		LogHelper.setLogLevel(verbose ? LogHelper.LogLevelEnum.DEBUG : LogHelper.LogLevelEnum.INFO);

		if (!unknownOptions.isEmpty()) {
			System.out.println("Error: found unknown options: " + unknownOptions);
		}

		if (install != null) {
			installPlugin(install);
			return;
		}
		if (installJar != null) {
			installPlugin("file:" + installJar);
			return;
		}
		if (uninstall != null) {
			boolean uninstalled = pluginsTools.get().uninstall(uninstall);
			System.out.println(uninstalled ? "Uninstalled" : "Plugin not found");
			return;
		}
		if (update) {
			updatePlugins();
			return;
		}
		if (list) {
			printPlugins(pluginsTools.get().getInstalled());
			return;
		}
		if (listAll) {
			printAllPlugins();
			return;
		}
		if (listVersions != null) {
			printVersions(listVersions, 10);
			return;
		}
		if (available) {
			List<JadxPluginListEntry> availableList = JadxPluginsList.getInstance().get();
			System.out.println("Available plugins: " + availableList.size());
			for (JadxPluginListEntry plugin : availableList) {
				System.out.println(" - " + plugin.getName() + ": " + plugin.getDescription()
						+ " (" + plugin.getLocationId() + ")");
			}
			return;
		}

		if (disable != null) {
			if (pluginsTools.get().changeDisabledStatus(disable, true)) {
				System.out.println("Plugin '" + disable + "' disabled.");
			} else {
				System.out.println("Plugin '" + disable + "' already disabled.");
			}
			return;
		}
		if (enable != null) {
			if (pluginsTools.get().changeDisabledStatus(enable, false)) {
				System.out.println("Plugin '" + enable + "' enabled.");
			} else {
				System.out.println("Plugin '" + enable + "' already enabled.");
			}
			return;
		}
	}

	private static void printPlugins(List<JadxPluginMetadata> installed) {
		System.out.println("Installed plugins: " + installed.size());
		for (JadxPluginMetadata plugin : installed) {
			StringBuilder sb = new StringBuilder();
			sb.append(" - ").append(plugin.getPluginId());
			String version = plugin.getVersion();
			if (version != null) {
				sb.append(" (").append(version).append(')');
			}
			if (plugin.isDisabled()) {
				sb.append(" (disabled)");
			}
			sb.append(" - ").append(plugin.getName());
			sb.append(": ").append(formatDescription(plugin.getDescription()));
			System.out.println(sb);
		}
	}

	private void printVersions(String locationId, int limit) {
		if (!confirm("Listing versions downloads and loads up to " + limit + " releases of this plugin.",
				"Load versions of plugin from " + locationId + '?')) {
			return;
		}
		System.out.println("Loading ...");
		List<JadxPluginMetadata> versions = pluginsTools.get().getVersionsByLocation(locationId, 1, limit);
		if (versions.isEmpty()) {
			System.out.println("No versions found");
			return;
		}
		JadxPluginMetadata plugin = versions.get(0);
		System.out.println("Versions for plugin id: " + plugin.getPluginId());
		for (JadxPluginMetadata version : versions) {
			StringBuilder sb = new StringBuilder();
			sb.append(" - ").append(version.getVersion());
			String reqVer = version.getRequiredJadxVersion();
			if (StringUtils.notBlank(reqVer)) {
				sb.append(", require jadx: ").append(reqVer);
			}
			System.out.println(sb);
		}
	}

	private void printAllPlugins() {
		List<JadxPluginMetadata> installed = pluginsTools.get().getInstalled();
		printPlugins(installed);
		Set<String> installedSet = installed.stream().map(JadxPluginMetadata::getPluginId).collect(Collectors.toSet());

		List<JadxPluginInfo> plugins = pluginsTools.get().getAllPluginsInfo();
		Set<String> disabledSet = pluginsTools.get().getDisabledPluginIds();
		System.out.println("Other plugins: " + plugins.size());
		for (JadxPluginInfo plugin : plugins) {
			if (!installedSet.contains(plugin.getPluginId())) {
				String disabledSuffix = disabledSet.contains(plugin.getPluginId()) ? " (disabled)" : "";
				System.out.println(" - " + plugin.getPluginId()
						+ disabledSuffix
						+ " - " + plugin.getName()
						+ ": " + formatDescription(plugin.getDescription()));
			}
		}
	}

	private static String formatDescription(String desc) {
		if (desc.contains("\n")) {
			// remove new lines
			desc = desc.replaceAll("\\R+", " ");
		}
		int maxLen = 512;
		if (desc.length() > maxLen) {
			// truncate very long descriptions
			desc = desc.substring(0, maxLen) + " ...";
		}
		return desc;
	}

	private void installPlugin(String locationId) {
		if (!confirm(INSTALL_WARNING, "Install plugin from " + locationId + '?')) {
			return;
		}
		List<JadxPluginMetadata> plugins = pluginsTools.get().installPlugins(locationId);
		for (JadxPluginMetadata plugin : plugins) {
			System.out.println("Plugin installed: " + plugin.getPluginId() + ":" + plugin.getVersion());
		}
	}

	private void updatePlugins() {
		JadxPluginsTools tools = pluginsTools.get();
		List<JadxPluginUpdate> available = tools.checkUpdates();
		if (available.isEmpty()) {
			System.out.println("No updates");
			return;
		}
		System.out.println("Available updates: " + available.size());
		printUpdates(available);
		if (!confirm(INSTALL_WARNING, "Install these updates?")) {
			return;
		}
		List<JadxPluginUpdate> installed = new ArrayList<>(available.size());
		for (JadxPluginUpdate update : available) {
			try {
				tools.update(update.getPluginId()).ifPresent(installed::add);
			} catch (Exception e) {
				LOG.warn("Failed to update plugin: {}", update.getPluginId(), e);
			}
		}
		System.out.println("Installed updates: " + installed.size());
		printUpdates(installed);
	}

	private static void printUpdates(List<JadxPluginUpdate> updates) {
		for (JadxPluginUpdate update : updates) {
			System.out.println("  " + update.getPluginId() + ": " + update.getOldVersion() + " -> " + update.getNewVersion());
		}
	}

	private boolean confirm(String details, String question) {
		System.out.println("Warning: plugins can run any code on your computer with the same rights as jadx.");
		System.out.println(details);
		if (yes) {
			return true;
		}
		System.out.print(question + " [y/N] ");
		System.out.flush();
		String answer = readAnswer();
		if (answer == null) {
			System.out.println();
			System.out.println("No answer, canceled. Add '--yes' to skip this question.");
			return false;
		}
		String normalized = answer.trim().toLowerCase(Locale.ROOT);
		if (normalized.equals("y") || normalized.equals("yes")) {
			return true;
		}
		System.out.println("Canceled");
		return false;
	}

	private @Nullable String readAnswer() {
		try {
			// don't close: it would close System.in
			BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
			return reader.readLine();
		} catch (IOException e) {
			return null;
		}
	}
}
