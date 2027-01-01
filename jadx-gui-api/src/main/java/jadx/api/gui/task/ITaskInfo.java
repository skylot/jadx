package jadx.api.gui.task;

public interface ITaskInfo {
	TaskStatus getStatus();

	long getJobsCount();

	long getJobsComplete();

	long getJobsSkipped();

	long getTime();
}
