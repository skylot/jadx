package jadx.cli;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;

import jadx.api.JadxDecompiler;

public class LogHelper {
	private static final org.slf4j.Logger LOG = LoggerFactory.getLogger(LogHelper.class);

	public enum LogLevelEnum {
		QUIET(Level.OFF),
		PROGRESS(Level.OFF),
		ERROR(Level.ERROR),
		WARN(Level.WARN),
		INFO(Level.INFO),
		DEBUG(Level.DEBUG);

		private final Level level;

		LogLevelEnum(Level level) {
			this.level = level;
		}

		public Level getLevel() {
			return level;
		}
	}

	@Nullable("For disable log level control")
	private static LogLevelEnum logLevelValue;

	public static void initLogLevel(JadxCLIArgs args) {
		logLevelValue = getLogLevelFromArgs(args);
	}

	private static LogLevelEnum getLogLevelFromArgs(JadxCLIArgs args) {
		if (isCustomLogConfig()) {
			return null;
		}
		if (args.quiet) {
			args.logLevel = LogLevelEnum.QUIET;
		} else if (args.verbose) {
			args.logLevel = LogLevelEnum.DEBUG;
		}
		return args.logLevel;
	}

	public static void setLogLevel(LogLevelEnum newLogLevel) {
		logLevelValue = newLogLevel;
		applyLogLevel(logLevelValue);
	}

	public static void applyLogLevels() {
		if (logLevelValue == null) {
			return;
		}
		applyLogLevel(logLevelValue);
		if (logLevelValue == LogLevelEnum.PROGRESS) {
			fixForShowProgress();
		}
	}

	/**
	 * Show progress: change to 'INFO' for control classes
	 */
	private static void fixForShowProgress() {
		setLevelForClass(JadxCLI.class, Level.INFO);
		setLevelForClass(JadxDecompiler.class, Level.INFO);
		setLevelForClass(SingleClassMode.class, Level.INFO);

		// show warnings and errors from input plugins
		setLevelForPackage("jadx.plugins.input", Level.WARN);

		// show skipped plugins
		setLevelForPackage("jadx.plugins.tools", Level.ERROR);
	}

	private static void applyLogLevel(@NotNull LogLevelEnum logLevel) {
		Logger rootLogger = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
		rootLogger.setLevel(logLevel.getLevel());

		// reset level set for progress mode
		setLevelForPackage("jadx.plugins.tools", null);
	}

	@Nullable
	public static LogLevelEnum getLogLevel() {
		return logLevelValue;
	}

	public static void setLevelForClass(Class<?> cls, Level level) {
		((Logger) LoggerFactory.getLogger(cls)).setLevel(level);
	}

	public static void setLevelForPackage(String pkgName, @Nullable Level level) {
		((Logger) LoggerFactory.getLogger(pkgName)).setLevel(level);
	}

	/**
	 * Try to detect if user provide custom logback config via -Dlogback.configurationFile=
	 */
	private static boolean isCustomLogConfig() {
		try {
			String logbackConfig = System.getProperty("logback.configurationFile");
			if (logbackConfig == null) {
				return false;
			}
			LOG.debug("Use custom log config: {}", logbackConfig);
			return true;
		} catch (Exception e) {
			LOG.error("Failed to detect custom log config", e);
		}
		return false;
	}
}
