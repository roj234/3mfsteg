package jor.text.logging.c;

import jor.text.CharList;

import java.util.Map;
import java.util.function.BiConsumer;

public interface LogComponent extends BiConsumer<Map<String, Object>, CharList> {
	void accept(Map<String, Object> env, CharList sb);
}
