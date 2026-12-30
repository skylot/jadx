package jadx.core.plugins.events;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import jadx.api.JadxDecompiler;
import jadx.api.plugins.events.IJadxEvent;
import jadx.api.plugins.events.IJadxEvents;
import jadx.api.plugins.events.JadxEventType;

/**
 * Project events, collect listeners of one plugin to remove them on plugin unload
 */
public class PluginEvents implements IJadxEvents {
	private final JadxDecompiler decompiler;
	private final List<PluginListener<?>> listeners = new ArrayList<>();

	public PluginEvents(JadxDecompiler decompiler) {
		this.decompiler = decompiler;
	}

	@Override
	public void send(IJadxEvent event) {
		decompiler.events().send(event);
	}

	@Override
	public synchronized <E extends IJadxEvent> void addListener(JadxEventType<E> eventType, Consumer<E> listener) {
		listeners.add(new PluginListener<>(eventType, listener));
		decompiler.events().addListener(eventType, listener);
	}

	@Override
	public synchronized <E extends IJadxEvent> void removeListener(JadxEventType<E> eventType, Consumer<E> listener) {
		for (int i = 0; i < listeners.size(); i++) {
			if (listeners.get(i).isSame(eventType, listener)) {
				listeners.remove(i);
				break;
			}
		}
		decompiler.events().removeListener(eventType, listener);
	}

	@Override
	public void reset() {
		decompiler.events().reset();
	}

	public synchronized void removeAll() {
		listeners.forEach(l -> l.removeFrom(decompiler.events()));
		listeners.clear();
	}

	private static final class PluginListener<E extends IJadxEvent> {
		private final JadxEventType<E> eventType;
		private final Consumer<E> listener;

		private PluginListener(JadxEventType<E> eventType, Consumer<E> listener) {
			this.eventType = eventType;
			this.listener = listener;
		}

		private boolean isSame(JadxEventType<?> otherType, Consumer<?> otherListener) {
			return eventType == otherType && listener.equals(otherListener);
		}

		private void removeFrom(IJadxEvents events) {
			events.removeListener(eventType, listener);
		}
	}
}
