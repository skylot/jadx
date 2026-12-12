package jadx.gui.settings;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import jadx.gui.utils.NLS;

public enum JadxUpdateInterval {
	DAY(TimeUnit.DAYS.toMillis(1), () -> NLS.str("preferences.update_interval.day")),
	WEEK(TimeUnit.DAYS.toMillis(7), () -> NLS.str("preferences.update_interval.week")),
	MONTH(TimeUnit.DAYS.toMillis(30), () -> NLS.str("preferences.update_interval.month")),
	DISABLED(0L, () -> NLS.str("preferences.update_interval.disabled"));

	private final long intervalMillis;
	private final Supplier<String> labelSupplier;

	JadxUpdateInterval(long intervalMillis, Supplier<String> labelSupplier) {
		this.intervalMillis = intervalMillis;
		this.labelSupplier = labelSupplier;
	}

	public long getIntervalMillis() {
		return intervalMillis;
	}

	public boolean isCheckDue(long lastCheckTimeMillis, long nowMillis) {
		if (this == DISABLED) {
			return false;
		}
		if (lastCheckTimeMillis <= 0L) {
			return true;
		}
		return nowMillis - lastCheckTimeMillis >= intervalMillis;
	}

	@Override
	public String toString() {
		return labelSupplier.get();
	}
}
