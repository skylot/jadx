package jadx.api.gui.task;

public enum TaskStatus {
	WAIT,
	STARTED,
	COMPLETE,
	CANCEL_BY_USER,
	CANCEL_BY_TIMEOUT,
	CANCEL_BY_MEMORY,
	ERROR
}
