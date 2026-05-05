package jor.text.logging;

import jor.ui.DelegatedPrintStream;

/**
 * @author Jor233
 * @since 2022/1/13 0:48
 */
public class LoggingStream extends DelegatedPrintStream {
	private final Logger logger;

	@Deprecated
	public LoggingStream() { this(Logger.getLogger("STDOUT")); }
	public LoggingStream(Logger l) { super(); logger = l; }

	@Override
	protected void newLine() { logger.log(Level.INFO, sb, null); sb.clear(); }
}