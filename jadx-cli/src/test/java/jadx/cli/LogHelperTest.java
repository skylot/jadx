package jadx.cli;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;

import jadx.cli.LogHelper.LogLevelEnum;
import jadx.plugins.tools.JadxExternalPluginsLoader;

import static org.assertj.core.api.Assertions.assertThat;

class LogHelperTest {
	private static final Logger ROOT = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
	private static final Logger PLUGIN_TOOLS = (Logger) LoggerFactory.getLogger(JadxExternalPluginsLoader.class);

	private Level savedLevel;

	@BeforeEach
	void setUp() {
		savedLevel = ROOT.getLevel();
		// default level, applied before commands and config
		LogHelper.setLogLevel(LogLevelEnum.PROGRESS);
		LogHelper.applyLogLevels();
	}

	@AfterEach
	void tearDown() {
		LogHelper.setLogLevel(LogLevelEnum.DEBUG);
		ROOT.setLevel(savedLevel);
	}

	@Test
	void showOnlyPluginToolsErrorsByDefault() {
		assertThat(PLUGIN_TOOLS.getEffectiveLevel()).isEqualTo(Level.ERROR);
	}

	@Test
	void changePluginToolsLevelAfterDefault() {
		for (LogLevelEnum level : new LogLevelEnum[] { LogLevelEnum.INFO, LogLevelEnum.DEBUG, LogLevelEnum.QUIET }) {
			LogHelper.setLogLevel(level);
			assertThat(PLUGIN_TOOLS.getEffectiveLevel()).isEqualTo(level.getLevel());
		}
	}
}
