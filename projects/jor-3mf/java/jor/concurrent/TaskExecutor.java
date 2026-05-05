package jor.concurrent;

/**
 * @author Jor234
 * @since 2020/11/30 23:07
 */
public interface TaskExecutor {
	void submit(Task task);
}