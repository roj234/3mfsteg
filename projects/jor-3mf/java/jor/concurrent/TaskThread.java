package jor.concurrent;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.locks.LockSupport;

public class TaskThread extends Thread implements TaskExecutor {
	ConcurrentLinkedQueue<Task> tasks = new ConcurrentLinkedQueue<>();

	//0 => running, 1 => terminating, 2 => stopped
	volatile int state = 0;

	public TaskThread() {
		setName("JorLib - 未命名任务线程#"+hashCode());
		setDaemon(true);
	}

	@Override
	public void run() {
		while (true) {
			Task task = tasks.peek();
			if (task == null) {
				synchronized (this) {notifyAll();}
				LockSupport.park();
				if (state != 0) break;
				continue;
			}

			if (!task.isCancelled()) {
				try {
					task.execute();
				} catch (Throwable e) {
					if (!(e instanceof InterruptedException)) e.printStackTrace();
				}
			}

			if (tasks.poll() == null) break;
		}

		state = 2;
	}

	@Override
	public void submit(Task task) {
		if (state != 0) throw new RejectedExecutionException("TaskExecutor was shutdown.");
		tasks.add(task);
		LockSupport.unpark(this);
	}
}